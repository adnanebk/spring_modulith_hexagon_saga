package com.example.demo.coupon.domain.validators;

import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.coupon.domain.ApplyCouponRequest;
import com.example.demo.coupon.domain.RuleType;

import java.math.BigDecimal;

public class MinAmountValidator implements RuleValidator {
    @Override
    public RuleType getRuleType() {
        return RuleType.MINIMUM_AMOUNT;
    }

    @Override
    public void validate(ApplyCouponRequest applyCouponRequest, String ruleValue) {
        if (applyCouponRequest.totalAmount().compareTo(new BigDecimal(ruleValue)) < 0) {
            throw new BusinessException("Minimum amount not met");
        }
    }
}
