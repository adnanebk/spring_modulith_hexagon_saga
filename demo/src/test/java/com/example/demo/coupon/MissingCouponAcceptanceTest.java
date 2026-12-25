package com.example.demo.coupon;

import com.example.demo.common.exceptions.ResourceNotFoundException;
import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.DiscountType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MissingCouponAcceptanceTest {

    record MissingCouponExample(String name, String couponCode) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingAndUnknownCouponExamples")
    void missing_or_unknown_coupon_code_is_not_found(MissingCouponExample example) {
        CouponService couponService =
                CouponAcceptanceTestSupport.couponServiceFor(knownCoupon());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> couponService.applyCoupon(
                        3,
                        example.couponCode(),
                        new BigDecimal("100.00")
                )
        );

        assertEquals("Coupon code not found", exception.getMessage());
    }

    static Stream<Arguments> missingAndUnknownCouponExamples() {
        return Stream.of(
                Arguments.of(new MissingCouponExample("unknown coupon code", "UNKNOWN")),
                Arguments.of(new MissingCouponExample("missing coupon code", null)),
                Arguments.of(new MissingCouponExample("blank coupon code", "   "))
        );
    }

    private static Coupon knownCoupon() {
        Coupon coupon = new Coupon();
        coupon.setId(11);
        coupon.setCode("KNOWN");
        coupon.setDiscount(10.00);
        coupon.setDiscountType(DiscountType.FIXED);
        coupon.setRules(List.of());
        return coupon;
    }
}
