package com.example.demo.stock.infra.adapters;

import com.example.demo.common.events.OrderCompletedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.common.events.OrderPlacedEvent;
import com.example.demo.common.exceptions.BusinessException;
import com.example.demo.stock.ports.in.StockServicePort;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;

@Component
public class StockListener {

    private final StockServicePort stockService;

    public StockListener(StockServicePort stockService) {
        this.stockService = stockService;
    }
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    public void handle(OrderCompletedEvent event) {
        stockService.consumeProductReservation(event.orderId());
    }
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    public void handle(OrderPlacedEvent event) {
        try {
            stockService.updateProductQuantity(event.orderDetails());
        } catch (BusinessException e) {
            stockService.cancelProductReservation(e, event.orderDetails());
        }
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    public void handle(OrderPaymentFailedEvent event) {
        try {
            stockService.rollbackProductQuantity(event.orderDetails(), event.message());
        } catch (RuntimeException e) {
            stockService.recordFailedRollback(e, event.orderDetails());
            throw e;
        }
    }
}
