package com.example.demo.stock.ports.out;

public interface StockReservationStorePort {
    void recordReservation(Integer orderId);

    boolean reservationExists(Integer orderId);
}
