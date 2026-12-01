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

class IdempotencyTest {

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
    void shouldApplyDuplicateCreditOnlyOnce() {

        balanceService.credit("A", 100, "TX-1");
        balanceService.credit("A", 100, "TX-1");
        balanceService.credit("A", 100, "TX-1");

        assertEquals(1100L, balanceService.getBalance("A"));
    }

    @Test
    void shouldApplyDuplicateDebitOnlyOnce() {

        balanceService.debit("A", 100, "TX-1");
        balanceService.debit("A", 100, "TX-1");
        balanceService.debit("A", 100, "TX-1");

        assertEquals(900L, balanceService.getBalance("A"));
    }

    @Test
    void shouldApplyDuplicateTransferOnlyOnce() {

        balanceService.transfer("A", "B", 300, "TX-1");
        balanceService.transfer("A", "B", 300, "TX-1");
        balanceService.transfer("A", "B", 300, "TX-1");

        assertEquals(700L, balanceService.getBalance("A"));
        assertEquals(800L, balanceService.getBalance("B"));
    }

    @Test
    void shouldRejectSameTransactionIdWithDifferentAmount() {

        balanceService.credit("A", 100, "TX-1");

        assertThrows(
                IdempotencyConflictException.class,
                () -> balanceService.credit("A", 200, "TX-1")
        );

        assertEquals(1100L, balanceService.getBalance("A"));
    }

    @Test
    void shouldRejectSameTransactionIdWithDifferentAccount() {

        balanceService.credit("A", 100, "TX-1");

        assertThrows(
                IdempotencyConflictException.class,
                () -> balanceService.credit("B", 100, "TX-1")
        );

        assertEquals(1100L, balanceService.getBalance("A"));
        assertEquals(500L, balanceService.getBalance("B"));
    }

    @Test
    void shouldRejectSameTransactionIdWithDifferentOperation() {

        balanceService.credit("A", 100, "TX-1");

        assertThrows(
                IdempotencyConflictException.class,
                () -> balanceService.debit("A", 100, "TX-1")
        );

        assertEquals(1100L, balanceService.getBalance("A"));
    }

    @Test
    void shouldReplayFailedTransaction() {

        assertThrows(
                InsufficientBalanceException.class,
                () -> balanceService.debit("A", 2000, "TX-1")
        );

        balanceService.credit("A", 5000, "TX-2");

        assertThrows(
                InsufficientBalanceException.class,
                () -> balanceService.debit("A", 2000, "TX-1")
        );

        assertEquals(6000L, balanceService.getBalance("A"));
    }

    @Test
    void shouldAllowNewTransactionAfterPreviousFailure() {

        assertThrows(
                InsufficientBalanceException.class,
                () -> balanceService.debit("A", 2000, "TX-1")
        );

        balanceService.credit("A", 5000, "TX-2");

        balanceService.debit("A", 2000, "TX-3");

        assertEquals(4000L, balanceService.getBalance("A"));
    }
}