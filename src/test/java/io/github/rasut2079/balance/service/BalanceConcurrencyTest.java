package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.exception.InsufficientBalanceException;
import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import io.github.rasut2079.balance.repository.impl.InMemoryAccountRepository;
import io.github.rasut2079.balance.service.impl.DefaultBalanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class BalanceConcurrencyTest {

    private BalanceService service;
    private InMemoryAccountRepository repository;

    @BeforeEach
    void setUp() {

        repository = new InMemoryAccountRepository();

        repository.create(new Account("A", 1000));

        service = new DefaultBalanceService(
                repository,
                new IdempotencyManager()
        );
    }

    @Test
    @Timeout(10)
    void shouldPreventLostUpdates()
            throws Exception {

        int operations = 1000;
        long amount = 100;

        // Release queued operations together to increase overlap around the account critical section.
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService executor =
                     Executors.newFixedThreadPool(16)) {

            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < operations; i++) {

                String transactionId = "TX-" + i;

                futures.add(executor.submit(() -> {

                    startLatch.await();

                    service.credit(
                            "A", amount, transactionId);

                    return null;
                }));
            }

            startLatch.countDown();

            for (Future<?> future : futures) {

                future.get(5, TimeUnit.SECONDS);
            }
        }

        assertEquals(
                1000L + operations * amount,
                service.getBalance("A")
        );
    }

    @Test
    @Timeout(10)
    void shouldPreventConcurrentOverdraft()
            throws Exception {

        CountDownLatch startLatch = new CountDownLatch(1);
        // Confirm both competitors are ready before exposing the same initial balance.
        CountDownLatch readyLatch = new CountDownLatch(2);

        try (ExecutorService executor =
                     Executors.newFixedThreadPool(2)) {

            Callable<Boolean> firstDebit = () -> {

                readyLatch.countDown();
                startLatch.await();

                return tryDebit("TX-1");
            };

            Callable<Boolean> secondDebit = () -> {

                readyLatch.countDown();
                startLatch.await();

                return tryDebit("TX-2");
            };

            Future<Boolean> first =
                    executor.submit(firstDebit);

            Future<Boolean> second =
                    executor.submit(secondDebit);

            boolean bothReady =
                    readyLatch.await(3, TimeUnit.SECONDS);

            startLatch.countDown();

            assertTrue(bothReady);

            int successfulOperations =
                    (first.get(3, TimeUnit.SECONDS) ? 1 : 0)
                            +
                            (second.get(3, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulOperations);

            assertEquals(300L, service.getBalance("A"));
        }
    }

    private boolean tryDebit(String transactionId) {

        try {
            service.debit("A", 700, transactionId);

            return true;

        } catch (InsufficientBalanceException exception) {

            return false;
        }
    }

    @Test
    @Timeout(30)
    void shouldMaintainConsistencyUnderMixedConcurrentOperations()
            throws Exception {

        service.credit("A", 99_000, "INITIAL-CREDIT");

        repository.create(new Account("B", 100_000));

        ExecutorService executor =
                Executors.newFixedThreadPool(
                        16,
                        Thread.ofPlatform().daemon().factory()
                );

        // A shared start gate makes credit, debit, and transfer contend on the same account state.
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < 1000; i++) {

                int index = i;

                futures.add(executor.submit(() -> {

                    start.await();

                    service.credit(
                            "A", 100, "CREDIT-" + index
                    );

                    return null;
                }));

                futures.add(executor.submit(() -> {

                    start.await();

                    service.debit(
                            "A", 50, "DEBIT-" + index
                    );

                    return null;
                }));

                futures.add(executor.submit(() -> {

                    start.await();

                    service.transfer(
                            "A", "B", 30, "TRANSFER-" + index
                    );

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {

                future.get(10, TimeUnit.SECONDS);
            }

            assertEquals(
                    120_000L,
                    service.getBalance("A")
            );

            assertEquals(
                    130_000L,
                    service.getBalance("B")
            );

        } finally {

            start.countDown();
            executor.shutdownNow();
        }
    }
}
