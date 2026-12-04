package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.TransactionRequest;
import io.github.rasut2079.balance.exception.IdempotencyConflictException;

import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class IdempotencyManagerTest {

    private final IdempotencyManager manager =
            new IdempotencyManager();

    @Test
    void shouldExecuteOperationOnlyOnceWhileTransactionIsInProgress()
            throws Exception {

        AtomicInteger executionCount = new AtomicInteger();

        // Hold the elected operation open so the duplicate is observed while it is in progress.
        CountDownLatch operationStarted = new CountDownLatch(1);
        CountDownLatch duplicateStarted = new CountDownLatch(1);
        CountDownLatch allowCompletion = new CountDownLatch(1);

        TransactionRequest request =
                TransactionRequest.credit("A", 500);

        ExecutorService executor =
                Executors.newFixedThreadPool(
                        2,
                        Thread.ofPlatform().daemon().factory()
                );

        try {

            Future<?> original = executor.submit(() ->
                    manager.execute("TX-1", request, () -> {

                        executionCount.incrementAndGet();
                        operationStarted.countDown();

                        await(allowCompletion);
                    })
            );

            assertTrue(operationStarted.await(
                    3, TimeUnit.SECONDS
            ));

            Future<?> duplicate = executor.submit(() -> {

                duplicateStarted.countDown();

                manager.execute(
                        "TX-1",
                        request,
                        executionCount::incrementAndGet
                );
            });

            assertTrue(duplicateStarted.await(
                    3, TimeUnit.SECONDS
            ));

            // Timing out here proves the duplicate waits for the shared completion.
            assertThrows(
                    TimeoutException.class,
                    () -> duplicate.get(
                            200, TimeUnit.MILLISECONDS
                    )
            );

            allowCompletion.countDown();

            original.get(3, TimeUnit.SECONDS);
            duplicate.get(3, TimeUnit.SECONDS);

            assertEquals(1, executionCount.get());

        } finally {

            allowCompletion.countDown();
            executor.shutdownNow();
        }
    }

    private void await(CountDownLatch latch) {

        try {

            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Latch timeout");
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(exception);
        }
    }

    @Test
    void shouldRejectConflictingRequestWhileOriginalIsInProgress()
            throws Exception {

        // Keep the original request in progress while a conflicting payload reuses its ID.
        CountDownLatch operationStarted = new CountDownLatch(1);
        CountDownLatch allowCompletion = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newSingleThreadExecutor(
                        Thread.ofPlatform().daemon().factory()
                );

        try {

            Future<?> original = executor.submit(() ->
                    manager.execute(
                            "TX-1",
                            TransactionRequest.credit("A", 100),
                            () -> {

                                operationStarted.countDown();
                                await(allowCompletion);
                            }
                    )
            );

            assertTrue(operationStarted.await(
                    3, TimeUnit.SECONDS
            ));

            assertThrows(
                    IdempotencyConflictException.class,
                    () -> manager.execute(
                            "TX-1",
                            TransactionRequest.credit("A", 200),
                            () -> fail("Conflicting request executed")
                    )
            );

            allowCompletion.countDown();

            original.get(3, TimeUnit.SECONDS);

        } finally {

            allowCompletion.countDown();
            executor.shutdownNow();
        }
    }
}
