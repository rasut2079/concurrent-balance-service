package io.github.rasut2079.balance.domain;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Holds an account balance and the lock that protects it.
 *
 * <p>A lock per account keeps compound balance operations atomic without serializing work on
 * unrelated accounts. The lock is reentrant because service operations read the balance after
 * acquiring it explicitly.</p>
 */
public final class Account {

    private final String id;

    private long balance;

    private final ReentrantLock lock = new ReentrantLock();

    public Account(String id, long initialBalance) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Account ID must not be blank");
        }

        if (initialBalance < 0) {
            throw new IllegalArgumentException(
                    "Initial balance must not be negative");
        }

        this.id = id;
        this.balance = initialBalance;
    }

    public String getId() {
        return id;
    }

    public long getBalance() {
        lock.lock();
        try {
            return balance;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Replaces the balance while preserving the non-negative balance invariant.
     *
     * <p>The caller must own this account's lock so validation and mutation remain in the same
     * critical section.</p>
     *
     * @param newBalance validated replacement balance
     * @throws IllegalStateException if the current thread does not own the account lock
     * @throws IllegalArgumentException if the replacement balance is negative
     */
    public void updateBalance(long newBalance) {
        if (!lock.isHeldByCurrentThread()) {
            throw new IllegalStateException(
                    "Account lock must be held");
        }

        if (newBalance < 0) {
            throw new IllegalArgumentException(
                    "Balance must not be negative");
        }

        this.balance = newBalance;
    }

    public void lock() {
        lock.lock();
    }

    public void unlock() {
        lock.unlock();
    }
}
