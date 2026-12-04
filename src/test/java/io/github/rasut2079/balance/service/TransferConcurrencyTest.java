package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.Account;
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
class TransferConcurrencyTest {

    private AccountRepository repository;
    private BalanceService balanceService;

    @BeforeEach
    void setUp() {

        repository = new InMemoryAccountRepository();

        repository.create(new Account("A", 100_000));
        repository.create(new Account("B", 100_000));


        balanceService = new DefaultBalanceService(
                repository,
                new IdempotencyManager()
        );    }

    @Test
    void shouldPreserveConsistencyDuringConcurrentTransfers()
            throws Exception {

        int operations = 1000;

        ExecutorService executor =
                Executors.newFixedThreadPool(16);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < operations; i++) {

                String transactionId = "TX-" + i;

                futures.add(executor.submit(() -> {

                    start.await();

                    balanceService.transfer(
                            "A", "B", 10, transactionId
                    );

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

            assertEquals(
                    90_000L,
                    balanceService.getBalance("A")
            );

            assertEquals(
                    110_000L,
                    balanceService.getBalance("B")
            );

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldCompleteOppositeDirectionTransfersWithoutDeadlock()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        // Align opposite-direction loops to exercise the global lock ordering under contention.
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            Future<?> first = executor.submit(() -> {

                ready.countDown();
                start.await();

                for (int i = 0; i < 1000; i++) {

                    balanceService.transfer(
                            "A", "B", 10, "AB-" + i
                    );
                }

                return null;
            });

            Future<?> second = executor.submit(() -> {

                ready.countDown();
                start.await();

                for (int i = 0; i < 1000; i++) {

                    balanceService.transfer(
                            "B", "A", 10, "BA-" + i
                    );
                }

                return null;
            });

            assertTrue(ready.await(3, TimeUnit.SECONDS));

            start.countDown();

            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);

            assertEquals(
                    100_000L,
                    balanceService.getBalance("A")
            );

            assertEquals(
                    100_000L,
                    balanceService.getBalance("B")
            );

        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }
}
