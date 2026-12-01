package io.github.rasut2079.balance.repository.impl;

import io.github.rasut2079.balance.domain.Account;

import java.util.Optional;

public interface AccountRepository {

    Optional<Account> findById(String accountId);

    void create(Account account);
}
