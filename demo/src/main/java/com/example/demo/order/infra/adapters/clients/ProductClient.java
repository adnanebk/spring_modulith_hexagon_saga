package com.example.demo.order.infra.adapters.clients;

import com.example.demo.order.domain.AvailableProduct;
import com.example.demo.order.ports.out.ProductClientPort;
import com.example.demo.stock.ports.in.StockServicePort;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductClient implements ProductClientPort {

    private final StockServicePort stockServicePort;

    public ProductClient(StockServicePort stockServicePort) {
        this.stockServicePort = stockServicePort;
    }

    @Override
    public List<AvailableProduct> getProductsByIds(List<Integer> productIds) {
        return stockServicePort.getProducts(productIds).stream()
                .map(p -> new AvailableProduct(p.productId(), p.price(), p.quantity()))
                .toList();
    }
}
