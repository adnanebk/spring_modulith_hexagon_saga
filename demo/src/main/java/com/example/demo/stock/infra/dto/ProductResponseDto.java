package com.example.demo.stock.infra.dto;

import java.math.BigDecimal;

public record ProductResponseDto(
        Integer id,
        String name,
        String category,
        String description,
        BigDecimal price,
        int amountInStock
) {
}
