package com.example.demo.payment.ports.out;

import com.example.demo.payment.domain.PaymentStatus;

public interface PaymentRecordPort {
    boolean recordIfAbsent(Integer orderId, PaymentStatus status);
}
