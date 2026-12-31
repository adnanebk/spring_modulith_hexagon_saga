package com.example.demo.stock.infra.adapters.repo;

import com.example.demo.stock.infra.entities.StockReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockReservationSpringRepo extends JpaRepository<StockReservationEntity, Integer> {
}

