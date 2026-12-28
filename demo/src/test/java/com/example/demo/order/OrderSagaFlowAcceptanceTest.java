package com.example.demo.order;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.events.OrderCompletedEvent;
import com.example.demo.common.events.OrderCanceledEvent;
import com.example.demo.common.events.OrderPayedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.common.events.OrderPlacedEvent;
import com.example.demo.common.events.OrderProductStockVerifiedEvent;
import com.example.demo.common.events.OrderShippedEvent;
import com.example.demo.common.events.OrderStockFailedEvent;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.order.application.OrderService;
import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderStatus;
import com.example.demo.order.infra.adapters.repo.order.OrderSpringRepo;
import com.example.demo.order.infra.entities.OrderEntity;
import com.example.demo.order.ports.in.OrderRequest;
import com.example.demo.stock.application.StockService;
import com.example.demo.stock.infra.adapters.repo.ProductSpringRepo;
import com.example.demo.stock.infra.adapters.repo.StockReservationSpringRepo;
import com.example.demo.stock.infra.entities.ProductEntity;
import com.example.demo.stock.infra.entities.StockReservationStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ApplicationModuleTest(
        mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES,
        extraIncludes = {"payment", "shipping"}
)
@RecordApplicationEvents
class OrderSagaFlowAcceptanceTest {

    private static final Integer USER_ID = 601;

    @Autowired
    private OrderService orderService;

    @Autowired
    private StockService stockService;

    @Autowired
    private ProductSpringRepo products;

    @Autowired
    private StockReservationSpringRepo reservations;

    @Autowired
    private OrderSpringRepo orders;

    @Autowired
    private ApplicationEvents events;

    private Integer failedPaymentOrderId;
    private Integer failedPaymentProductId;

    @AfterEach
    void removeFailedPaymentFixtures() {
        if (failedPaymentOrderId != null && reservations.existsById(failedPaymentOrderId)) {
            reservations.deleteById(failedPaymentOrderId);
        }
        if (failedPaymentProductId != null && products.existsById(failedPaymentProductId)) {
            products.deleteById(failedPaymentProductId);
        }
    }


    @Test
    void committed_order_phases_publish_success_events_and_complete_the_order(Scenario scenario) {
        ProductEntity product = createProduct();

        scenario.stimulate(() -> orderService.placeOrder(orderRequest(product.getId(), "attempt-601")))
                .andCleanup(order -> removeFixtures(order, product))
                .andWaitForEventOfType(OrderCompletedEvent.class)
                .matching(event -> event.userId().equals(USER_ID))
                .toArriveAndVerify((event, order) -> {
                    Integer orderId = order.getId();
                    assertEquals(orderId, event.orderId());
                    assertEquals(OrderStatus.COMPLETED, persistedOrder(orderId).getStatus());
                    assertEquals(8, persistedProduct(product.getId()).getAmountInStock());
                    assertEquals(1, countForOrder(OrderPlacedEvent.class, orderId));
                    assertEquals(1, countForOrder(OrderProductStockVerifiedEvent.class, orderId));
                    assertEquals(1, countForOrder(OrderPayedEvent.class, orderId));
                    assertEquals("attempt-601", events.stream(OrderPayedEvent.class)
                            .filter(paid -> paid.orderDetails().orderId().equals(orderId))
                            .findFirst().orElseThrow().orderDetails().paymentToken());
                    assertEquals(1, countForOrder(OrderShippedEvent.class, orderId));
                    assertEquals(1, countForOrder(OrderCompletedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderPaymentFailedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderStockFailedEvent.class, orderId));
                });
    }

