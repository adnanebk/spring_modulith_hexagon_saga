package com.example.demo.order.infra.adapters.clients;

import com.example.demo.coupon.ports.in.CouponServicePort;
import com.example.demo.order.ports.out.DiscountClientPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;


@Component
public class CouponClient implements DiscountClientPort {

    private final CouponServicePort couponServicePort;

    public CouponClient(CouponServicePort couponServicePort) {
        this.couponServicePort = couponServicePort;
    }


    @Override
    public BigDecimal discount(Integer userId,String couponCode, BigDecimal totalAmount) {
        return couponServicePort.applyCoupon(userId, couponCode, totalAmount).discountAmount();
    }
}
