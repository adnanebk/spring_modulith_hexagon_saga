package com.example.demo.order.ports.in;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.events.OrderStockFailedEvent;
import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderRequest;

import java.util.List;

public interface OrderServicePort {


    Order placeOrder(OrderRequest orderRequest);

    void cancelOrder(OrderStockFailedEvent event, String message);

    void completeOrder(OrderDetails orderDetails);

    List<Order> getOrderByUserId(Integer userId);
}
