package com.example.demo.stock.infra.entities;

import jakarta.persistence.*;

import java.util.HashMap;
import java.util.Map;

@Entity
public class StockReservationEntity {

    @Id
    private Integer orderId;

    @Enumerated(EnumType.STRING)
    private StockReservationStatus status;

    @ElementCollection
    @CollectionTable(name = "stock_reservation_item", joinColumns = @JoinColumn(name = "order_id"))
    @MapKeyColumn(name = "product_id")
    @Column(name = "quantity")
    private Map<Integer, Integer> quantities = new HashMap<>();

    protected StockReservationEntity() {
    }

    @Version
    private Long version;
    public StockReservationEntity(Integer orderId) {
        this(orderId, Map.of(), StockReservationStatus.RESERVED);
    }

    public StockReservationEntity(
            Integer orderId,
            Map<Integer, Integer> quantities,
            StockReservationStatus status
    ) {
        this.orderId = orderId;
        this.quantities = new HashMap<>(quantities);
        this.status = status;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public StockReservationStatus getStatus() {
        return status;
    }

    public void setStatus(StockReservationStatus status) {
        this.status = status;
    }

    public Map<Integer, Integer> getQuantities() {
        return quantities;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
