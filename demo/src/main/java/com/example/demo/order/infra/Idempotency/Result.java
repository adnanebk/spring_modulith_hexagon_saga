package com.example.demo.order.infra.Idempotency;

public record Result<T>(T body, boolean replayed) {}
