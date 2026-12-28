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

class PercentageCouponAcceptanceTest {

    record PercentageCouponExample(
            String name,
            BigDecimal orderAmount,
            double percentage,
            BigDecimal expectedPayableAmount
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("percentageCouponExamples")
    void rounds_percentage_discounts_to_the_nearest_cent_using_half_up(
            PercentageCouponExample example
    ) {
        CouponService couponService = CouponAcceptanceTestSupport.couponServiceFor(
                percentageCoupon("PERCENTAGE", example.percentage())
        );

        AppliedCouponSummary result = couponService.applyCoupon(
                3,
                "PERCENTAGE",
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

    static Stream<PercentageCouponExample> percentageCouponExamples() {
        return Stream.of(
                new PercentageCouponExample(
                        "twenty percent discount",
                        new BigDecimal("100.00"),
                        20.00,
                        new BigDecimal("80.00")
                ),
                new PercentageCouponExample(
                        "discount with an exact half-cent rounds upward",
                        new BigDecimal("1.00"),
                        12.50,
                        new BigDecimal("0.87")
                )
        );
    }

    private static Coupon percentageCoupon(String code, double percentage) {
        Coupon coupon = new Coupon();
        coupon.setId(2);
        coupon.setCode(code);
        coupon.setDiscount(percentage);
        coupon.setDiscountType(DiscountType.PERCENTAGE);
        coupon.setRules(List.of());
        return coupon;
    }
}
