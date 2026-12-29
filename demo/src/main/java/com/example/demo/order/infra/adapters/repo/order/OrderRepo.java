package com.example.demo.order.infra.adapters.repo.order;

import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderStatus;
import com.example.demo.order.infra.adapters.mappers.OrderMapper;
import com.example.demo.order.infra.entities.OrderEntity;
import com.example.demo.order.ports.out.OrderRepoPort;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;


@Repository
public class OrderRepo implements OrderRepoPort {

    private OrderSpringRepo orderSpringRepo;
    private OrderMapper orderMapper;
    private CacheManager cacheManager;

    public OrderRepo(OrderSpringRepo orderSpringRepo, OrderMapper orderMapper, CacheManager cacheManager) {
        this.orderSpringRepo = orderSpringRepo;
        this.orderMapper = orderMapper;
        this.cacheManager = cacheManager;
    }


    @Override
    @CacheEvict(value = "orders", key = "#p0.userId")
    public Integer create(Order order) {
        OrderEntity entity = orderMapper.toEntity(order);
        return  orderSpringRepo.save(entity).getId();
    }

    @Override
    public boolean updateStatusIfPending(Integer id, OrderStatus status) {
        boolean updated = orderSpringRepo.updateStatusIfPending(id, status) == 1;
        if (updated) {
            Integer userId = orderSpringRepo.findUserIdById(id).orElseThrow();
            Cache cache = Objects.requireNonNull(cacheManager.getCache("orders"), "orders cache is not configured");
            cache.evict(userId);
        }
        return updated;
    }

    @Override
    public Optional<String> findCouponCodeById(Integer id) {
        return orderSpringRepo.findCouponCodeById(id);
    }

    @Override
    @Cacheable(value = "orders", key = "#userId")
    public List<Order> findByUserId(Integer userId) {
        return  orderSpringRepo.findByUserIdJoinItems(userId).stream().map(orderMapper::toModel).toList();
    }


}
