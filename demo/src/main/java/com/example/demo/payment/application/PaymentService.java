package com.example.demo.payment.application;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.events.OrderPayedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.payment.domain.PaymentStatus;
import com.example.demo.payment.domain.exceptions.PaymentRecordInProgressException;
import com.example.demo.payment.ports.in.PaymentServicePort;
import com.example.demo.payment.ports.out.PaymentRecordPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService implements PaymentServicePort {

    private final ApplicationEventPublisher publisher;
    private final PaymentRecordPort paymentRecordPort;

    public PaymentService(ApplicationEventPublisher publisher, PaymentRecordPort paymentRecordPort) {
        this.publisher = publisher;
        this.paymentRecordPort = paymentRecordPort;
    }

    @Override
    @Retryable(
            retryFor = {PaymentRecordInProgressException.class, PessimisticLockingFailureException.class},
            maxAttempts = 4,
            backoff = @Backoff(delay = 100, multiplier = 2.0, random = true)
    )
    @Transactional
    public void confirmPayment(OrderDetails orderDetails) {
        PaymentStatus status = orderDetails.paymentToken().isEmpty()
                ? PaymentStatus.FAILED
                : PaymentStatus.PAID;
        if (!paymentRecordPort.recordIfAbsent(orderDetails.orderId(), status)) {
            return;
        }

        if (status == PaymentStatus.FAILED) {
            publisher.publishEvent(new OrderPaymentFailedEvent(orderDetails, "Payment token is empty"));
            return;
        }
        // handle payment
        publisher.publishEvent(new OrderPayedEvent(orderDetails));
    }


}
