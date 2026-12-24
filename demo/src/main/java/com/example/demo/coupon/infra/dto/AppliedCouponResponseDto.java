package com.example.demo.coupon.infra.dto;

import java.math.BigDecimal;

public record AppliedCouponResponseDto(
        BigDecimal discountAmount,
        BigDecimal originalAmount,
        String discountType
) {
}
