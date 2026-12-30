package com.example.demo.stock.application;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.events.OrderProductStockVerifiedEvent;
import com.example.demo.common.events.OrderStockFailedEvent;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.stock.domain.Product;
import com.example.demo.stock.domain.ReservationClaim;
import com.example.demo.stock.domain.exeptions.ReservationInProgressException;
import com.example.demo.common.annotations.Retry;
import com.example.demo.stock.ports.in.ProductInStock;
import com.example.demo.stock.ports.in.StockServicePort;
import com.example.demo.stock.ports.out.ProductRepoPort;
import com.example.demo.stock.ports.out.StockReservationPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;


@Service
@Transactional(readOnly = true)
public class StockService implements StockServicePort {

    private static final Logger log = LoggerFactory.getLogger(StockService.class);

    private final ProductRepoPort productRepoPort;
    private final StockReservationPort reservationPort;
    private final ApplicationEventPublisher publisher;

    public StockService(
            ProductRepoPort productRepoPort,
            StockReservationPort reservationPort,
            ApplicationEventPublisher publisher
    ) {
        this.productRepoPort = productRepoPort;
        this.reservationPort = reservationPort;
        this.publisher = publisher;
    }

    @Override
    @Retry(
            forErrors = {
                    ReservationInProgressException.class,
                    PessimisticLockingFailureException.class,
                    ObjectOptimisticLockingFailureException.class
            }
    )
    @Transactional
    public void updateProductQuantity(OrderDetails orderDetails) {
        Integer orderId = orderDetails.orderId();
        Map<Integer, Integer> requestedByProduct = mergeQuantities(orderDetails.items());
        if (claimReservation(orderId, requestedByProduct))
            return;
        List<Product> products = productRepoPort.getAllByIds(new ArrayList<>(requestedByProduct.keySet()));
        if (products.size() != requestedByProduct.size()) {
            throw new BusinessException("One or more products not found for order " + orderId);
        }
        Map<Integer, Integer> updatedQuantities = calculateUpdatedQuantities(products, product -> {
            int requested = requestedByProduct.get(product.getId());
            validateQuantity(requested, product);
            return product.getAmountInStock() - requested;
        });
        productRepoPort.updateQuantities(updatedQuantities);
        reservationPort.markReserved(orderId);
        publisher.publishEvent(new OrderProductStockVerifiedEvent(orderDetails));
    }

    @Override
    @Retry(
            forErrors = {
                    PessimisticLockingFailureException.class,
                    ObjectOptimisticLockingFailureException.class
            }
    )
    @Transactional
    public void consumeProductReservation(Integer orderId) {
        reservationPort.markConsumed(orderId);
    }

    @Override
    @Retry(
            forErrors = {
                    ReservationInProgressException.class,
                    PessimisticLockingFailureException.class,
                    ObjectOptimisticLockingFailureException.class
            }
    )
    @Transactional
    public void rollbackProductQuantity(OrderDetails orderDetails, String message) {
        Integer orderId = orderDetails.orderId();
        Integer userId = orderDetails.userId();

        reservationPort.getReservedQuantitiesAndMarkRolledBack(orderId)
                .ifPresent(reservedQuantities -> {
                    if (!reservedQuantities.isEmpty()) {
                        List<Product> products = productRepoPort.getAllByIds(
                                new ArrayList<>(reservedQuantities.keySet())
                        );
                        Map<Integer, Integer> restoredQuantities = calculateUpdatedQuantities(
                                products,
                                product -> product.getAmountInStock() + reservedQuantities.get(product.getId())
                        );
                        productRepoPort.updateQuantities(restoredQuantities);
                    }
                    publisher.publishEvent(new OrderStockFailedEvent(orderId,userId, message));
                });
    }

    @Override
    public List<ProductInStock> getProducts(List<Integer> productIds) {
        return productRepoPort.getAllByIds(productIds).stream()
                .map(p -> new ProductInStock(p.getId(), p.getPrice(), p.getAmountInStock()))
                .toList();
    }

    @Override
    @Retry(
            forErrors = {
                    ReservationInProgressException.class,
                    PessimisticLockingFailureException.class,
                    ObjectOptimisticLockingFailureException.class
            }
    )
    @Transactional
    public void cancelProductReservation(Exception e, OrderDetails orderDetails) {
        Integer orderId = orderDetails.orderId();
        if (reservationPort.markRejected(orderId)) {
            publisher.publishEvent(new OrderStockFailedEvent(orderId, orderDetails.userId(), e.getMessage()));
        }
    }

    @Override
    public void recordFailedRollback(Exception e, OrderDetails orderDetails) {
        log.error("Stock rollback failed for order {}", orderDetails.orderId(), e);
    }

    private Map<Integer, Integer> mergeQuantities(List<OrderedItem> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException("Order must contain at least one item");
        }
        if (items.stream().anyMatch(item -> item.quantity() <= 0)) {
            throw new BusinessException("Quantities must be positive");
        }
        return items.stream()
                .collect(Collectors.toMap(
                        OrderedItem::productId,
                        OrderedItem::quantity,
                        Integer::sum
                ));
    }

    private Map<Integer, Integer> calculateUpdatedQuantities(
            List<Product> products,
            Function<Product, Integer> quantityCalculation
    ) {
        return products.stream()
                .collect(Collectors.toMap(Product::getId, quantityCalculation));
    }

    private void validateQuantity(int requested, Product product) {
        if (product.getAmountInStock() < requested) {
            throw new BusinessException("Not enough stock for product " + product.getId());
        }
    }

    private boolean claimReservation(Integer orderId, Map<Integer, Integer> requestedByProduct) {
        ReservationClaim claim = reservationPort.claimForReservation(orderId, requestedByProduct);
        if (claim == ReservationClaim.PENDING) {
            throw new ReservationInProgressException(
                    "Stock reservation is already PENDING for order " + orderId
            );
        }
        return claim != ReservationClaim.CLAIMED;
    }
}