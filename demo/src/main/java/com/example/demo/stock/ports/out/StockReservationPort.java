package com.example.demo.stock.ports.out;


import java.util.Map;
import java.util.Optional;

public interface StockReservationPort {

    boolean reserveIfAbsent(Integer orderId, Map<Integer, Integer> requestedProductsQuantities);

    void markConsumed(Integer orderId);

    Optional<Map<Integer, Integer>> getReservedQuantitiesAndMarkRolledBack(Integer orderId);

    boolean markRejected(Integer orderId);
}
