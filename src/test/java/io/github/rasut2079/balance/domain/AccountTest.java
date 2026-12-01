package io.github.rasut2079.balance.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountTest {

    @Test
    void shouldCreateAccountWithInitialBalance() {

        Account account = new Account("A", 1000);

        assertEquals("A", account.getId());
        assertEquals(1000L, account.getBalance());
    }

    @Test
    void shouldRejectNegativeInitialBalance() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Account("A", -100)
        );
    }

    @Test
    void shouldRejectInvalidAccountId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Account("", 1000)
        );
    }

    @Test
    void shouldRejectUpdateWithoutHoldingLock() {

        Account account = new Account("A", 1000);

        assertThrows(
                IllegalStateException.class,
                () -> account.updateBalance(500)
        );

        assertEquals(1000L, account.getBalance());
    }

    @Test
    void shouldUpdateBalanceWhenLockIsHeld() {

        Account account = new Account("A", 1000);

        account.lock();

        try {
            account.updateBalance(1500);
        } finally {
            account.unlock();
        }

        assertEquals(1500L, account.getBalance());
    }

    @Test
    void shouldRejectNegativeBalanceUpdate() {

        Account account = new Account("A", 1000);

        account.lock();

        try {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> account.updateBalance(-500)
            );
        } finally {
            account.unlock();
        }

        assertEquals(1000L, account.getBalance());
    }
}