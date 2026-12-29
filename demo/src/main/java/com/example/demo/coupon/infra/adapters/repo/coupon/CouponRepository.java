package com.example.demo.coupon.infra.adapters.repo.coupon;

import com.example.demo.coupon.domain.Coupon;
import com.example.demo.coupon.infra.adapters.mappers.CouponMapper;
import com.example.demo.coupon.ports.out.CouponRepositoryPort;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class CouponRepository implements CouponRepositoryPort {

    private final CouponSpringRepo couponSpringRepo;
    private final CouponMapper couponMapper;

    public CouponRepository(CouponSpringRepo couponSpringRepo, CouponMapper couponMapper) {
        this.couponSpringRepo = couponSpringRepo;
        this.couponMapper = couponMapper;
    }

    @Override
    @Cacheable(value = "coupon", key = "#couponCode")
    public Optional<Coupon> findByCode(String couponCode) {
        return couponSpringRepo.findByCode(couponCode).map(couponMapper::toDomain);
    }
}
