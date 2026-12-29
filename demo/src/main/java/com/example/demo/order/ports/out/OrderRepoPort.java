package com.example.demo.order.ports.out;

import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderStatus;

import java.util.List;
import java.util.Optional;

public interface OrderRepoPort {
    Integer create(Order order);
    boolean updateStatusIfPending(Integer id, OrderStatus status);
    Optional<String> findCouponCodeById(Integer orderId);
    void clearCache(Integer userId);

    List<Order> findByUserId(Integer userId);
}
