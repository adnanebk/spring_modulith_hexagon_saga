package com.example.demo.order.infra.Idempotency;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

import java.time.Instant;

@Entity
public class IdempotencyEntity implements Persistable<String> {

    public enum Status {
        IN_PROGRESS,
        COMPLETED
    }
    @Id
    private String id;
    private String requestHash;
    private Instant createdAt;
    @Column( columnDefinition = "TEXT")
    private String response;

    @Transient
    private boolean isNew = true;

    @Enumerated(EnumType.STRING)
    private Status status;

    public static IdempotencyEntity inProgress(String id, String hash) {
        return new IdempotencyEntity(id, hash,Status.IN_PROGRESS);
    }

    public IdempotencyEntity() {
    }

    private IdempotencyEntity(String id, String requestHash,Status status) {
        this.id = id;
        this.requestHash = requestHash;
        this.createdAt = Instant.now();
        this.status = status;
    }

    public void complete(String response) {
        this.response = response;
        this.status = Status.COMPLETED;
    }

    public String getRequestHash() {
        return requestHash;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }

    public String getResponse() {
        return response;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isCompleted() {
        return status == Status.COMPLETED;
    }
}