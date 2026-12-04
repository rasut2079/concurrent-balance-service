package io.github.rasut2079.balance.idempotency;

import io.github.rasut2079.balance.domain.TransactionRequest;
import io.github.rasut2079.balance.exception.IdempotencyConflictException;

import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Coordinates idempotent execution within one JVM.
 *
 * <p>Each transaction ID is associated with its original request and a shared completion. The
 * entry is retained after either success or failure so later duplicates observe the same outcome.</p>
 */
@Component
public class IdempotencyManager {

    private final ConcurrentMap<String, TransactionEntry> transactions =
            new ConcurrentHashMap<>();

    /**
     * Executes the operation only for the thread that registers the transaction first.
     * Identical concurrent duplicates wait for that execution; conflicting requests fail fast.
     *
     * @param transactionId idempotency key already validated by the service
     * @param request immutable request identity used to detect conflicts
     * @param operation operation owned by the first registering thread
     * @throws IdempotencyConflictException if the transaction ID was used for another request
     */
    public void execute(
            String transactionId,
            TransactionRequest request,
            Runnable operation) {

        TransactionEntry candidate = new TransactionEntry(request);

        // The atomic insertion elects one executor without a check-then-put race.
        TransactionEntry existing = transactions.putIfAbsent(
                transactionId,
                candidate
        );

        if (existing != null) {

            if (!existing.request().equals(request)) {
                throw new IdempotencyConflictException(transactionId);
            }

            // A duplicate must not return before the original outcome is known.
            awaitResult(existing);

            return;
        }

        try {

            operation.run();

            candidate.result().complete(null);

        } catch (RuntimeException | Error exception) {

            // Failed outcomes are published as well, preserving deterministic retry behavior.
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