    @Test
    void declined_payment_publishes_failure_and_committed_compensation_without_success_events() {
        ProductEntity product = createProduct();
        OrderDetails order = new OrderDetails(
                601,
                USER_ID,
                "",
                List.of(new OrderedItem(2, product.getId(), new BigDecimal("15.00"))),
                null,
                new BigDecimal("30.00")
        );
        failedPaymentOrderId = order.orderId();
        failedPaymentProductId = product.getId();

        stockService.updateProductQuantity(order);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertEquals(10, persistedProduct(product.getId()).getAmountInStock());
            assertEquals(
                    StockReservationStatus.ROLLED_BACK,
                    reservations.findById(order.orderId()).orElseThrow().getStatus()
            );
        });
    }

    @Test
    void stock_failure_cancels_order_without_payment_or_stock_change(Scenario scenario) {
        ProductEntity product = createProduct();
        OrderEntity pendingOrder = new OrderEntity();
        pendingOrder.setUserId(USER_ID);
        pendingOrder.setItems(List.of());
        pendingOrder.setTotalPrice(BigDecimal.ZERO);
        pendingOrder.setTotalBeforeDiscount(BigDecimal.ZERO);
        pendingOrder.setStatus(OrderStatus.PENDING);
        Integer orderId = orders.save(pendingOrder).getId();
        OrderDetails details = new OrderDetails(
                orderId,
                USER_ID,
                "attempt-601",
                List.of(new OrderedItem(11, product.getId(), new BigDecimal("15.00"))),
                null,
                new BigDecimal("165.00")
        );

        scenario.stimulate(() -> stockService.cancelProductReservation(
                        new BusinessException("Not enough stock for product " + product.getId()),
                        details
                ))
                .andCleanup(() -> {
                    orders.deleteById(orderId);
                    products.deleteById(product.getId());
                })
                .andWaitForEventOfType(OrderStockFailedEvent.class)
                .matching(event -> event.orderId().equals(orderId))
                .toArriveAndVerify(event -> {
                    assertEquals(orderId, event.orderId());
                    await().untilAsserted(
                            () -> assertEquals(OrderStatus.CANCELLED, persistedOrder(orderId).getStatus())
                    );
                    assertEquals(10, persistedProduct(product.getId()).getAmountInStock());
                    assertEquals(1, countForOrder(OrderStockFailedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderProductStockVerifiedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderPayedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderPaymentFailedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderShippedEvent.class, orderId));
                    assertEquals(0, countForOrder(OrderCompletedEvent.class, orderId));
                });
    }


    @Test
    void failed_stock_reservation_does_not_publish_success_events(Scenario scenario) {
        ProductEntity product = createProduct();
        Integer orderId = 603;
        OrderDetails details = new OrderDetails(
                orderId,
                USER_ID,
                "attempt-603",
                List.of(new OrderedItem(11, product.getId(), new BigDecimal("15.00"))),
                null,
                new BigDecimal("165.00")
        );

        assertThrows(BusinessException.class, () -> scenario.stimulate(
                        () -> stockService.updateProductQuantity(details)
                )
                .andCleanup(() -> {
                    assertEquals(10, persistedProduct(product.getId()).getAmountInStock());
                    products.deleteById(product.getId());
                })
                .andWaitForEventOfType(OrderProductStockVerifiedEvent.class)
                .toArrive());

        assertEquals(0, countForOrder(OrderProductStockVerifiedEvent.class, orderId));
        assertEquals(0, countForOrder(OrderPayedEvent.class, orderId));
        assertEquals(0, countForOrder(OrderShippedEvent.class, orderId));
    }

    private OrderRequest orderRequest(Integer productId, String paymentToken) {
        return new OrderRequest(
                USER_ID,
                List.of(new OrderedItem(productId, 2)),
                paymentToken,
                null
        );
    }

    private ProductEntity createProduct() {
        return products.saveAndFlush(new ProductEntity("Saga Widget", new BigDecimal("15.00"), 10));
    }

    private void removeFixtures(Order order, ProductEntity product) {
        orders.deleteById(order.getId());
        products.deleteById(product.getId());
    }

    private OrderEntity persistedOrder(Integer orderId) {
        return orders.findById(orderId).orElseThrow();
    }

    private ProductEntity persistedProduct(Integer productId) {
        return products.findById(productId).orElseThrow();
    }

    private <T> long countForOrder(Class<T> eventType, Integer orderId) {
        return events.stream(eventType)
                .filter(event -> orderId.equals(orderIdOf(event)))
                .count();
    }

    private Integer orderIdOf(Object event) {
        if (event instanceof OrderPlacedEvent placed) return placed.orderDetails().orderId();
        if (event instanceof OrderProductStockVerifiedEvent stock) return stock.orderDetails().orderId();
        if (event instanceof OrderPayedEvent paid) return paid.orderDetails().orderId();
        if (event instanceof OrderPaymentFailedEvent failed) return failed.orderDetails().orderId();
        if (event instanceof OrderShippedEvent shipped) return shipped.orderDetails().orderId();
        if (event instanceof OrderStockFailedEvent failed) return failed.orderId();
        if (event instanceof OrderCanceledEvent canceled) return canceled.orderId();
        if (event instanceof OrderCompletedEvent completed) return completed.orderId();
        throw new IllegalArgumentException("Unsupported order event: " + event.getClass().getName());
    }
}
