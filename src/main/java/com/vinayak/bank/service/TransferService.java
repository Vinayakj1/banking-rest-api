package com.vinayak.bank.service;

import com.vinayak.bank.dto.TransferRequest;
import com.vinayak.bank.dto.TransferResponse;
import com.vinayak.bank.entity.Account;
import com.vinayak.bank.entity.AccountStatus;
import com.vinayak.bank.entity.EntryType;
import com.vinayak.bank.entity.TransactionEntry;
import com.vinayak.bank.exception.AccountNotFoundException;
import com.vinayak.bank.exception.IdempotencyConflictException;
import com.vinayak.bank.exception.InsufficientFundsException;
import com.vinayak.bank.exception.InvalidTransferException;
import com.vinayak.bank.repository.AccountRepository;
import com.vinayak.bank.repository.TransactionEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransactionEntryRepository transactionEntryRepository;

    public TransferService(AccountRepository accountRepository,
                           TransactionEntryRepository transactionEntryRepository) {
        this.accountRepository = accountRepository;
        this.transactionEntryRepository = transactionEntryRepository;
    }

    /**
     * Moves money between two accounts atomically.
     *
     * The whole method is one database transaction: the debit, the credit
     * and both ledger entries either all commit or all roll back. There is
     * no state in which money has left one account but not arrived in the
     * other. Balances are additionally protected by optimistic locking
     * (@Version on Account) against concurrent transfers.
     *
     * Idempotency: if the client sends an Idempotency-Key, a retry of the
     * same transfer returns the original result instead of moving money
     * twice. Reusing the key with a different payload is a conflict (409).
     */
    @Transactional
    public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new InvalidTransferException("Source and destination accounts must be different");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            List<TransactionEntry> existing = transactionEntryRepository.findByIdempotencyKey(idempotencyKey);
            if (!existing.isEmpty()) {
                return replay(existing, request, idempotencyKey);
            }
        }

        Account from = loadAccount(request.fromAccountId());
        Account to = loadAccount(request.toAccountId());

        requireActive(from);
        requireActive(to);

        if (from.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException(from.getId(), from.getBalance(), request.amount());
        }

        from.debit(request.amount());
        to.credit(request.amount());
        accountRepository.save(from);
        accountRepository.save(to);

        String referenceId = UUID.randomUUID().toString();
        TransactionEntry debit = new TransactionEntry(from, EntryType.DEBIT, request.amount(),
                from.getBalance(), referenceId, idempotencyKey, request.description());
        TransactionEntry credit = new TransactionEntry(to, EntryType.CREDIT, request.amount(),
                to.getBalance(), referenceId, idempotencyKey, request.description());
        transactionEntryRepository.save(debit);
        transactionEntryRepository.save(credit);

        return new TransferResponse(referenceId, from.getId(), to.getId(), request.amount(),
                from.getBalance(), to.getBalance(), "COMPLETED", debit.getCreatedAt());
    }

    /** Rebuilds the original response from its two ledger entries. */
    private TransferResponse replay(List<TransactionEntry> entries, TransferRequest request,
                                    String idempotencyKey) {
        TransactionEntry debit = null;
        TransactionEntry credit = null;
        for (TransactionEntry entry : entries) {
            if (entry.getEntryType() == EntryType.DEBIT) {
                debit = entry;
            } else if (entry.getEntryType() == EntryType.CREDIT) {
                credit = entry;
            }
        }
        if (debit == null || credit == null
                || !debit.getAccount().getId().equals(request.fromAccountId())
                || !credit.getAccount().getId().equals(request.toAccountId())
                || debit.getAmount().compareTo(request.amount()) != 0) {
            throw new IdempotencyConflictException(idempotencyKey);
        }
        return new TransferResponse(debit.getReferenceId(),
                debit.getAccount().getId(), credit.getAccount().getId(), debit.getAmount(),
                debit.getBalanceAfter(), credit.getBalanceAfter(), "COMPLETED", debit.getCreatedAt());
    }

    private Account loadAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    private void requireActive(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException(
                    "Account id=" + account.getId() + " is " + account.getStatus()
                            + " and cannot take part in transfers");
        }
    }
}
