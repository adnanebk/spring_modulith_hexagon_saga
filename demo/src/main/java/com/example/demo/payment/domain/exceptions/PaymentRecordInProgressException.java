package com.example.demo.payment.domain.exceptions;

public class PaymentRecordInProgressException extends RuntimeException {

    public PaymentRecordInProgressException(Integer orderId, Throwable cause) {
        super("Payment record is being created for order " + orderId, cause);
    }
}
