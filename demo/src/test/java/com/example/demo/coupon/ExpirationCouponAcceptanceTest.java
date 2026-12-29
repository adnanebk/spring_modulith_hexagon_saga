package com.example.demo.coupon;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponRule;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.domain.RuleType;
import com.example.demo.coupon.domain.validators.expirationValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExpirationCouponAcceptanceTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-25T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Test
    void coupon_expiring_today_remains_valid() {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                expirationCoupon("TODAY", LocalDate.of(2026, 12, 25)),
                List.of(new expirationValidator(CLOCK))
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "TODAY",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                new BigDecimal("90.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
    }

    @Test
    void coupon_expired_yesterday_is_rejected() {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                expirationCoupon("YESTERDAY", LocalDate.of(2026, 12, 24)),
                List.of(new expirationValidator(CLOCK))
        );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "YESTERDAY",
                        new BigDecimal("100.00")
                )
        );

        assertEquals("Coupon expired", exception.getMessage());
    }

    @Test
    void coupon_with_future_start_date_is_rejected() {
        Coupon coupon = expirationCoupon("FUTURE_START", LocalDate.of(2027, 1, 31));
        coupon.setStartDate(LocalDate.of(2026, 12, 26));
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                coupon,
                List.of(new expirationValidator(CLOCK))
        );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> couponService.applyCoupon(
                        3,
                        "FUTURE_START",
                        new BigDecimal("100.00")
                )
        );

        assertEquals("Coupon is not yet active", exception.getMessage());
    }

    @Test
    void coupon_with_null_end_date_remains_valid() {
        Coupon coupon = expirationCoupon("NO_END", LocalDate.of(2026, 12, 25));
        coupon.setEndDate(null);
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                coupon,
                List.of(new expirationValidator(CLOCK))
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "NO_END",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                new BigDecimal("90.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
    }

    @Test
    void coupon_with_null_rules_remains_valid() {
        Coupon coupon = new Coupon();
        coupon.setId(6);
        coupon.setCode("NO_RULES");
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(null);
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                coupon,
                List.of(new expirationValidator(CLOCK))
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "NO_RULES",
                new BigDecimal("100.00")
        );

        assertEquals(
                0,
                new BigDecimal("90.00").compareTo(result.discountAmount()),
                "Final payable amount"
        );
    }

    private static Coupon expirationCoupon(String code, LocalDate endDate) {
        CouponRule expirationRule = new CouponRule();
        expirationRule.setCouponId(5);
        expirationRule.setType(RuleType.EXPIRATION);
        expirationRule.setValue(endDate.toString());

        Coupon coupon = new Coupon();
        coupon.setId(5);
        coupon.setCode(code);
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setEndDate(endDate);
        coupon.setRules(List.of(expirationRule));
        return coupon;
    }
}
