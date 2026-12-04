package io.github.rasut2079.balance.repository.impl;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.repository.AccountRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Stores accounts in the current JVM for a dependency-free challenge implementation.
 *
 * <p>{@link ConcurrentHashMap} makes lookup and account creation safe under concurrent access.
 * This repository is neither durable nor shared across service instances.</p>
 */
@Repository
public class InMemoryAccountRepository
        implements AccountRepository {

    private final ConcurrentMap<String, Account> accounts =
            new ConcurrentHashMap<>();

    @Override
    public Optional<Account> findById(String accountId) {

        return Optional.ofNullable(accounts.get(accountId));
    }

    @Override
    public void create(Account account) {

        Account existingAccount = accounts.putIfAbsent(
                account.getId(),
                account
        );

        if (existingAccount != null) {
            throw new IllegalStateException(
                    "Account already exists: " + account.getId());
        }
    }
}
