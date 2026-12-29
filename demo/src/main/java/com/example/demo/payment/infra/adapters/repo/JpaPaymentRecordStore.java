package com.example.demo.payment.infra.adapters.repo;

import com.example.demo.payment.domain.PaymentStatus;
import com.example.demo.payment.domain.exceptions.PaymentRecordInProgressException;
import com.example.demo.payment.infra.entities.PaymentRecordEntity;
import com.example.demo.payment.ports.out.PaymentRecordPort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaPaymentRecordStore implements PaymentRecordPort {

    private final PaymentRecordSpringRepo paymentRepository;

    public JpaPaymentRecordStore(PaymentRecordSpringRepo paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Override
    @Transactional
    public boolean recordIfAbsent(Integer orderId, PaymentStatus status) {
        if (paymentRepository.findByIdAndLock(orderId).isPresent()) {
            return false;
        }

        try {
            paymentRepository.saveAndFlush(new PaymentRecordEntity(orderId, status));
        } catch (DataIntegrityViolationException exception) {
            throw new PaymentRecordInProgressException(orderId, exception);
        }
        return true;
    }
}
