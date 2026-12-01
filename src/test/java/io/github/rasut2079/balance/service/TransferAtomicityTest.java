package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.exception.*;
import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import io.github.rasut2079.balance.repository.AccountRepository;
import io.github.rasut2079.balance.repository.impl.InMemoryAccountRepository;
import io.github.rasut2079.balance.service.impl.DefaultBalanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TransferAtomicityTest {

    private AccountRepository repository;
    private BalanceService balanceService;

    @BeforeEach
    void setUp() {

        repository = new InMemoryAccountRepository();

        repository.create(new Account("A", 1000));
        repository.create(new Account("B", 500));

        balanceService = new DefaultBalanceService(
                repository,
                new IdempotencyManager()
        );
    }

    @Test
    void shouldTransferBalanceSuccessfully() {

        balanceService.transfer("A", "B", 300, "TX-1");

        assertEquals(700L, balanceService.getBalance("A"));
        assertEquals(800L, balanceService.getBalance("B"));
    }

    @Test
    void shouldPreserveTotalBalance() {

        long initialTotal =
                balanceService.getBalance("A")
                        + balanceService.getBalance("B");

        balanceService.transfer("A", "B", 300, "TX-1");

        long finalTotal =
                balanceService.getBalance("A")
                        + balanceService.getBalance("B");

        assertEquals(initialTotal, finalTotal);
    }

    @Test
    void shouldRejectTransferWithInsufficientBalance() {

        assertThrows(
                InsufficientBalanceException.class,
                () -> balanceService.transfer(
                        "A", "B", 1500, "TX-1")
        );

        assertInitialBalances();
    }

    @Test
    void shouldRejectTransferToUnknownAccount() {

        assertThrows(
                AccountNotFoundException.class,
                () -> balanceService.transfer(
                        "A", "UNKNOWN", 300, "TX-1")
        );

        assertInitialBalances();
    }

    @Test
    void shouldRejectTransferFromUnknownAccount() {

        assertThrows(
                AccountNotFoundException.class,
                () -> balanceService.transfer(
                        "UNKNOWN", "B", 300, "TX-1")
        );

        assertInitialBalances();
    }

    @Test
    void shouldRejectSameAccountTransfer() {

        assertThrows(
                InvalidTransferException.class,
                () -> balanceService.transfer(
                        "A", "A", 300, "TX-1")
        );

        assertInitialBalances();
    }

    @Test
    void shouldRejectInvalidTransferAmount() {

        assertThrows(
                InvalidAmountException.class,
                () -> balanceService.transfer(
                        "A", "B", 0, "TX-1")
        );

        assertInitialBalances();
    }

    @Test
    void shouldPreventPartialTransferOnOverflow() {

        repository.create(
                new Account("MAX", Long.MAX_VALUE)
        );

        assertThrows(
                BalanceOverflowException.class,
                () -> balanceService.transfer(
                        "A", "MAX", 300, "TX-1")
        );

        assertEquals(
                1000L,
                balanceService.getBalance("A")
        );

        assertEquals(
                Long.MAX_VALUE,
                balanceService.getBalance("MAX")
        );
    }

    @Test
    void shouldAllowTransferOfEntireBalance() {

        balanceService.transfer(
                "A", "B", 1000, "TX-1"
        );

        assertEquals(0L, balanceService.getBalance("A"));

        assertEquals(1500L, balanceService.getBalance("B"));
    }

    private void assertInitialBalances() {

        assertEquals(1000L, balanceService.getBalance("A"));

        assertEquals(500L, balanceService.getBalance("B"));
    }
}
