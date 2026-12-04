package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.exception.InsufficientBalanceException;
import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import io.github.rasut2079.balance.repository.AccountRepository;
import io.github.rasut2079.balance.repository.impl.InMemoryAccountRepository;
import io.github.rasut2079.balance.service.impl.DefaultBalanceService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class IdempotencyConcurrencyTest {

    private BalanceService balanceService;

    @BeforeEach
    void setUp() {

        AccountRepository repository =
                new InMemoryAccountRepository();

        repository.create(new Account("A", 1000));
        repository.create(new Account("B", 500));

        balanceService = new DefaultBalanceService(
                repository,
                new IdempotencyManager()
        );
    }

    @Test
    void shouldApplyConcurrentDuplicateCreditsOnlyOnce()
            throws Exception {

        executeConcurrently(1000, () ->
                balanceService.credit("A", 500, "TX-1")
        );

        assertEquals(1500L, balanceService.getBalance("A"));
    }

    @Test
    void shouldApplyConcurrentDuplicateDebitsOnlyOnce()
            throws Exception {

        executeConcurrently(1000, () ->
                balanceService.debit("A", 700, "TX-1")
        );

        assertEquals(300L, balanceService.getBalance("A"));
    }

    @Test
    void shouldApplyConcurrentDuplicateTransfersOnlyOnce()
            throws Exception {

        executeConcurrently(1000, () ->
                balanceService.transfer("A", "B", 300, "TX-1")
        );

        assertEquals(700L, balanceService.getBalance("A"));
        assertEquals(800L, balanceService.getBalance("B"));
    }

    @Test
    void shouldReplayConcurrentFailedTransactions()
            throws Exception {

        executeConcurrently(1000, () ->
                assertThrows(
                        InsufficientBalanceException.class,
                        () -> balanceService.debit("A", 2000, "TX-1")
                )
        );

        assertEquals(1000L, balanceService.getBalance("A"));
    }

    private void executeConcurrently(
            int operations,
            Runnable operation) throws Exception {

        int workers = 16;

        ExecutorService executor =
                Executors.newFixedThreadPool(
                        workers,
                        Thread.ofPlatform().daemon().factory()
                );

        // Wait for every worker thread, not every task, before releasing the duplicate burst.
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < operations; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    start.await();

                    operation.run();

                    return null;
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));

            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

        } finally {

            start.countDown();

            executor.shutdownNow();
        }
    }
}
