package com.example.demo.order.infra.adapters.repo;

import com.example.demo.order.infra.Idempotency.IdempotencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

public interface IdempotencyRepository extends JpaRepository<IdempotencyEntity,String> {
    @Transactional
    void deleteByCreatedAtBefore(Instant limit);
}
