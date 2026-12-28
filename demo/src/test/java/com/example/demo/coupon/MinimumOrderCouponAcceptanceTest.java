package com.example.demo.coupon;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponRule;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.RuleType;
import com.example.demo.coupon.domain.validators.MinAmountValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MinimumOrderCouponAcceptanceTest {

    @Test
    void minimum_order_rule_passes_when_order_equals_minimum() {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                minimumOrderCoupon("MIN50", "50.00"),
                List.of(new MinAmountValidator())
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "MIN50",
                new BigDecimal("50.00")
        );

        assertEquals(
                0,
                new BigDecimal("40.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
        assertEquals(
                0,
                new BigDecimal("50.00").compareTo(result.originalAmount()),
                "Original order amount"
        );
    }

    @Test
    void minimum_order_rule_rejects_an_order_below_minimum() {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                minimumOrderCoupon("MIN50", "50.00"),
                List.of(new MinAmountValidator())
        );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "MIN50",
                        new BigDecimal("49.99")
                )
        );

        assertEquals("Minimum amount not met", exception.getMessage());
    }

    private static Coupon minimumOrderCoupon(String code, String minimumAmount) {
        CouponRule minimumOrderRule = new CouponRule();
        minimumOrderRule.setCouponId(3);
        minimumOrderRule.setType(RuleType.MINIMUM_AMOUNT);
        minimumOrderRule.setValue(minimumAmount);

        Coupon coupon = new Coupon();
        coupon.setId(3);
        coupon.setCode(code);
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(List.of(minimumOrderRule));
        return coupon;
    }
}
