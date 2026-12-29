package com.example.demo.payment.infra.entities;

import com.example.demo.payment.domain.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

@Entity
public class PaymentRecordEntity {

    @Id
    private Integer orderId;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    protected PaymentRecordEntity() {
    }

    public PaymentRecordEntity(Integer orderId, PaymentStatus status) {
        this.orderId = orderId;
        this.status = status;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public PaymentStatus getStatus() {
        return status;
    }
}
