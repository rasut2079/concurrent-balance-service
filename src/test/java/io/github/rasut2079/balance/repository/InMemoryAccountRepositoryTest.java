package io.github.rasut2079.balance.repository;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.repository.impl.AccountRepository;
import io.github.rasut2079.balance.repository.impl.InMemoryAccountRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryAccountRepositoryTest {

    private final AccountRepository repository =
            new InMemoryAccountRepository();

    @Test
    void shouldCreateAndFindAccount() {

        Account account = new Account("A", 1000);

        repository.create(account);

        assertSame(
                account,
                repository.findById("A").orElseThrow()
        );
    }

    @Test
    void shouldReturnEmptyForUnknownAccount() {

        assertTrue(repository.findById("UNKNOWN").isEmpty());
    }

    @Test
    void shouldRejectDuplicateAccount() {

        Account original = new Account("A", 1000);

        repository.create(original);

        assertThrows(
                IllegalStateException.class,
                () -> repository.create(new Account("A", 2000))
        );

        assertSame(
                original,
                repository.findById("A").orElseThrow()
        );
    }
}