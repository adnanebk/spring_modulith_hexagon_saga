package com.example.demo.stock.ports.in;

import com.example.demo.common.data.OrderDetails;
import org.springframework.modulith.NamedInterface;

import java.util.List;

@NamedInterface("public-api")
public interface StockServicePort {
    void updateProductQuantity(OrderDetails orderDetails);

    void consumeProductReservation(Integer orderId);

    void rollbackProductQuantity(OrderDetails items, String message);

    List<ProductInStock> getProducts(List<Integer> productIds);

    void cancelProductReservation(Exception e, OrderDetails orderDetails);

    void recordFailedRollback(Exception e, OrderDetails orderDetails);
}
