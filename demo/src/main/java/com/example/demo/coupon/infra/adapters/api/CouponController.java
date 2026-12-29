package com.example.demo.coupon.infra.adapters.api;


import com.example.demo.coupon.infra.adapters.mappers.CouponMapper;
import com.example.demo.coupon.infra.dto.AppliedCouponResponseDto;
import com.example.demo.coupon.infra.dto.ApplyCouponRequestDto;
import com.example.demo.coupon.ports.in.CouponServicePort;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/coupons")
public class CouponController {

    private final CouponServicePort couponService;
    private final CouponMapper couponMapper;

    public CouponController(CouponServicePort couponService, CouponMapper couponMapper) {
        this.couponService = couponService;
        this.couponMapper = couponMapper;
    }

    @PostMapping("/{couponCode}/applications")
    public AppliedCouponResponseDto applyCoupon(@PathVariable String couponCode, @RequestBody ApplyCouponRequestDto request) {
        return couponMapper.toResponse(couponService.applyCoupon(request.userId(), couponCode, request.amount()));
    }

}
