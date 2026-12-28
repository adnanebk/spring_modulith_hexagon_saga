package com.example.demo.coupon;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponRule;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.RuleType;
import com.example.demo.coupon.domain.validators.OncerPerUserValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OncePerUserCouponAcceptanceTest {

    @Test
    void once_per_user_coupon_passes_before_a_completed_usage_exists() {
        CouponAcceptanceTestSupport.InMemoryCouponUsageRepository usageRepository =
                new CouponAcceptanceTestSupport.InMemoryCouponUsageRepository();
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                oncePerUserCoupon("ONCE", 4),
                List.of(new OncerPerUserValidator()),
                usageRepository
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "ONCE",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                new BigDecimal("90.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
        assertEquals(
                0,
                usageRepository.findAllByUserIdAndCouponId(3, 4).size()
        );
    }

    @Test
    void once_per_user_coupon_is_rejected_after_completion_records_usage() {
        CouponAcceptanceTestSupport.InMemoryCouponUsageRepository usageRepository =
                new CouponAcceptanceTestSupport.InMemoryCouponUsageRepository();
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                oncePerUserCoupon("ONCE", 4),
                List.of(new OncerPerUserValidator()),
                usageRepository
        );

        couponService.saveCouponUsage(501, 3, "ONCE");

        assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "ONCE",
                        new BigDecimal("100.00")
                )
        );
        assertEquals(1, usageRepository.findAllByUserIdAndCouponId(3, 4).size());
    }

    @Test
    void once_per_user_coupon_can_be_used_again_when_this_shopper_has_no_completed_usage() {
        CouponAcceptanceTestSupport.InMemoryCouponUsageRepository usageRepository =
                new CouponAcceptanceTestSupport.InMemoryCouponUsageRepository();
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                oncePerUserCoupon("ONCE", 4),
                List.of(new OncerPerUserValidator()),
                usageRepository
        );

        couponService.saveCouponUsage(501, 7, "ONCE");

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "ONCE",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                new BigDecimal("90.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
        assertEquals(
                0,
                usageRepository.findAllByUserIdAndCouponId(3, 4).size()
        );
    }

    @Test
    void applying_a_coupon_to_an_incomplete_or_canceled_order_does_not_record_usage() {
        CouponAcceptanceTestSupport.InMemoryCouponUsageRepository usageRepository =
                new CouponAcceptanceTestSupport.InMemoryCouponUsageRepository();
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                oncePerUserCoupon("ONCE", 4),
                List.of(new OncerPerUserValidator()),
                usageRepository
        );

        couponService.applyCoupon(
                3,
                "ONCE",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                usageRepository.findAllByUserIdAndCouponId(3, 4).size()
        );
    }

    @Test
    void receiving_the_same_completed_order_event_twice_records_usage_only_once() {
        CouponAcceptanceTestSupport.InMemoryCouponUsageRepository usageRepository =
                new CouponAcceptanceTestSupport.InMemoryCouponUsageRepository();
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                oncePerUserCoupon("ONCE", 4),
                List.of(new OncerPerUserValidator()),
                usageRepository
        );

        couponService.saveCouponUsage(501, 3, "ONCE");
        couponService.saveCouponUsage(501, 3, "ONCE");

        assertEquals(
                1,
                usageRepository.findAllByUserIdAndCouponId(3, 4).size()
        );
    }

    private static Coupon oncePerUserCoupon(String code, Integer couponId) {
        CouponRule oncePerUserRule = new CouponRule();
        oncePerUserRule.setCouponId(couponId);
        oncePerUserRule.setType(RuleType.ONCE_PER_USER);
        oncePerUserRule.setValue("true");

        Coupon coupon = new Coupon();
        coupon.setId(couponId);
        coupon.setCode(code);
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(List.of(oncePerUserRule));
        return coupon;
    }
}
