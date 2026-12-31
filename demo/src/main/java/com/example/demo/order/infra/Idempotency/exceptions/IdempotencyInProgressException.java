package com.example.demo.order.infra.Idempotency.exceptions;

public class IdempotencyInProgressException extends RuntimeException{
    public IdempotencyInProgressException(String message) {
        super(message);
    }
}