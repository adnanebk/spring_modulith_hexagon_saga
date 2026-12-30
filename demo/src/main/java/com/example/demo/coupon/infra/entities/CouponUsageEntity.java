package com.example.demo.coupon.infra.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;

@Table(
        name = "coupon_usages",
        indexes = {
                @Index(name = "idx_coupon_usages_user_coupon", columnList = "user_id, coupon_id")
        }
)
@Entity
public class CouponUsageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private CouponEntity coupon;

    @Column(name = "order_id", nullable = false, unique = true)
    private Integer orderId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(nullable = false)
    @UpdateTimestamp
    private LocalDate lastUsedAt;


    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }


    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public LocalDate getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(LocalDate lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }

    public CouponEntity getCoupon() {
        return coupon;
    }

    public void setCoupon(CouponEntity coupon) {
        this.coupon = coupon;
    }
}
