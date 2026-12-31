package com.example.demo.stock.infra.adapters.repo;

import com.example.demo.stock.domain.exeptions.ReservationInProgressException;
import com.example.demo.stock.infra.entities.StockReservationStatus;
import com.example.demo.stock.infra.entities.StockReservationEntity;
import com.example.demo.stock.ports.out.StockReservationPort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

@Repository
public class JpaStockReservationStore implements StockReservationPort {

    private final StockReservationSpringRepo reservationRepository;

    public JpaStockReservationStore(StockReservationSpringRepo reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    @Transactional
    @Override
    public boolean reserveIfAbsent(Integer orderId, Map<Integer, Integer> quantities) {
        if (reservationRepository.existsById(orderId)) {
            return false;
        }
        insert(orderId, Map.copyOf(quantities), StockReservationStatus.RESERVED);
        return true;
    }

    @Override
    @Transactional
    public void markConsumed(Integer orderId) {
        reservationRepository.findById(orderId)
                .filter(r -> r.getStatus() == StockReservationStatus.RESERVED)
                .ifPresent(r -> r.setStatus(StockReservationStatus.CONSUMED));
    }

    @Override
    @Transactional
    public Optional<Map<Integer, Integer>> getReservedQuantitiesAndMarkRolledBack(Integer orderId) {
        var existingReservation = reservationRepository.findById(orderId);
        if (existingReservation.isEmpty()) {
            insert(orderId, Map.of(), StockReservationStatus.ROLLED_BACK);
            return Optional.of(Map.of());
        }
        return existingReservation
                .filter(r -> r.getStatus() == StockReservationStatus.RESERVED)
                .map(r -> {
                    r.setStatus(StockReservationStatus.ROLLED_BACK);
                    return Map.copyOf(r.getQuantities());
                });
    }

    @Override
    @Transactional
    public boolean markRejected(Integer orderId) {
        if (reservationRepository.existsById(orderId)) {
            return false;
        }
        insert(orderId, Map.of(), StockReservationStatus.REJECTED);
        return true;
    }

    private void insert(Integer orderId, Map<Integer, Integer> quantities, StockReservationStatus status) {
        try {
            reservationRepository.saveAndFlush(new StockReservationEntity(orderId, quantities, status));
        } catch (DataIntegrityViolationException ex) {
            throw new ReservationInProgressException(
                    "Stock reservation is already being handled for order " + orderId, ex);
        }
    }
}