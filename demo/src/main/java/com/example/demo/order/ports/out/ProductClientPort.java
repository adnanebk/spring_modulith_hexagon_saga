package com.example.demo.order.ports.out;

import com.example.demo.order.domain.AvailableProduct;

import java.util.List;

public interface ProductClientPort {

    List<AvailableProduct> getProductsByIds(List<Integer> productIds);
}
