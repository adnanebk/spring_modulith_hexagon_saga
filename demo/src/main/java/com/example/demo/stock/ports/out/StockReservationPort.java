package com.example.demo.stock.ports.out;

import com.example.demo.stock.domain.ReservationClaim;

import java.util.Map;
import java.util.Optional;

public interface StockReservationPort {
    ReservationClaim claimForReservation(Integer orderId, Map<Integer, Integer> requestedQuantities);

    void markReserved(Integer orderId);

    void markConsumed(Integer orderId);

    Optional<Map<Integer, Integer>> getReservedQuantitiesAndMarkRolledBack(Integer orderId);

    boolean markRejected(Integer orderId);
}
