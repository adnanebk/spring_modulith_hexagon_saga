package com.example.demo.coupon;

import com.example.demo.coupon.application.CouponService;
import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.domain.CouponUsage;
import com.example.demo.coupon.domain.validators.CouponRuleValidator;
import com.example.demo.coupon.domain.validators.RuleValidator;
import com.example.demo.coupon.ports.out.CouponRepositoryPort;
import com.example.demo.coupon.ports.out.CouponUsageRepositoryPort;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class CouponAcceptanceTestSupport {

    private CouponAcceptanceTestSupport() {
    }

    static CouponService couponServiceFor(Coupon coupon) {
        return new CouponService(
                new InMemoryCouponRepository(Map.of(coupon.getCode(), coupon)),
                new CouponRuleValidator(List.of()),
                new InMemoryCouponUsageRepository()
        );
    }

    static CouponService couponServiceFor(
            Coupon coupon,
            List<? extends RuleValidator> validators
    ) {
        return new CouponService(
                new InMemoryCouponRepository(Map.of(coupon.getCode(), coupon)),
                new CouponRuleValidator(validators),
                new InMemoryCouponUsageRepository()
        );
    }

    static CouponService couponServiceFor(
            Coupon coupon,
            List<? extends RuleValidator> validators,
            InMemoryCouponUsageRepository usageRepository
    ) {
        return new CouponService(
                new InMemoryCouponRepository(Map.of(coupon.getCode(), coupon)),
                new CouponRuleValidator(validators),
                usageRepository
        );
    }

    static final class InMemoryCouponRepository implements CouponRepositoryPort {
        private final Map<String, Coupon> coupons;

        InMemoryCouponRepository(Map<String, Coupon> coupons) {
            this.coupons = new HashMap<>(coupons);
        }

        @Override
        public Optional<Coupon> findByCode(String couponCode) {
            return Optional.ofNullable(coupons.get(couponCode));
        }
    }

    static final class InMemoryCouponUsageRepository implements CouponUsageRepositoryPort {
        private final Map<Integer, List<CouponUsage>> usages = new HashMap<>();

        @Override
        public List<CouponUsage> findAllByUserIdAndCouponId(
                Integer userId,
                Integer couponId
        ) {
            return List.copyOf(usages.getOrDefault(userId, List.of()))
                    .stream()
                    .filter(usage -> couponId.equals(usage.getCouponId()))
                    .toList();
        }

        @Override
        public void save(CouponUsage couponUsage) {
            usages.computeIfAbsent(
                    couponUsage.getUserId(),
                    ignored -> new java.util.ArrayList<>()
            ).add(couponUsage);
        }
    }
}
