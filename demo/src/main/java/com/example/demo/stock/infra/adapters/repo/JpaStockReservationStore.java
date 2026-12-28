package com.example.demo.stock.infra.adapters.repo;

import com.example.demo.stock.domain.ReservationClaim;
import com.example.demo.stock.domain.exeptions.ReservationInProgressException;
import com.example.demo.stock.infra.entities.StockReservationStatus;
import com.example.demo.stock.infra.entities.StockReservationEntity;
import com.example.demo.stock.ports.out.StockReservationPort;
import com.example.demo.stock.ports.out.StockReservationStorePort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;


@Repository
public class JpaStockReservationStore implements StockReservationStorePort, StockReservationPort {

    private final StockReservationSpringRepo reservationRepository;

    public JpaStockReservationStore(StockReservationSpringRepo reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    @Override
    @Transactional
    public ReservationClaim claimForReservation(Integer orderId, Map<Integer, Integer> requestedQuantities) {
        var stockReservation = reservationRepository.findByIdAndLock(orderId);
        if (stockReservation.isPresent()) {
            return mapStatuesToClaim(stockReservation.get().getStatus());
        }
        try {
            reservationRepository.saveAndFlush(new StockReservationEntity(
                    orderId,
                    Map.copyOf(requestedQuantities),
                    StockReservationStatus.PENDING
            ));
            return ReservationClaim.CLAIMED;

        } catch (DataIntegrityViolationException ex) {
            throw new ReservationInProgressException(
                    "Stock reservation is already being claimed for order " + orderId,
                    ex
            );
        }
    }
    @Override
    @Transactional
    public void recordReservation(Integer orderId) {
        reservationRepository.saveAndFlush(new StockReservationEntity(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean reservationExists(Integer orderId) {
        return reservationRepository.existsById(orderId);
    }
    @Override
    @Transactional
    public void markReserved(Integer orderId) {
        StockReservationEntity reservation = reservationRepository.findByIdAndLock(orderId)
                .orElseThrow(() -> new IllegalStateException("Stock reservation not found for order " + orderId));
        if (reservation.getStatus() == StockReservationStatus.RESERVED) {
            return;
        }
        if (reservation.getStatus() != StockReservationStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot mark reservation RESERVED for order " + orderId + " from status " + reservation.getStatus()
            );
        }
        saveReservationStatusAndFlush(reservation,StockReservationStatus.RESERVED);
    }

    @Override
    @Transactional
    public void markConsumed(Integer orderId) {
        reservationRepository.findByIdAndLock(orderId)
                .filter(reservation -> reservation.getStatus() == StockReservationStatus.RESERVED)
                .ifPresent(reservation -> saveReservationStatusAndFlush(reservation, StockReservationStatus.CONSUMED));
    }

    @Override
    @Transactional
    public Optional<Map<Integer,Integer>>  getReservedQuantitiesAndMarkRolledBack(Integer orderId) {

        var reservationEntity = reservationRepository.findByIdAndLock(orderId);

        if (reservationEntity.isEmpty()) {
            try {
                reservationRepository.saveAndFlush(new StockReservationEntity(
                        orderId, Map.of(), StockReservationStatus.ROLLED_BACK));
            } catch (DataIntegrityViolationException ex) {
                throw new ReservationInProgressException(
                        "Reservation is being handled for order " + orderId, ex);
            }
            return Optional.empty();
        }

        return reservationEntity
                .filter(r -> r.getStatus() == StockReservationStatus.RESERVED)
                .map(r -> {
                    saveReservationStatusAndFlush(r, StockReservationStatus.ROLLED_BACK);
                    return Map.copyOf(r.getQuantities());
                });
    }

    @Override
    @Transactional
    public boolean markRejected(Integer orderId) {
        var existing = reservationRepository.findByIdAndLock(orderId);
        if (existing.isPresent()) {
            StockReservationEntity reservation = existing.get();
            return rejectIfPending(reservation);
        }
        try {
            reservationRepository.saveAndFlush(
                    new StockReservationEntity(orderId, Map.of(), StockReservationStatus.REJECTED)
            );
            return true;

        } catch (DataIntegrityViolationException ex) {
            throw new ReservationInProgressException(
                    "Stock reservation is already being handled for order " + orderId,
                    ex
            );
        }
    }

    private ReservationClaim mapStatuesToClaim(StockReservationStatus status) {
        return switch (status) {
            case RESERVED -> ReservationClaim.ALREADY_RESERVED;
            case CONSUMED, ROLLED_BACK, REJECTED -> ReservationClaim.ALREADY_HANDLED;
            case PENDING -> ReservationClaim.PENDING;
        };
    }
    private boolean rejectIfPending(StockReservationEntity reservation) {
        if (reservation.getStatus() == StockReservationStatus.PENDING) {
            saveReservationStatusAndFlush(reservation,StockReservationStatus.REJECTED);
            return true;
        }
        return false;
    }
    private void saveReservationStatusAndFlush(StockReservationEntity reservation, StockReservationStatus status) {
        reservation.setStatus(status);
        reservationRepository.saveAndFlush(reservation);
    }
}
