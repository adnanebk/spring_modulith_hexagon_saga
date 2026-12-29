package com.example.demo.coupon.public_api;

import org.springframework.modulith.NamedInterface;

import java.math.BigDecimal;

@NamedInterface("public-api")
public record AppliedCouponSummary(BigDecimal discountAmount, BigDecimal originalAmount, String discountType) {
}
