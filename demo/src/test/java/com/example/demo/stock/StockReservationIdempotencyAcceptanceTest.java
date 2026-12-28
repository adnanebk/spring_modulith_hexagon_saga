package com.example.demo.stock;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.stock.application.StockService;
import com.example.demo.stock.infra.adapters.repo.ProductSpringRepo;
import com.example.demo.stock.infra.adapters.repo.StockReservationSpringRepo;
import com.example.demo.stock.infra.entities.ProductEntity;
import com.example.demo.stock.infra.entities.StockReservationStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.ApplicationModuleTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
class StockReservationIdempotencyAcceptanceTest {

    @Autowired
    private StockService stockService;

    @Autowired
    private ProductSpringRepo products;

    @Autowired
    private StockReservationSpringRepo reservations;

    private Integer productId;
    private final Integer orderId = 702;

    @AfterEach
    void removeFixtures() {
        if (reservations.existsById(orderId)) {
            reservations.deleteById(orderId);
        }
        if (productId != null) {
            products.deleteById(productId);
        }
    }

    @Test
    void concurrent_duplicate_notifications_reserve_stock_only_once() throws Exception {
        ProductEntity product = products.saveAndFlush(
                new ProductEntity("Reservation Widget", new BigDecimal("15.00"), 10)
        );
        productId = product.getId();
        OrderDetails orderDetails = new OrderDetails(
                orderId,
                701,
                "attempt-702",
                List.of(new OrderedItem(2, productId, new BigDecimal("15.00"))),
                null,
                new BigDecimal("30.00")
        );
        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> calls = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                calls.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    stockService.updateProductQuantity(orderDetails);
                    return null;
                }));
            }

            ready.await();
            start.countDown();
            for (Future<?> call : calls) {
                assertDoesNotThrow(
                        () -> {
                            call.get();
                        },
                        "Concurrent duplicate notification should complete"
                );
            }
            assertEquals(8, products.findById(productId).orElseThrow().getAmountInStock());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrent_rejection_notifications_record_rejection_once() throws Exception {
        OrderDetails orderDetails = new OrderDetails(
                orderId,
                701,
                "attempt-702",
                List.of(),
                null,
                BigDecimal.ZERO
        );
        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> calls = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                calls.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    stockService.cancelProductReservation(
                            new BusinessException("Not enough stock"),
                            orderDetails
                    );
                    return null;
                }));
            }

            ready.await();
            start.countDown();
            for (Future<?> call : calls) {
                assertDoesNotThrow(
                        () -> {
                            call.get();
                        },
                        "Concurrent rejection should complete"
                );
            }
            assertEquals(
                    StockReservationStatus.REJECTED,
                    reservations.findById(orderId).orElseThrow().getStatus()
            );
        } finally {
            executor.shutdownNow();
        }
    }
}
