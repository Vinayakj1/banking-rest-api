package com.vinayak.bank.service;

import com.vinayak.bank.dto.CreateAccountRequest;
import com.vinayak.bank.entity.Account;
import com.vinayak.bank.entity.AccountStatus;
import com.vinayak.bank.entity.TransactionEntry;
import com.vinayak.bank.exception.AccountNotFoundException;
import com.vinayak.bank.exception.InvalidStatusTransitionException;
import com.vinayak.bank.repository.AccountRepository;
import com.vinayak.bank.repository.TransactionEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final TransactionEntryRepository transactionEntryRepository;

    public AccountService(AccountRepository accountRepository,
                          TransactionEntryRepository transactionEntryRepository) {
        this.accountRepository = accountRepository;
        this.transactionEntryRepository = transactionEntryRepository;
    }

    @Transactional
    public Account createAccount(CreateAccountRequest request) {
        BigDecimal openingBalance = request.initialDeposit() != null
                ? request.initialDeposit()
                : BigDecimal.ZERO;
        Account account = new Account(
                generateAccountNumber(),
                request.holderName(),
                request.email(),
                request.accountType(),
                openingBalance);
        return accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public Account getAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    @Transactional(readOnly = true)
    public Page<Account> listAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }

    @Transactional
    public Account updateStatus(Long accountId, AccountStatus target) {
        Account account = getAccount(accountId);
        AccountStatus current = account.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(current, target);
        }
        // Business rule: an account can only be closed once its balance is
        // fully withdrawn/transferred out. Closing over money would strand it.
        if (target == AccountStatus.CLOSED
                && account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidStatusTransitionException(
                    "Cannot close account id=" + accountId + " with non-zero balance "
                            + account.getBalance() + "; withdraw or transfer the funds first");
        }
        account.setStatus(target);
        return accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public Page<TransactionEntry> getStatement(Long accountId, Pageable pageable) {
        // 404 (not an empty page) when the account does not exist at all.
        getAccount(accountId);
        return transactionEntryRepository.findByAccountIdOrderByCreatedAtDesc(accountId, pageable);
    }

    /**
     * 12-digit numeric account number, regenerated on the (very unlikely)
     * collision. The unique constraint on the column is the real guard;
     * this loop just avoids surfacing that constraint as a 500.
     */
    private String generateAccountNumber() {
        String candidate;
        do {
            long number = ThreadLocalRandom.current().nextLong(100_000_000_000L, 1_000_000_000_000L);
            candidate = String.valueOf(number);
        } while (accountRepository.existsByAccountNumber(candidate));
        return candidate;
    }
}
