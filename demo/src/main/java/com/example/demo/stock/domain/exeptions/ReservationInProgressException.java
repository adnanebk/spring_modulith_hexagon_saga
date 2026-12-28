package com.example.demo.stock.domain.exeptions;

public class ReservationInProgressException extends RuntimeException {
    public ReservationInProgressException(String message) {
        super(message);
    }

    public ReservationInProgressException(String message, Throwable cause) {
        super(message, cause);
    }
}
