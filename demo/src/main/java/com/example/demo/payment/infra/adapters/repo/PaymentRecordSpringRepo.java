package com.example.demo.payment.infra.adapters.repo;

import com.example.demo.payment.infra.entities.PaymentRecordEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRecordSpringRepo extends JpaRepository<PaymentRecordEntity, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from PaymentRecordEntity payment where payment.orderId = :orderId")
    Optional<PaymentRecordEntity> findByIdAndLock(@Param("orderId") Integer orderId);
}
