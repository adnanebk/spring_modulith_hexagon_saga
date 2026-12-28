package com.example.demo.coupon;

import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponRule;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.RuleType;
import com.example.demo.coupon.domain.validators.MinAmountValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StartDateCouponAcceptanceTest {

    @Test
    void future_start_date_does_not_prevent_coupon_application_when_other_rules_pass() {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                couponStartingOn("FUTURE", LocalDate.of(2027, 1, 1)),
                List.of(new MinAmountValidator())
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "FUTURE",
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

    private static Coupon couponStartingOn(String code, LocalDate startDate) {
        CouponRule minimumOrderRule = new CouponRule();
        minimumOrderRule.setCouponId(10);
        minimumOrderRule.setType(RuleType.MINIMUM_AMOUNT);
        minimumOrderRule.setValue("50.00");

        Coupon coupon = new Coupon();
        coupon.setId(10);
        coupon.setCode(code);
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setStartDate(startDate);
        coupon.setRules(List.of(minimumOrderRule));
        return coupon;
    }
}
