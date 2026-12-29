package com.example.demo.order.infra.adapters.repo.order;

import com.example.demo.order.domain.OrderStatus;
import com.example.demo.order.infra.adapters.mappers.OrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderRepoTest {

    private OrderSpringRepo orderSpringRepo;
    private Cache ordersCache;
    private OrderRepo orderRepo;

    @BeforeEach
    void setUp() {
        orderSpringRepo = mock(OrderSpringRepo.class);
        ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager("orders");
        ordersCache = cacheManager.getCache("orders");
        orderRepo = new OrderRepo(orderSpringRepo, mock(OrderMapper.class), cacheManager);
    }

    @Test
    void updateStatusEvictsOnlyTheUpdatedUsersOrders() {
        ordersCache.put(7, "user seven orders");
        ordersCache.put(8, "user eight orders");
        when(orderSpringRepo.findUserIdById(42)).thenReturn(Optional.of(7));
        when(orderSpringRepo.updateStatusIfPending(42, OrderStatus.CANCELLED)).thenReturn(1);

        boolean updated = orderRepo.updateStatusIfPending(42, OrderStatus.CANCELLED);

        assertTrue(updated);
        assertNull(ordersCache.get(7));
        assertEquals("user eight orders", ordersCache.get(8).get());
    }

    @Test
    void updateStatusDoesNotEvictWhenOrderWasNotUpdated() {
        ordersCache.put(7, "user seven orders");
        when(orderSpringRepo.findUserIdById(42)).thenReturn(Optional.of(7));
        when(orderSpringRepo.updateStatusIfPending(42, OrderStatus.COMPLETED)).thenReturn(0);

        boolean updated = orderRepo.updateStatusIfPending(42, OrderStatus.COMPLETED);

        assertFalse(updated);
        assertEquals("user seven orders", ordersCache.get(7).get());
    }
}
