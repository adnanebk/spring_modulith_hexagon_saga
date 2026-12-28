package com.example.demo.coupon;

import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.DiscountType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CouponWithoutRulesAcceptanceTest {

    record CouponWithoutRulesExample(
            String name,
            DiscountType discountType,
            double discount,
            BigDecimal orderAmount,
            BigDecimal expectedPayableAmount
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("couponsWithoutConfiguredRules")
    void coupon_with_no_configured_rules_passes_eligibility(
            CouponWithoutRulesExample example
    ) {
        CouponService couponService =
                CouponAcceptanceTestSupport.couponServiceFor(
                        couponWithoutRules(
                                "NORULE",
                                example.discountType(),
                                example.discount()
                        )
                );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "NORULE",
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

    static Stream<CouponWithoutRulesExample> couponsWithoutConfiguredRules() {
        return Stream.of(
                new CouponWithoutRulesExample(
                        "fixed coupon with no rules",
                        DiscountType.FIXED,
                        10.00,
                        new BigDecimal("100.00"),
                        new BigDecimal("90.00")
                ),
                new CouponWithoutRulesExample(
                        "percentage coupon with no rules",
                        DiscountType.PERCENTAGE,
                        20.00,
                        new BigDecimal("100.00"),
                        new BigDecimal("80.00")
                )
        );
    }

    private static Coupon couponWithoutRules(
            String code,
            DiscountType discountType,
            double discount
    ) {
        Coupon coupon = new Coupon();
        coupon.setId(12);
        coupon.setCode(code);
        coupon.setDiscount(discount);
        coupon.setDiscountType(discountType);
        coupon.setRules(List.of());
        return coupon;
    }
}
