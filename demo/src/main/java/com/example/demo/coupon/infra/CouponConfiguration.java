package com.example.demo.coupon.infra;


import com.example.demo.coupon.domain.validators.CouponRuleValidator;
import com.example.demo.coupon.domain.validators.MinAmountValidator;
import com.example.demo.coupon.domain.validators.OncerPerUserValidator;
import com.example.demo.coupon.domain.validators.expirationValidator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class CouponConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public CouponRuleValidator couponRuleValidator(Clock clock) {
        return new CouponRuleValidator(List.of(
                new MinAmountValidator(),
                new OncerPerUserValidator(),
                new expirationValidator(clock)
        ));
    }
}
