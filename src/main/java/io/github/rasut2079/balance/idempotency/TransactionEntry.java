package io.github.rasut2079.balance.idempotency;

import io.github.rasut2079.balance.domain.TransactionRequest;

import java.util.concurrent.CompletableFuture;

/**
 * Associates the canonical request with the completion shared by its original execution and all
 * concurrent or later duplicates.
 */
record TransactionEntry(
        TransactionRequest request,
        CompletableFuture<Void> result
) {

    TransactionEntry(TransactionRequest request) {
        this(request, new CompletableFuture<>());
    }
}
