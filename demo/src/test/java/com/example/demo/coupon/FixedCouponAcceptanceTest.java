package com.example.demo.coupon;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.DiscountType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.List;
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

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "FIXED",
                        new BigDecimal("100.00")
                )
        );

        assertEquals(
                "Fixed coupon discount of 200.0 exceeds order amount of 100.00",
                exception.getMessage()
        );
    }

    private static CouponService couponServiceFor(Coupon coupon) {
        return CouponAcceptanceTestSupport.couponServiceFor(coupon);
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

}
