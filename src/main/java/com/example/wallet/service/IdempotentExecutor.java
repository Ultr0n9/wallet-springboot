package com.example.wallet.service;

import com.example.wallet.entity.IdempotencyRecord;
import com.example.wallet.exception.IdempotencyConflictException;
import com.example.wallet.repository.IdempotencyRecordRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;


@Component
public class IdempotentExecutor {

    private final TransactionTemplate tx;
    private final IdempotencyRecordRepository records;
    private final ObjectMapper json;

    public IdempotentExecutor(PlatformTransactionManager txManager,
                              IdempotencyRecordRepository records,
                              ObjectMapper json) {
        this.tx = new TransactionTemplate(txManager);
        this.records = records;
        this.json = json;
    }

    public <T> T execute(String key, String fingerprint, Class<T> type, Supplier<T> operation) {
        if (key == null || key.isBlank()) {
            return tx.execute(status -> operation.get());
        }
        try {
            return tx.execute(status -> runOnce(key, fingerprint, type, operation));
        } catch (DataIntegrityViolationException raced) {
            return tx.execute(status -> runOnce(key, fingerprint, type, operation));
        }
    }

    private <T> T runOnce(String key, String fingerprint, Class<T> type, Supplier<T> operation) {
        String hash = sha256(fingerprint);
        Optional<IdempotencyRecord> existing = records.findById(key);
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(hash)) {
                throw new IdempotencyConflictException(key);
            }
            return read(existing.get().getResponseJson(), type);
        }
        T result = operation.get();
        records.saveAndFlush(new IdempotencyRecord(key, hash, write(result)));
        return result;
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> T read(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
