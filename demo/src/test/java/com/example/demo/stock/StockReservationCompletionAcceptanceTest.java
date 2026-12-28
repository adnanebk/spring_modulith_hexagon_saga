package com.example.demo.stock;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.events.OrderCompletedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.stock.application.StockService;
import com.example.demo.stock.infra.adapters.repo.ProductSpringRepo;
import com.example.demo.stock.infra.adapters.repo.StockReservationSpringRepo;
import com.example.demo.stock.infra.entities.ProductEntity;
import com.example.demo.stock.infra.entities.StockReservationEntity;
import com.example.demo.stock.infra.entities.StockReservationStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
class StockReservationCompletionAcceptanceTest {

    private static final Integer ORDER_ID = 940_221;

    @Autowired
    private StockService stockService;

    @Autowired
    private ProductSpringRepo products;

    @Autowired
    private StockReservationSpringRepo reservations;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private EventPublicationRegistry eventPublications;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Integer productId;

    @AfterEach
    void removeFixtures() {
        if (reservations.existsById(ORDER_ID)) {
            reservations.deleteById(ORDER_ID);
        }
        if (productId != null) {
            products.deleteById(productId);
        }
    }

    @Test
    void completed_order_keeps_reserved_stock_after_delayed_duplicate_payment_failures() {
        ProductEntity product = products.saveAndFlush(
                new ProductEntity("Completed Order Widget", new BigDecimal("15.00"), 10)
        );
        productId = product.getId();
        OrderDetails orderDetails = new OrderDetails(
                ORDER_ID,
                940_220,
                "attempt-940221",
                List.of(new OrderedItem(2, productId, new BigDecimal("15.00"))),
                null,
                new BigDecimal("30.00")
        );

        stockService.updateProductQuantity(orderDetails);
        assertEquals(8, products.findById(productId).orElseThrow().getAmountInStock());
        assertEquals(StockReservationStatus.RESERVED, reservation().getStatus());

        OrderCompletedEvent completedEvent = new OrderCompletedEvent(ORDER_ID, 940_220, null);
        publishEvent(completedEvent);
        awaitEventHandling(completedEvent);
        assertEquals(StockReservationStatus.CONSUMED, reservation().getStatus());

        OrderPaymentFailedEvent delayedFailure =
                new OrderPaymentFailedEvent(orderDetails, "Delayed payment failure");
        publishEvent(delayedFailure);
        awaitEventHandling(delayedFailure);
        publishEvent(delayedFailure);
        awaitEventHandling(delayedFailure);

        assertEquals(StockReservationStatus.CONSUMED, reservation().getStatus());
        assertEquals(8, products.findById(productId).orElseThrow().getAmountInStock());
    }

    private StockReservationEntity reservation() {
        return reservations.findById(ORDER_ID).orElseThrow();
    }

    private void publishEvent(Object event) {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));
    }

    private void awaitEventHandling(Object event) {
        await().atMost(Duration.ofSeconds(5)).until(() ->
                eventPublications.findIncompletePublications().stream()
                        .noneMatch(publication -> event.equals(publication.getEvent()))
        );
    }
}
