package com.example.demo.stock.infra.dto;

import java.util.List;

public record ProductSearchResponseDto(
        List<ProductResponseDto> data,
        int page,
        int size,
        int totalElements
) {
}
