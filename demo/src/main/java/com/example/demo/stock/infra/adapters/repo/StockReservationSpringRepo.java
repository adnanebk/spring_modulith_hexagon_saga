package com.example.demo.stock.infra.adapters.repo;

import com.example.demo.stock.infra.entities.StockReservationEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockReservationSpringRepo extends JpaRepository<StockReservationEntity, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from StockReservationEntity reservation where reservation.orderId = :orderId")
    Optional<StockReservationEntity> findByIdAndLock(@Param("orderId") Integer orderId);
}
