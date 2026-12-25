package com.example.demo.coupon;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.domain.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponUsage;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.validators.CouponRuleValidator;
import com.example.demo.coupon.ports.CouponRepositoryPort;
import com.example.demo.coupon.ports.CouponUsageRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FixedCouponAcceptanceTest {

    record FixedCouponExample(
            String name,
            BigDecimal orderAmount,
            double fixedDiscount,
            BigDecimal expectedPayableAmount
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedFixedCouponExamples")
    void fixed_coupon_does_not_reduce_an_order_below_zero(FixedCouponExample example) {
        CouponService couponService = couponServiceFor(
                coupon("FIXED", example.fixedDiscount())
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "FIXED",
                example.orderAmount()
        );

        assertEquals(
                0,
                example.expectedPayableAmount().compareTo(result.discountAmount()),
                "Final payable amount"
        );
        assertEquals(
                0,
                example.orderAmount().compareTo(result.originalAmount()),
                "Original order amount"
        );
    }

    static Stream<FixedCouponExample> acceptedFixedCouponExamples() {
        return Stream.of(
                new FixedCouponExample(
                        "fixed discount is smaller than the order",
                        new BigDecimal("100.00"),
                        10.00,
                        new BigDecimal("90.00")
                ),
                new FixedCouponExample(
                        "fixed discount equals the order",
                        new BigDecimal("100.00"),
                        100.00,
                        BigDecimal.ZERO
                )
        );
    }

    @Test
    void fixed_discount_greater_than_order_is_rejected() {
        CouponService couponService = couponServiceFor(coupon("FIXED", 200.00));

        assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "FIXED",
                        new BigDecimal("100.00")
                )
        );
    }

    private static CouponService couponServiceFor(Coupon coupon) {
        return new CouponService(
                new InMemoryCouponRepository(Map.of(coupon.getCode(), coupon)),
                new CouponRuleValidator(List.of()),
                new InMemoryCouponUsageRepository()
        );
    }

    private static Coupon coupon(String code, double fixedDiscount) {
        Coupon coupon = new Coupon();
        coupon.setId(1);
        coupon.setCode(code);
        coupon.setDiscount(fixedDiscount);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(List.of());
        return coupon;
    }

    static class InMemoryCouponRepository implements CouponRepositoryPort {
        private final Map<String, Coupon> coupons;

        InMemoryCouponRepository(Map<String, Coupon> coupons) {
            this.coupons = new HashMap<>(coupons);
        }

        @Override
        public Optional<Coupon> findByCode(String couponCode) {
            return Optional.ofNullable(coupons.get(couponCode));
        }
    }

    static class InMemoryCouponUsageRepository implements CouponUsageRepositoryPort {
        @Override
        public List<CouponUsage> findAllByUserIdAndCouponId(
                Integer userId,
                Integer couponId
        ) {
            return List.of();
        }

        @Override
        public void save(CouponUsage couponUsage) {
        }
    }
}
