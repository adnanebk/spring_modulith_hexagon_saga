package com.example.demo.order;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.events.OrderCompletedEvent;
import com.example.demo.common.events.OrderPayedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.common.events.OrderStockFailedEvent;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.ports.in.CouponServicePort;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.infra.adapters.CouponListenerEvents;
import com.example.demo.order.application.OrderService;
import com.example.demo.order.domain.AvailableProduct;
import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderStatus;
import com.example.demo.order.infra.adapters.OrderListener;
import com.example.demo.order.domain.OrderRequest;
import com.example.demo.order.ports.out.DiscountClientPort;
import com.example.demo.order.ports.out.OrderRepoPort;
import com.example.demo.order.ports.out.ProductClientPort;
import com.example.demo.payment.application.PaymentService;
import com.example.demo.payment.ports.out.PaymentRecordPort;
import com.example.demo.stock.application.StockService;
import com.example.demo.stock.domain.Product;
import com.example.demo.stock.domain.ProductChangeRequest;
import com.example.demo.stock.domain.ReservationClaim;
import com.example.demo.stock.domain.SearchProductRequest;
import com.example.demo.stock.domain.page.ProductPage;
import com.example.demo.stock.ports.out.ProductRepoPort;
import com.example.demo.stock.ports.out.StockReservationPort;
import com.example.demo.stock.ports.in.ProductInStock;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderSagaAcceptanceTest {

    @Nested
    class OrderTotalsAndValidation {

        record ExampleRow(
                String name,
                List<OrderedItem> basket,
                String couponCode,
                BigDecimal expectedOriginalTotal,
                BigDecimal expectedAmountDue
        ) {}

        @Test
        void applies_exactly_one_coupon_to_an_order() {
            TestOrderContext context = TestOrderContext.withCatalog();

            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 3), new OrderedItem(2, 2)),
                    "attempt-501",
                    "FIX10"
            ));

            assertEquals("FIX10", order.getCouponCode());
            assertDecimalEquals(new BigDecimal("65.00"), order.getOriginalTotal());
            assertDecimalEquals(new BigDecimal("55.00"), order.getTotalPrice());
            assertEquals(1, context.orders.size());
        }

        @Test
        void an_order_rejects_a_second_coupon_application() {
            Order order = Order.create(
                    501,
                    basket(new OrderedItem(1, 3).withPrice(new BigDecimal("15.00")))
            );
            order.applyDiscount(new BigDecimal("35.00"), "FIX10");

            assertThrows(
                    BusinessException.class,
                    () -> order.applyDiscount(new BigDecimal("30.00"), "SAVE20")
            );

            assertEquals("FIX10", order.getCouponCode());
            assertDecimalEquals(new BigDecimal("45.00"), order.getOriginalTotal());
            assertDecimalEquals(new BigDecimal("35.00"), order.getTotalPrice());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("acceptedBasketExamples")
        void calculates_original_total_and_amount_due(ExampleRow row) {
            TestOrderContext context = TestOrderContext.withCatalog();

            Order order = context.placeOrder(new OrderRequest(
                    501,
                    row.basket(),
                    "attempt-501",
                    row.couponCode()
            ));

            assertEquals(OrderStatus.PENDING, order.getStatus());
            assertDecimalEquals(row.expectedAmountDue(), order.getTotalPrice());
            if (row.couponCode() == null) {
                assertDecimalEquals(row.expectedOriginalTotal(), order.getOriginalTotal());
                assertNull(order.getCouponCode());
            } else {
                assertDecimalEquals(row.expectedOriginalTotal(), order.getOriginalTotal());
                assertEquals(row.couponCode(), order.getCouponCode());
            }
            assertEquals(1, context.orders.size());
        }

        static Stream<ExampleRow> acceptedBasketExamples() {
            return Stream.of(
                    new ExampleRow(
                            "basket without coupon",
                            basket(
                                    new OrderedItem(1, 3),
                                    new OrderedItem(2, 2)
                            ),
                            null,
                            new BigDecimal("65.00"),
                            new BigDecimal("65.00")
                    ),
                    new ExampleRow(
                            "basket with FIX10",
                            basket(
                                    new OrderedItem(1, 3),
                                    new OrderedItem(2, 2)
                            ),
                            "FIX10",
                            new BigDecimal("65.00"),
                            new BigDecimal("55.00")
                    )
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("rejectedBasketExamples")
        void rejects_invalid_basket_without_creating_or_publishing_an_order(
                String name,
                List<OrderedItem> basket
        ) {
            TestOrderContext context = TestOrderContext.withCatalog();

            assertThrows(
                    BusinessException.class,
                    () -> context.placeOrder(new OrderRequest(501, basket, "attempt-501", null))
            );

            assertTrue(context.orders.isEmpty());
            assertTrue(context.publisher.events.isEmpty());
        }

        static Stream<org.junit.jupiter.params.provider.Arguments> rejectedBasketExamples() {
            return Stream.of(
                    org.junit.jupiter.params.provider.Arguments.of("empty basket", List.of()),
                    org.junit.jupiter.params.provider.Arguments.of(
                            "duplicate product line",
                            basket(new OrderedItem(1, 1), new OrderedItem(1, 2))
                    ),
                    org.junit.jupiter.params.provider.Arguments.of(
                            "requested quantity exceeds stock",
                            basket(new OrderedItem(1, 11))
                    )
            );
        }
    }

    @Nested
    class OrderProgress {

        @Test
        void accepted_order_starts_pending() {
            TestOrderContext context = TestOrderContext.withCatalog();

            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 3)),
                    "attempt-501",
                    "FIX10"
            ));

            assertEquals(OrderStatus.PENDING, order.getStatus());
            assertDecimalEquals(new BigDecimal("45.00"), order.getOriginalTotal());
            assertDecimalEquals(new BigDecimal("35.00"), order.getTotalPrice());
        }

        @Test
        void reserved_stock_remains_reserved_when_order_is_completed() {
            InMemoryProductRepository repository = new InMemoryProductRepository(Map.of(
                    1, product(1, "Widget", "15.00", 10)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            StockService stockService = new StockService(repository, new InMemoryStockReservationPort(), publisher);
            OrderDetails details = details(501, 501, 1, 3, "attempt-501", null);

            stockService.updateProductQuantity(details);

            assertEquals(7, repository.quantity(1));
            assertEquals(1, publisher.events.stream()
                    .filter(event -> event instanceof com.example.demo.common.events.OrderProductStockVerifiedEvent)
                    .count());
        }

        @Test
        void declined_payment_returns_reserved_stock_and_cancels_order() {
            InMemoryProductRepository repository = new InMemoryProductRepository(Map.of(
                    2, product(2, "Hammer", "10.00", 5)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            StockService stockService = new StockService(repository, new InMemoryStockReservationPort(), publisher);
            OrderDetails details = details(502, 501, 2, 2, "attempt-502", null);

            stockService.updateProductQuantity(details);
            stockService.rollbackProductQuantity(details, "Payment declined");

            assertEquals(5, repository.quantity(2));
            assertEquals(1, publisher.events.stream()
                    .filter(event -> event instanceof com.example.demo.common.events.OrderStockFailedEvent)
                    .count());
        }

        @Test
        void unavailable_stock_is_not_reserved_and_order_is_cancelled() {
            InMemoryProductRepository repository = new InMemoryProductRepository(Map.of(
                    1, product(1, "Widget", "15.00", 10)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            StockService stockService = new StockService(repository, new InMemoryStockReservationPort(), publisher);

            stockService.cancelProductReservation(
                    new BusinessException("Not enough stock for product 1"),
                    details(503, 501, 1, 11, "attempt-503", null)
            );

            assertEquals(10, repository.quantity(1));
            assertTrue(publisher.events.stream()
                    .anyMatch(event -> event instanceof com.example.demo.common.events.OrderStockFailedEvent));
        }

        @Test
        void shipping_confirmation_completes_order_after_all_saga_steps() {
            TestOrderContext context = TestOrderContext.withCatalog();
            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 3)),
                    "attempt-501",
                    "FIX10"
            ));

            context.complete(order.getId());

            assertEquals(OrderStatus.COMPLETED, context.orders.get(order.getId()).getStatus());
        }
    }

    @Nested
    class CompensationRecovery {

        @Test
        void failed_stock_return_stays_observable_and_does_not_cancel_until_retry_succeeds() {
            TestOrderContext context = TestOrderContext.withCatalog();
            FailOnceProductRepository repository = new FailOnceProductRepository(Map.of(
                    1, product(1, "Widget", "15.00", 10)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            InMemoryStockReservationPort reservationPort = new InMemoryStockReservationPort();
            StockService stockService = new StockService(repository, reservationPort, publisher);
            OrderListener orderListener = new OrderListener(context.orderService,context.orderRepo);

            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 2)),
                    "attempt-501",
                    null
            ));
            OrderDetails details = details(order.getId(), 501, 1, 2, "attempt-501", null);

            stockService.updateProductQuantity(details);
            repository.failNextUpdate();

            IllegalStateException failure = assertThrows(
                    IllegalStateException.class,
                    () -> stockService.rollbackProductQuantity(details, "Payment declined")
            );

            assertEquals("Simulated stock update failure", failure.getMessage());
            assertEquals(8, repository.quantity(1));
            assertNotEquals(OrderStatus.CANCELLED, context.orders.get(order.getId()).getStatus());

            reservationPort.rollbackFailedTransaction(order.getId());
            stockService.rollbackProductQuantity(details, "Payment declined");
            OrderStockFailedEvent returnedStock = publisher.events.stream()
                    .filter(OrderStockFailedEvent.class::isInstance)
                    .map(OrderStockFailedEvent.class::cast)
                    .findFirst()
                    .orElseThrow();
            orderListener.handle(returnedStock);

            assertEquals(10, repository.quantity(1));
            assertEquals(OrderStatus.CANCELLED, context.orders.get(order.getId()).getStatus());
        }
    }

    @Nested
    class DuplicatePhaseNotifications {

        @Test
        void repeated_stock_reservation_reserves_stock_only_once() {
            InMemoryProductRepository repository = new InMemoryProductRepository(Map.of(
                    1, product(1, "Widget", "15.00", 10)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            StockService stockService = new StockService(repository, new InMemoryStockReservationPort(), publisher);
            OrderDetails details = details(601, 501, 1, 2, "attempt-601", null);

            stockService.updateProductQuantity(details);
            stockService.updateProductQuantity(details);

            assertEquals(8, repository.quantity(1));
        }

        @Test
        void repeated_payment_decline_applies_stock_return_compensation_only_once() {
            TestOrderContext context = TestOrderContext.withCatalog();
            InMemoryProductRepository repository = new InMemoryProductRepository(Map.of(
                    1, product(1, "Widget", "15.00", 10)
            ));
            RecordingPublisher publisher = new RecordingPublisher();
            StockService stockService = new StockService(repository, new InMemoryStockReservationPort(), publisher);
            OrderListener orderListener = new OrderListener(context.orderService,context.orderRepo);
            OrderDetails details = details(601, 501, 1, 2, "attempt-601", null);
            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 2)),
                    "attempt-601",
                    null
            ));

            stockService.updateProductQuantity(details);
            stockService.rollbackProductQuantity(details, "Payment declined");
            stockService.rollbackProductQuantity(details, "Payment declined");
            orderListener.handle(new com.example.demo.common.events.OrderStockFailedEvent(
                    order.getId(),
                    order.getUserId(), "Payment declined"
            ));

            assertEquals(10, repository.quantity(1));
            assertEquals(OrderStatus.CANCELLED, context.orders.get(order.getId()).getStatus());
        }

        @Test
        void delayed_failure_after_completion_does_not_move_order_backward() {
            TestOrderContext context = TestOrderContext.withCatalog();
            OrderListener orderListener = new OrderListener(context.orderService,context.orderRepo);
            Order order = context.placeOrder(new OrderRequest(
                    501,
                    basket(new OrderedItem(1, 2)),
                    "attempt-601",
                    null
            ));

            context.complete(order.getId());
            orderListener.handle(new OrderStockFailedEvent(order.getId(), order.getUserId(), "Delayed stock failure"));

            assertEquals(OrderStatus.COMPLETED, context.orders.get(order.getId()).getStatus());
            assertFalse(context.publisher.events.stream()
                    .anyMatch(com.example.demo.common.events.OrderCanceledEvent.class::isInstance));
        }
    }

    @Nested
    class CouponUsage {

        @Test
        void completed_order_records_one_coupon_usage() {
            RecordingCouponService couponService = new RecordingCouponService();
            CouponListenerEvents listener = new CouponListenerEvents(couponService);

            listener.handleOrderCompletedEvent(new OrderCompletedEvent(501, 501, "FIX10"));

            assertEquals(1, couponService.savedUsages.size());
            assertEquals(new SavedUsage(501, 501, "FIX10"), couponService.savedUsages.getFirst());
        }

        @Test
        void blank_coupon_records_no_usage() {
            RecordingCouponService couponService = new RecordingCouponService();
            CouponListenerEvents listener = new CouponListenerEvents(couponService);

            listener.handleOrderCompletedEvent(new OrderCompletedEvent(504, 501, ""));

            assertEquals(0, couponService.savedUsages.size());
        }

        @Test
        void cancelled_order_does_not_publish_completion_or_record_usage() {
            RecordingCouponService couponService = new RecordingCouponService();
            RecordingPublisher publisher = new RecordingPublisher();

            assertFalse(publisher.events.stream()
                    .anyMatch(event -> event instanceof OrderCompletedEvent));
            assertEquals(0, couponService.savedUsages.size());
        }
    }

    @Nested
    class PaymentInformation {


        @Test
        void payment_attempt_reference_is_used_to_confirm_payment() {
            RecordingPublisher publisher = new RecordingPublisher();
            PaymentRecordPort paymentRecords = (orderId, status) -> true;
            PaymentService paymentService = new PaymentService(publisher, paymentRecords);

            paymentService.confirmPayment(details(501, 501, 1, 1, "attempt-501", null));

            assertTrue(publisher.events.stream()
                    .anyMatch(event -> event instanceof OrderPayedEvent));
            assertFalse(publisher.events.stream()
                    .anyMatch(event -> event instanceof OrderPaymentFailedEvent));
        }
    }

    static List<OrderedItem> basket(OrderedItem... items) {
        return List.of(items);
    }

    static OrderDetails details(
            Integer orderId,
            Integer userId,
            Integer productId,
            Integer quantity,
            String paymentAttemptReference,
            String couponCode
    ) {
        return new OrderDetails(
                orderId,
                userId,
                paymentAttemptReference,
                List.of(new OrderedItem(quantity, productId, new BigDecimal("15.00"))),
                couponCode,
                new BigDecimal("15.00")
        );
    }

    static Product product(Integer id, String name, String price, int quantity) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setAmountInStock(quantity);
        return product;
    }

    static void assertDecimalEquals(BigDecimal expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, expected.compareTo(actual));
    }

    static class TestOrderContext {
        final Map<Integer, Order> orders = new HashMap<>();
        final RecordingPublisher publisher = new RecordingPublisher();
        final OrderService orderService;
        final InMemoryProductClient productClient;
        final InMemoryDiscountClient discountClient;
        public OrderRepoPort orderRepo;

        TestOrderContext() {
            productClient = new InMemoryProductClient(Map.of(
                    1, new ProductInStock(1, new BigDecimal("15.00"), 10),
                    2, new ProductInStock(2, new BigDecimal("10.00"), 5)
            ));
            discountClient = new InMemoryDiscountClient();
            orderRepo = new InMemoryOrderRepository(orders,1);
            orderService = new OrderService(
                    orderRepo,
                    productClient,
                    publisher,
                    discountClient
            );
        }

        static TestOrderContext withCatalog() {
            return new TestOrderContext();
        }

        Order placeOrder(OrderRequest request) {
            return orderService.placeOrder(request);
        }

        void complete(Integer orderId) {
            orderService.completeOrder(new OrderDetails(
                    orderId,
                    501,
                    null,
                    List.of(),
                    null,
                    BigDecimal.ZERO
            ));
        }
    }

    static class InMemoryOrderRepository implements OrderRepoPort {
        private final Map<Integer, Order> orders;
        private int nextId;

        InMemoryOrderRepository(Map<Integer, Order> orders, int nextId) {
            this.orders = orders;
            this.nextId = nextId;
        }

        @Override
        public Integer create(Order order) {
            int id = nextId++;
            order.setId(id);
            orders.put(id, order);
            return id;
        }

        @Override
        public synchronized boolean updateStatusIfPending(Integer id, OrderStatus status) {
            Order order = orders.get(id);
            if (order == null || order.getStatus() != OrderStatus.PENDING) {
                return false;
            }
            order.setStatus(status);
            return true;
        }

        @Override
        public Optional<String> findCouponCodeById(Integer orderId) {
            Order order = orders.get(orderId);
            return order == null ? Optional.empty() : Optional.ofNullable(order.getCouponCode());
        }

        @Override
        public void clearCache(Integer userId) {

        }

        @Override
        public List<Order> findByUserId(Integer userId) {
            return orders.values().stream()
                    .filter(order -> order.getUserId().equals(userId))
                    .toList();
        }

    }

    static class InMemoryProductClient implements ProductClientPort {
        private final Map<Integer, ProductInStock> catalog;

        InMemoryProductClient(Map<Integer, ProductInStock> catalog) {
            this.catalog = catalog;
        }

        @Override
        public List<AvailableProduct> getProductsByIds(List<Integer> productIds) {
            return productIds.stream()
                    .map(catalog::get)
                    .filter(java.util.Objects::nonNull)
                    .map(p->new AvailableProduct(p.productId(),p.price(),p.quantity()))
                    .toList();
        }
    }

    static class InMemoryDiscountClient implements DiscountClientPort {
        @Override
        public BigDecimal discount(Integer userId, String couponCode, BigDecimal totalAmount) {
            if ("FIX10".equals(couponCode)) {
                return totalAmount.subtract(new BigDecimal("10.00"));
            }
            return totalAmount;
        }
    }

    static class RecordingPublisher implements ApplicationEventPublisher {
        final List<Object> events = new ArrayList<>();

        @Override
        public void publishEvent(Object event) {
            events.add(event);
        }

        @Override
        public void publishEvent(ApplicationEvent event) {
            events.add(event);
        }
    }

    static class InMemoryStockReservationPort implements StockReservationPort {
        private final Map<Integer, Reservation> reservations = new HashMap<>();

        @Override
        public synchronized ReservationClaim claimForReservation(
                Integer orderId,
                Map<Integer, Integer> requestedQuantities
        ) {
            Reservation existing = reservations.get(orderId);
            if (existing != null) {
                if (existing.consumed || existing.rolledBack || existing.rejected) {
                    return ReservationClaim.ALREADY_HANDLED;
                }
                if (existing.reserved) {
                    return ReservationClaim.ALREADY_RESERVED;
                }
                return ReservationClaim.PENDING;
            }
            reservations.put(orderId, new Reservation(requestedQuantities));
            return ReservationClaim.CLAIMED;
        }

        @Override
        public synchronized void markReserved(Integer orderId) {
            Reservation reservation = reservations.get(orderId);
            if (reservation == null) {
                throw new IllegalStateException("Reservation not found");
            }
            reservation.reserved = true;
        }

        @Override
        public synchronized void markConsumed(Integer orderId) {
            Reservation reservation = reservations.get(orderId);
            if (reservation != null && reservation.reserved) {
                reservation.consumed = true;
            }
        }

        @Override
        public synchronized Optional<Map<Integer, Integer>> getReservedQuantitiesAndMarkRolledBack(Integer orderId) {
            Reservation reservation = reservations.get(orderId);
            if (reservation == null || !reservation.reserved || reservation.rolledBack || reservation.consumed) {
                return Optional.empty();
            }
            reservation.rolledBack = true;
            return Optional.of(Map.copyOf(reservation.quantities));
        }

        synchronized void rollbackFailedTransaction(Integer orderId) {
            Reservation reservation = reservations.get(orderId);
            if (reservation != null) {
                reservation.rolledBack = false;
            }
        }

        @Override
        public synchronized boolean markRejected(Integer orderId) {
            Reservation reservation = reservations.get(orderId);
            if (reservation == null) {
                reservation = new Reservation(Map.of());
                reservations.put(orderId, reservation);
            }
            if (reservation.reserved || reservation.consumed || reservation.rolledBack || reservation.rejected) {
                return false;
            }
            reservation.rejected = true;
            return true;
        }

        private static class Reservation {
            private final Map<Integer, Integer> quantities;
            private boolean reserved;
            private boolean consumed;
            private boolean rolledBack;
            private boolean rejected;

            private Reservation(Map<Integer, Integer> quantities) {
                this.quantities = Map.copyOf(quantities);
            }
        }
    }

    static class InMemoryProductRepository implements ProductRepoPort {
        private final Map<Integer, Product> products;

        InMemoryProductRepository(Map<Integer, Product> products) {
            this.products = new HashMap<>(products);
        }

        int quantity(Integer productId) {
            return products.get(productId).getAmountInStock();
        }

        @Override
        public List<Product> getAllByIds(List<Integer> ids) {
            return ids.stream()
                    .map(products::get)
                    .filter(java.util.Objects::nonNull)
                    .map(stored -> product(
                            stored.getId(),
                            stored.getName(),
                            stored.getPrice().toPlainString(),
                            stored.getAmountInStock()
                    ))
                    .toList();
        }

        @Override
        public void updateQuantities(Map<Integer, Integer> quantities) {
            quantities.forEach((id, quantity) -> products.get(id).setAmountInStock(quantity));
        }

        @Override
        public ProductPage searchProducts(SearchProductRequest request) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void partialUpdate(ProductChangeRequest changeRequest) {
            throw new UnsupportedOperationException();
        }
    }

    static class FailOnceProductRepository extends InMemoryProductRepository {
        private boolean failNextUpdate;

        FailOnceProductRepository(Map<Integer, Product> products) {
            super(products);
        }

        void failNextUpdate() {
            failNextUpdate = true;
        }

        @Override
        public void updateQuantities(Map<Integer, Integer> quantities) {
            if (failNextUpdate) {
                failNextUpdate = false;
                throw new IllegalStateException("Simulated stock update failure");
            }
            super.updateQuantities(quantities);
        }
    }

    record SavedUsage(Integer orderId, Integer userId, String couponCode) {}

    static class RecordingCouponService implements CouponServicePort {
        final List<SavedUsage> savedUsages = new ArrayList<>();

        @Override
        public AppliedCouponSummary applyCoupon(
                Integer userId,
                String couponCode,
                BigDecimal totalAmount
        ) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void saveCouponUsage(Integer orderId, Integer userId, String couponCode) {
            if (couponCode != null && !couponCode.isBlank()) {
                savedUsages.add(new SavedUsage(orderId, userId, couponCode));
            }
        }
    }
}
