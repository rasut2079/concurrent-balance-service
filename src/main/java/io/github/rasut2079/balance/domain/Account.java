package io.github.rasut2079.balance.domain;

import java.util.concurrent.locks.ReentrantLock;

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