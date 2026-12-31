package com.example.demo.common.Idempotency.exceptions;

public class IdempotencyInProgressException extends RuntimeException{
    public IdempotencyInProgressException(String message) {
        super(message);
    }
}