package io.github.rasut2079.balance.idempotency;

import io.github.rasut2079.balance.domain.TransactionRequest;
import io.github.rasut2079.balance.exception.IdempotencyConflictException;

import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class IdempotencyManager {

    private final ConcurrentMap<String, TransactionEntry> transactions =
            new ConcurrentHashMap<>();

    public void execute(
            String transactionId,
            TransactionRequest request,
            Runnable operation) {

        TransactionEntry candidate = new TransactionEntry(request);

        TransactionEntry existing = transactions.putIfAbsent(
                transactionId,
                candidate
        );

        if (existing != null) {

            if (!existing.request().equals(request)) {
                throw new IdempotencyConflictException(transactionId);
            }

            awaitResult(existing);

            return;
        }

        try {

            operation.run();

            candidate.result().complete(null);

        } catch (RuntimeException | Error exception) {

            candidate.result().completeExceptionally(exception);

            throw exception;
        }
    }

    private void awaitResult(TransactionEntry entry) {

        try {

            entry.result().join();

        } catch (CompletionException exception) {

            Throwable cause = exception.getCause();

            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw exception;
        }
    }
}