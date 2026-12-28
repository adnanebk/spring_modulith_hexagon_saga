package com.example.demo.order.infra.adapters.mappers;

import com.example.demo.order.domain.Order;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.order.infra.entities.ItemEntity;
import com.example.demo.order.infra.entities.OrderEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderMapperTest {

    private final OrderMapper orderMapper = new OrderMapper(new ItemMapper());

    @Test
    void persists_and_restores_original_total() {
        Order order = new Order();
        order.setItems(List.of());
        order.setTotalPrice(new BigDecimal("55.00"));
        order.setOriginalTotal(new BigDecimal("65.00"));

        OrderEntity entity = orderMapper.toEntity(order);
        Order restoredOrder = orderMapper.toModel(entity);

        assertEquals(new BigDecimal("65.00"), entity.getTotalBeforeDiscount());
        assertEquals(new BigDecimal("65.00"), restoredOrder.getOriginalTotal());
    }

    @Test
    void creates_order_with_original_total_for_uncouponed_orders() {
        Order order = Order.create(1, List.of(
                new OrderedItem(7, 3).withPrice(new BigDecimal("12.50"))
        ));

        assertEquals(new BigDecimal("37.50"), order.getTotalPrice());
        assertEquals(new BigDecimal("37.50"), order.getOriginalTotal());
    }

    @Test
    void restores_item_quantity_without_confusing_it_with_product_id() {
        ItemEntity entity = new ItemEntity();
        entity.setQuantity(3);
        entity.setProductId(7);
        entity.setPrice(new BigDecimal("12.50"));

        OrderedItem restored = new ItemMapper().toOrderedItem(entity);

        assertEquals(3, restored.quantity());
        assertEquals(7, restored.productId());
        assertEquals(new BigDecimal("12.50"), restored.price());
    }
}
