package com.example.demo.order.infra.Idempotency.exceptions;

public class IdempotencyConflictException extends RuntimeException{
    public IdempotencyConflictException(String message) {
        super(message);
    }
}
