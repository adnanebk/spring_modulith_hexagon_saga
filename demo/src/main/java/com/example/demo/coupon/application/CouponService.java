package com.example.demo.coupon.application;

import com.example.demo.common.exceptions.ResourceNotFoundException;
import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponUsage;
import com.example.demo.coupon.domain.validators.CouponRuleValidator;
import com.example.demo.coupon.ports.out.CouponRepositoryPort;
import com.example.demo.coupon.ports.in.CouponServicePort;
import com.example.demo.coupon.ports.out.CouponUsageRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CouponService implements CouponServicePort {

    private final CouponRepositoryPort couponRepositoryPort;
    private final CouponRuleValidator couponValidator;
    private final CouponUsageRepositoryPort couponUsageRepositoryPort;

    public CouponService(CouponRepositoryPort couponRepositoryPort, CouponRuleValidator couponValidator, CouponUsageRepositoryPort couponUsageRepositoryPort) {
        this.couponRepositoryPort = couponRepositoryPort;
        this.couponValidator = couponValidator;
        this.couponUsageRepositoryPort = couponUsageRepositoryPort;
    }

    @Override
    public AppliedCouponSummary applyCoupon(
            Integer userId,
            String couponCode,
            BigDecimal totalAmount
    ) {

        Coupon coupon = findCouponByCode(couponCode);
        List<CouponUsage> usageHistory = couponUsageRepositoryPort.findAllByUserIdAndCouponId(userId, coupon.getId());



        coupon.validateEligibility(usageHistory, totalAmount, couponValidator);

        BigDecimal discountAmount =
                coupon.calculateFinalAmount(totalAmount);

        return new AppliedCouponSummary(
                discountAmount,
                totalAmount,
                coupon.getDiscountType().toString()
        );
    }



    @Transactional
    @Override
    public void saveCouponUsage(Integer orderId, Integer userId,String couponCode) {
        if(StringUtils.hasText(couponCode)){
            Integer couponId = findCouponByCode(couponCode).getId();
            boolean alreadyRecorded = couponUsageRepositoryPort
                    .findAllByUserIdAndCouponId(userId, couponId)
                    .stream()
                    .anyMatch(usage ->
                            orderId != null
                                    && orderId.equals(usage.getOrderId())
                    );
            if (alreadyRecorded) {
                return;
            }

            CouponUsage couponUsage = new CouponUsage(couponId,orderId,userId);
            couponUsageRepositoryPort.save(couponUsage);
        }

    }


    private Coupon findCouponByCode(String couponCode) {
        return couponRepositoryPort.findByCode(couponCode)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon code not found"));
    }
}
