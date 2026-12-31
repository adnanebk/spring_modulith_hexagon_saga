package com.example.demo.common.Idempotency;

public record Result<T>(T body, boolean replayed) {}
