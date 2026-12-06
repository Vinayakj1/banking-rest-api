package com.vinayak.bank.service;

import com.vinayak.bank.dto.CreateAccountRequest;
import com.vinayak.bank.entity.Account;
import com.vinayak.bank.entity.AccountStatus;
import com.vinayak.bank.entity.AccountType;
import com.vinayak.bank.exception.AccountNotFoundException;
import com.vinayak.bank.exception.InvalidStatusTransitionException;
import com.vinayak.bank.repository.AccountRepository;
import com.vinayak.bank.repository.TransactionEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionEntryRepository transactionEntryRepository;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, transactionEntryRepository);
    }

    @Test
    void createAccount_assignsAccountNumberActiveStatusAndOpeningBalance() {
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            account.setId(1L);
            return account;
        });

        Account created = accountService.createAccount(new CreateAccountRequest(
                "Asha Rao", "asha@example.com", AccountType.SAVINGS, new BigDecimal("5000.00")));

        assertEquals(1L, created.getId());
        assertNotNull(created.getAccountNumber());
        assertEquals(12, created.getAccountNumber().length());
        assertEquals(AccountStatus.ACTIVE, created.getStatus());
        assertEquals(0, new BigDecimal("5000.00").compareTo(created.getBalance()));
        assertEquals("Asha Rao", created.getHolderName());
    }

    @Test
    void getAccount_unknownId_throwsAccountNotFound() {
        when(accountRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class, () -> accountService.getAccount(99L));
    }

    @Test
    void updateStatus_activeToFrozen_isAllowed() {
        Account account = account(1L, AccountStatus.ACTIVE, BigDecimal.ZERO);
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Account updated = accountService.updateStatus(1L, AccountStatus.FROZEN);

        assertEquals(AccountStatus.FROZEN, updated.getStatus());
    }

    @Test
    void updateStatus_closedToActive_isRejected() {
        Account account = account(1L, AccountStatus.CLOSED, BigDecimal.ZERO);
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThrows(InvalidStatusTransitionException.class,
                () -> accountService.updateStatus(1L, AccountStatus.ACTIVE));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void updateStatus_closeWithNonZeroBalance_isRejected() {
        Account account = account(1L, AccountStatus.ACTIVE, new BigDecimal("100.00"));
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThrows(InvalidStatusTransitionException.class,
                () -> accountService.updateStatus(1L, AccountStatus.CLOSED));
        verify(accountRepository, never()).save(any(Account.class));
    }

    private Account account(Long id, AccountStatus status, BigDecimal balance) {
        Account account = new Account("123456789012", "Asha Rao", "asha@example.com",
                AccountType.SAVINGS, balance);
        account.setId(id);
        account.setStatus(status);
        return account;
    }
}
