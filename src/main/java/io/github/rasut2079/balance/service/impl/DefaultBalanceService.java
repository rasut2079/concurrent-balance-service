package io.github.rasut2079.balance.service.impl;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.domain.TransactionRequest;
import io.github.rasut2079.balance.exception.AccountNotFoundException;
import io.github.rasut2079.balance.exception.BalanceOverflowException;
import io.github.rasut2079.balance.exception.InsufficientBalanceException;
import io.github.rasut2079.balance.exception.InvalidAmountException;
import io.github.rasut2079.balance.exception.InvalidTransferException;
import io.github.rasut2079.balance.idempotency.IdempotencyManager;
import io.github.rasut2079.balance.repository.AccountRepository;
import io.github.rasut2079.balance.service.BalanceService;
import org.springframework.stereotype.Service;

@Service
public class DefaultBalanceService implements BalanceService {

    private final AccountRepository accountRepository;
    private final IdempotencyManager idempotencyManager;

    public DefaultBalanceService(
            AccountRepository accountRepository,
            IdempotencyManager idempotencyManager) {

        this.accountRepository = accountRepository;
        this.idempotencyManager = idempotencyManager;
    }

    @Override
    public void credit(
            String accountId,
            long amount,
            String transactionId) {

        validateAccountId(accountId);
        validateAmount(amount);
        validateTransactionId(transactionId);

        TransactionRequest request = TransactionRequest.credit(accountId, amount);

        idempotencyManager.execute(
                transactionId,
                request,
                () -> executeCredit(accountId, amount)
        );
    }

    private void executeCredit(String accountId, long amount) {

        Account account = findAccount(accountId);

        // Reading, overflow validation, and mutation must observe one account state.
        account.lock();

        try {
            long currentBalance = account.getBalance();
            long newBalance = addWithoutOverflow(accountId, currentBalance, amount);
            account.updateBalance(newBalance);
        } finally {
            account.unlock();
        }
    }

    @Override
    public void debit(
            String accountId,
            long amount,
            String transactionId) {

        validateAccountId(accountId);
        validateAmount(amount);
        validateTransactionId(transactionId);

        TransactionRequest request = TransactionRequest.debit(accountId, amount);

        idempotencyManager.execute(
                transactionId,
                request,
                () -> executeDebit(accountId, amount)
        );
    }

    private void executeDebit(String accountId, long amount) {

        Account account = findAccount(accountId);

        // Keep the funds check and subtraction in one critical section to prevent overdrafts.
        account.lock();

        try {
            long currentBalance = account.getBalance();
            if (currentBalance < amount) {
                throw new InsufficientBalanceException(accountId);
            }
            account.updateBalance(currentBalance - amount);
        } finally {
            account.unlock();
        }
    }

    private long addWithoutOverflow(
            String accountId,
            long currentBalance,
            long amount) {

        try {
            return Math.addExact(currentBalance, amount);
        } catch (ArithmeticException exception) {
            throw new BalanceOverflowException(
                    accountId,
                    exception
            );
        }
    }

    @Override
    public void transfer(
            String sourceAccountId,
            String destinationAccountId,
            long amount,
            String transactionId) {

        validateAccountId(sourceAccountId);
        validateAccountId(destinationAccountId);
        validateAmount(amount);
        validateTransactionId(transactionId);

        if (sourceAccountId.equals(destinationAccountId)) {
            throw new InvalidTransferException(
                    "Source and destination accounts must be different"
            );
        }

        TransactionRequest request = TransactionRequest.transfer(
                sourceAccountId,
                destinationAccountId,
                amount
        );

        idempotencyManager.execute(
                transactionId,
                request,
                () -> executeTransfer(
                        sourceAccountId,
                        destinationAccountId,
                        amount
                )
        );
    }

    private void executeTransfer(
            String sourceAccountId,
            String destinationAccountId,
            long amount) {

        Account source = findAccount(sourceAccountId);
        Account destination = findAccount(destinationAccountId);

        // Every transfer uses the same global order, preventing circular lock acquisition.
        boolean sourceFirst = source.getId().compareTo(destination.getId()) < 0;
        Account firstLock = sourceFirst ? source : destination;
        Account secondLock = sourceFirst ? destination : source;

        firstLock.lock();

        try {
            secondLock.lock();
            try {
                // Derive and validate both results first so expected failures cannot leave a partial transfer.
                long sourceBalance = source.getBalance();
                long destinationBalance = destination.getBalance();
                if (sourceBalance < amount) {
                    throw new InsufficientBalanceException(sourceAccountId);
                }
                long newSourceBalance = sourceBalance - amount;
                long newDestinationBalance = addWithoutOverflow(
                        destinationAccountId,
                        destinationBalance,
                        amount
                );

                source.updateBalance(newSourceBalance);
                destination.updateBalance(newDestinationBalance);
            } finally {
                secondLock.unlock();
            }

        } finally {
            firstLock.unlock();
        }
    }

    @Override
    public long getBalance(String accountId) {

        validateAccountId(accountId);

        return findAccount(accountId).getBalance();
    }

    private Account findAccount(String accountId) {

        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    private void validateAmount(long amount) {

        if (amount <= 0) {
            throw new InvalidAmountException(amount);
        }
    }

    private void validateAccountId(String accountId) {

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException(
                    "Account ID must not be blank");
        }
    }

    private void validateTransactionId(String transactionId) {

        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction ID must not be blank");
        }
    }
}
