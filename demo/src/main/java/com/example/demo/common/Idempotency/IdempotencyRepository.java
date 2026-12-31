package com.example.demo.common.Idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

public interface IdempotencyRepository extends JpaRepository<IdempotencyEntity,String> {
    @Transactional
    void deleteByCreatedAtBefore(Instant limit);
}
