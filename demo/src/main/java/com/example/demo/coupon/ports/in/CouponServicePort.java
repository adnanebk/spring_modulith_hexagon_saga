package com.example.demo.coupon.ports.in;

import com.example.demo.coupon.public_api.AppliedCouponSummary;
import org.springframework.modulith.NamedInterface;

import java.math.BigDecimal;

@NamedInterface("public-api")
public interface CouponServicePort {
    AppliedCouponSummary applyCoupon(Integer userId, String couponCode, BigDecimal totalAmount);


    void saveCouponUsage(Integer orderId, Integer userId,String couponCode);
}
