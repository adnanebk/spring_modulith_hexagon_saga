package com.example.demo.common.events;

public record OrderCanceledEvent(Integer orderId, Integer userId, String errorMessage) {
}
