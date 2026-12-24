package com.example.demo.stock.ports.out;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.stock.domain.ProductInStock;
import org.springframework.modulith.NamedInterface;

import java.util.List;

@NamedInterface("public-api")
public interface StockServicePort {
    void updateProductQuantity(OrderDetails orderDetails);

    void rollbackProductQuantity(OrderDetails items, String message);

    List<ProductInStock> getProducts(List<Integer> productIds);

    void cancelProductReservation(Exception e, OrderDetails orderDetails);
}
