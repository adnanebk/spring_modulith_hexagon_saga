package com.example.demo.order.infra.Idempotency;

import com.example.demo.order.infra.Idempotency.exceptions.IdempotencyConflictException;
import com.example.demo.order.infra.Idempotency.exceptions.IdempotencyInProgressException;
import com.example.demo.order.infra.adapters.repo.IdempotencyRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.function.Supplier;

@Service
public class IdempotencyService {
    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    public static final String ALGORITHM = "SHA-256";
    private final IdempotencyRepository repository;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;

    IdempotencyService(IdempotencyRepository repository,
                       PlatformTransactionManager txManager,
                       ObjectMapper mapper) {
        this.repository = repository;
        this.tx = new TransactionTemplate(txManager);
        this.mapper = mapper;
    }

    public <T> Result<T> execute(String userId, String key, Object request,
                                 Class<T> type, Supplier<T> action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("execute must be called outside a transaction");
        }
        String id = sha256(userId + ":" + key);
        String hash = sha256(writeJson(request));

        try {
            tx.executeWithoutResult(status ->
                    repository.saveAndFlush(IdempotencyEntity.inProgress(id, hash)));
        } catch (DataIntegrityViolationException e) {
            return getPreviousResponse(type, e, id, hash);
        }
        ActionResponse<T> response = runAction(action, id);
        markAsComplete(id, response.json());
        return new Result<>(response.body(), false);
    }

    private <T> Result<T> getPreviousResponse(Class<T> type,
                                              DataIntegrityViolationException e,
                                              String id,
                                              String hash) {
        IdempotencyEntity existing = repository.findById(id).orElseThrow(() -> e);
        if (!existing.getRequestHash().equals(hash)) {
            throw new IdempotencyConflictException("Idempotency key was already used with a different request");
        }
        if (!existing.isCompleted()) {
            throw new IdempotencyInProgressException("Request is already in progress");
        }
        return new Result<>(readJson(existing.getResponse(), type), true);
    }

    private <T> ActionResponse<T> runAction(Supplier<T> action, String id) {
        try {
            T body = action.get();
            return new ActionResponse<>(body, writeJson(body));
        } catch (RuntimeException e) {
            tx.executeWithoutResult(status -> repository.deleteById(id));
            throw e;
        }
    }

    private void markAsComplete(String id, String json) {
        try {
            tx.executeWithoutResult(status -> {
                IdempotencyEntity record = repository.findById(id)
                        .orElseThrow(() -> new IllegalStateException("Idempotency record expired: " + id));
                record.complete(json);
                repository.save(record);
            });
        } catch (RuntimeException e) {
            log.error("Failed to mark idempotency key {} as complete", id, e);
        }

    }

    @Scheduled(fixedDelayString = "${idempotency.cleanup-delay:PT1H}")
    public void deleteExpired() {
        repository.deleteByCreatedAtBefore(Instant.now().minus(Duration.ofHours(24)));
    }

    private <T> T readJson(String json, Class<T> type) {
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance(ALGORITHM)
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record ActionResponse<T>(T body, String json) {
    }

    public record Result<T>(T body, boolean replayed) {
    }
}