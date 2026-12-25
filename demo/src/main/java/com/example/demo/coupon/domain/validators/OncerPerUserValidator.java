package com.example.demo.coupon.domain.validators;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.domain.ApplyCouponRequest;
import com.example.demo.coupon.domain.RuleType;

public class OncerPerUserValidator implements RuleValidator {
    @Override
    public RuleType getRuleType() {
        return RuleType.ONCE_PER_USER;
    }

    @Override
    public void validate(ApplyCouponRequest applyCouponRequest, String ruleValue) {
        if (!applyCouponRequest.usageHistory().isEmpty()) {
            throw new BusinessException("Coupon already used");
        }
    }
}
