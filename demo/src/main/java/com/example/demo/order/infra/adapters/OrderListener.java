package com.example.demo.order.infra.adapters;

import com.example.demo.common.events.OrderCanceledEvent;
import com.example.demo.common.events.OrderCompletedEvent;
import com.example.demo.common.events.OrderShippedEvent;
import com.example.demo.common.events.OrderStockFailedEvent;
import com.example.demo.order.ports.in.OrderServicePort;
import com.example.demo.order.ports.out.OrderRepoPort;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;


@Component
public class OrderListener {

    private final OrderServicePort orderService;

    private final OrderRepoPort orderRepoPort;

    public OrderListener(OrderServicePort orderService, OrderRepoPort orderRepoPort) {
        this.orderService = orderService;
        this.orderRepoPort = orderRepoPort;
    }


    @ApplicationModuleListener
    public void handle(OrderStockFailedEvent event){
        orderService.cancelOrder(event, event.message());
    }
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleRollback(OrderStockFailedEvent event){
        orderService.cancelOrder(event, event.message());
    }

    @ApplicationModuleListener
    public void handle(OrderShippedEvent event){
        orderService.completeOrder(event.orderDetails());
    }

    @ApplicationModuleListener
    public void handle(OrderCanceledEvent event){
        orderRepoPort.clearCache(event.userId());
    }

    @ApplicationModuleListener
    public void handle(OrderCompletedEvent event){
        orderRepoPort.clearCache(event.userId());
    }


}
