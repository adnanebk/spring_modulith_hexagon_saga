package com.example.demo.order.domain;

import java.math.BigDecimal;

public record AvailableProduct(Integer productId, BigDecimal price, Integer quantity) {
}
