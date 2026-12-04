package io.github.rasut2079.balance.service;

/**
 * Defines balance operations for existing accounts.
 *
 * <p>Transaction identifiers are global idempotency keys. Repeating an identifier with the
 * same request replays its original outcome; reusing it for a different request is rejected.
 * Implementations must not allow a successful operation to produce a negative balance.</p>
 */
public interface BalanceService {

    /**
     * Adds a positive amount to an account exactly once for the supplied transaction ID.
     *
     * @param accountId existing, non-blank account identifier
     * @param amount positive amount to add
     * @param transactionId non-blank idempotency key
     * @throws IllegalArgumentException if an identifier is blank
     * @throws io.github.rasut2079.balance.exception.InvalidAmountException if the amount is not positive
     * @throws io.github.rasut2079.balance.exception.AccountNotFoundException if the account does not exist
     * @throws io.github.rasut2079.balance.exception.BalanceOverflowException if the resulting balance exceeds {@code long}
     * @throws io.github.rasut2079.balance.exception.IdempotencyConflictException if the transaction ID belongs to another request
     */
    void credit(
            String accountId,
            long amount,
            String transactionId
    );

    /**
     * Removes a positive amount when sufficient funds are available, applying the request once.
     *
     * @param accountId existing, non-blank account identifier
     * @param amount positive amount to remove
     * @param transactionId non-blank idempotency key
     * @throws IllegalArgumentException if an identifier is blank
     * @throws io.github.rasut2079.balance.exception.InvalidAmountException if the amount is not positive
     * @throws io.github.rasut2079.balance.exception.AccountNotFoundException if the account does not exist
     * @throws io.github.rasut2079.balance.exception.InsufficientBalanceException if available funds are insufficient
     * @throws io.github.rasut2079.balance.exception.IdempotencyConflictException if the transaction ID belongs to another request
     */
    void debit(
            String accountId,
            long amount,
            String transactionId
    );

    /**
     * Moves a positive amount between two different accounts as one operation.
     *
     * @param sourceAccountId existing, non-blank source account identifier
     * @param destinationAccountId existing, non-blank destination account identifier
     * @param amount positive amount to transfer
     * @param transactionId non-blank idempotency key
     * @throws IllegalArgumentException if an identifier is blank
     * @throws io.github.rasut2079.balance.exception.InvalidAmountException if the amount is not positive
     * @throws io.github.rasut2079.balance.exception.InvalidTransferException if source and destination are the same
     * @throws io.github.rasut2079.balance.exception.AccountNotFoundException if either account does not exist
     * @throws io.github.rasut2079.balance.exception.InsufficientBalanceException if source funds are insufficient
     * @throws io.github.rasut2079.balance.exception.BalanceOverflowException if the destination balance would overflow {@code long}
     * @throws io.github.rasut2079.balance.exception.IdempotencyConflictException if the transaction ID belongs to another request
     */
    void transfer(
            String sourceAccountId,
            String destinationAccountId,
            long amount,
            String transactionId
    );

    /**
     * Returns a consistent balance for one account.
     *
     * @param accountId existing, non-blank account identifier
     * @return current account balance
     * @throws IllegalArgumentException if the account identifier is blank
     * @throws io.github.rasut2079.balance.exception.AccountNotFoundException if the account does not exist
     */
    long getBalance(String accountId);
}
