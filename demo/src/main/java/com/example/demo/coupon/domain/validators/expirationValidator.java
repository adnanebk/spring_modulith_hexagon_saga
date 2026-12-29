package com.example.demo.coupon.domain.validators;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.domain.ApplyCouponRequest;
import com.example.demo.coupon.domain.RuleType;

import java.time.Clock;
import java.time.LocalDate;

public class expirationValidator implements RuleValidator {

    private final Clock clock;

    public expirationValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public RuleType getRuleType() {
        return RuleType.EXPIRATION;
    }

    @Override
    public void validate(ApplyCouponRequest applyCouponRequest, String ruleValue) {
        LocalDate today = LocalDate.now(clock);
        LocalDate startDate = applyCouponRequest.coupon().getStartDate();
        LocalDate endDate = applyCouponRequest.coupon().getEndDate();
        if (startDate != null && today.isBefore(startDate)) {
            throw new BusinessException("Coupon is not yet active");
        }
        if (endDate != null && today.isAfter(endDate)) {
            throw new BusinessException("Coupon expired");
        }
    }
}
