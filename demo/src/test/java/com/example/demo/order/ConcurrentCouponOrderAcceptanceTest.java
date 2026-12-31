package com.example.demo.order;

import com.example.demo.common.data.OrderedItem;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponRule;
import com.example.demo.coupon.domain.CouponUsage;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.RuleType;
import com.example.demo.coupon.domain.validators.CouponRuleValidator;
import com.example.demo.coupon.domain.validators.OncerPerUserValidator;
import com.example.demo.coupon.ports.out.CouponUsageRepositoryPort;
import com.example.demo.order.application.OrderService;
import com.example.demo.order.domain.AvailableProduct;
import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderStatus;
import com.example.demo.order.infra.adapters.clients.CouponClient;
import com.example.demo.order.domain.OrderRequest;
import com.example.demo.order.ports.out.OrderRepoPort;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConcurrentCouponOrderAcceptanceTest {

    private static final Integer USER_ID = 501;
    private static final String COUPON_CODE = "ONCE";

    @Test
    void concurrent_orders_can_both_apply_a_once_per_user_coupon_before_usage_is_recorded() throws Exception {
        InMemoryCouponUsageRepository usageRepository = new InMemoryCouponUsageRepository();
        CouponService couponService = new CouponService(
                couponCode -> COUPON_CODE.equals(couponCode)
                        ? Optional.of(oncePerUserCoupon())
                        : Optional.empty(),
                new CouponRuleValidator(List.of(new OncerPerUserValidator())),
                usageRepository
        );
        InMemoryOrderRepository orderRepository = new InMemoryOrderRepository();
        OrderService orderService = new OrderService(
                orderRepository,
                productIds -> List.of(new AvailableProduct(1, new BigDecimal("20.00"), 10)),
                new NoopEventPublisher(),
                new CouponClient(couponService)
        );
        OrderRequest firstRequest = orderRequest("attempt-a");
        OrderRequest secondRequest = orderRequest("attempt-b");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Order> firstOrder = executor.submit(() -> orderService.placeOrder(firstRequest));
            Future<Order> secondOrder = executor.submit(() -> orderService.placeOrder(secondRequest));

            Order first = firstOrder.get(10, TimeUnit.SECONDS);
            Order second = secondOrder.get(10, TimeUnit.SECONDS);

            assertEquals(2, usageRepository.eligibilityReadCount());
            assertEquals(0, usageRepository.recordedUsageCount());
            assertEquals(2, orderRepository.orders().size());
            assertEquals(COUPON_CODE, first.getCouponCode());
            assertEquals(COUPON_CODE, second.getCouponCode());
            assertEquals(0, new BigDecimal("15.00").compareTo(first.getTotalPrice()));
            assertEquals(0, new BigDecimal("15.00").compareTo(second.getTotalPrice()));
            assertEquals(OrderStatus.PENDING, first.getStatus());
            assertEquals(OrderStatus.PENDING, second.getStatus());
        } finally {
            executor.shutdownNow();
        }
    }

    private static OrderRequest orderRequest(String paymentToken) {
        return new OrderRequest(
                USER_ID,
                List.of(new OrderedItem(1, 1, BigDecimal.ZERO)),
                paymentToken,
                COUPON_CODE
        );
    }

    private static Coupon oncePerUserCoupon() {
        CouponRule rule = new CouponRule();
        rule.setType(RuleType.ONCE_PER_USER);

        Coupon coupon = new Coupon();
        coupon.setId(1);
        coupon.setCode(COUPON_CODE);
        coupon.setDiscount(5.0);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(List.of(rule));
        return coupon;
    }

    private static final class InMemoryCouponUsageRepository implements CouponUsageRepositoryPort {
        private final CyclicBarrier simultaneousEligibilityReads = new CyclicBarrier(2);
        private final AtomicInteger eligibilityReadCount = new AtomicInteger();
        private final ConcurrentLinkedQueue<CouponUsage> usages = new ConcurrentLinkedQueue<>();

        @Override
        public List<CouponUsage> findAllByUserIdAndCouponId(
                Integer userId,
                Integer couponId
        ) {
            eligibilityReadCount.incrementAndGet();
            try {
                simultaneousEligibilityReads.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while synchronizing coupon eligibility reads", exception);
            } catch (BrokenBarrierException | TimeoutException exception) {
                throw new IllegalStateException("Coupon eligibility reads did not overlap", exception);
            }

            return usages.stream()
                    .filter(usage -> userId.equals(usage.getUserId()) && couponId.equals(usage.getCouponId()))
                    .toList();
        }

        @Override
        public void save(CouponUsage couponUsage) {
            usages.add(couponUsage);
        }

        int eligibilityReadCount() {
            return eligibilityReadCount.get();
        }

        int recordedUsageCount() {
            return usages.size();
        }
    }

    private static final class InMemoryOrderRepository implements OrderRepoPort {
        private final Map<Integer, Order> orders = new ConcurrentHashMap<>();
        private final AtomicInteger nextId = new AtomicInteger(1);

        @Override
        public Integer create(Order order) {
            int id = nextId.getAndIncrement();
            order.setId(id);
            orders.put(id, order);
            return id;
        }

        @Override
        public boolean updateStatusIfPending(Integer id, OrderStatus status) {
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
                    .filter(order -> userId.equals(order.getUserId()))
                    .toList();
        }

        List<Order> orders() {
            return List.copyOf(orders.values());
        }
    }

    private static final class NoopEventPublisher implements ApplicationEventPublisher {
        @Override
        public void publishEvent(Object event) {
        }

        @Override
        public void publishEvent(ApplicationEvent event) {
        }
    }
}
