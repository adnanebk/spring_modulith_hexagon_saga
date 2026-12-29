package com.example.demo.order.application;

import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.order.domain.AvailableProduct;
import com.example.demo.stock.ports.in.ProductInStock;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderValidatorTest {

    @Test
    void rejectsZeroQuantity() {
        assertThrows(BusinessException.class, () -> validateQuantity(0));
    }

    @Test
    void rejectsNegativeQuantity() {
        assertThrows(BusinessException.class, () -> validateQuantity(-1));
    }

    private void validateQuantity(int quantity) {
        Map<Integer, AvailableProduct> products = Map.of(
                2, new AvailableProduct(2, BigDecimal.TEN, 10)
        );
        OrderValidator.validateItemsAvailability(products, List.of(new OrderedItem(2, quantity)));
    }
}
