package io.github.rasut2079.balance.service;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.exception.AccountNotFoundException;
import io.github.rasut2079.balance.exception.BalanceOverflowException;
import io.github.rasut2079.balance.exception.InsufficientBalanceException;
import io.github.rasut2079.balance.exception.InvalidAmountException;
import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import io.github.rasut2079.balance.repository.AccountRepository;
import io.github.rasut2079.balance.repository.impl.InMemoryAccountRepository;
import io.github.rasut2079.balance.service.impl.DefaultBalanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BalanceServiceTest {

    private AccountRepository repository;
    private BalanceService service;

    @BeforeEach
    void setUp() {

        repository = new InMemoryAccountRepository();

        repository.create(new Account("A", 1000));
        repository.create(new Account("B", 500));

        service = new DefaultBalanceService(
                repository,
                new IdempotencyManager()
        );
    }

    @Test
    void shouldCreditAccount() {

        service.credit("A", 500, "TX-1");

        assertEquals(1500L, service.getBalance("A"));
    }

    @Test
    void shouldDebitAccount() {

        service.debit("A", 700, "TX-1");

        assertEquals(300L, service.getBalance("A"));
    }

    @Test
    void shouldRejectInsufficientBalance() {

        assertThrows(
                InsufficientBalanceException.class,
                () -> service.debit("A", 1200, "TX-1")
        );

        assertEquals(1000L, service.getBalance("A"));
    }

    @Test
    void shouldAllowExactBalanceDebit() {

        service.debit("A", 1000, "TX-1");

        assertEquals(0L, service.getBalance("A"));
    }

    @Test
    void shouldRejectZeroAmount() {

        assertThrows(
                InvalidAmountException.class,
                () -> service.credit("A", 0, "TX-1")
        );

        assertEquals(1000L, service.getBalance("A"));
    }

    @Test
    void shouldRejectNegativeAmount() {

        assertThrows(
                InvalidAmountException.class,
                () -> service.debit("A", -100, "TX-1")
        );

        assertEquals(1000L, service.getBalance("A"));
    }

    @Test
    void shouldRejectUnknownAccount() {

        assertThrows(
                AccountNotFoundException.class,
                () -> service.credit("UNKNOWN", 100, "TX-1")
        );
    }

    @Test
    void shouldRejectBalanceOverflow() {

        repository.create(
                new Account("MAX", Long.MAX_VALUE));

        assertThrows(
                BalanceOverflowException.class,
                () -> service.credit("MAX", 1, "TX-1")
        );

        assertEquals(
                Long.MAX_VALUE,
                service.getBalance("MAX")
        );
    }

    @Test
    void shouldRejectInvalidTransactionId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.credit("A", 100, "")
        );

        assertEquals(1000L, service.getBalance("A"));
    }



}