package com.vinayak.bank.service;

import com.vinayak.bank.dto.TransferRequest;
import com.vinayak.bank.dto.TransferResponse;
import com.vinayak.bank.entity.Account;
import com.vinayak.bank.entity.AccountType;
import com.vinayak.bank.entity.EntryType;
import com.vinayak.bank.entity.TransactionEntry;
import com.vinayak.bank.exception.InsufficientFundsException;
import com.vinayak.bank.repository.AccountRepository;
import com.vinayak.bank.repository.TransactionEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionEntryRepository transactionEntryRepository;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(accountRepository, transactionEntryRepository);
    }

    @Test
    void transfer_movesMoneyAndWritesBothLedgerEntries() {
        Account from = account(1L, "1000.00");
        Account to = account(2L, "250.00");
        when(transactionEntryRepository.findByIdempotencyKey("key-123")).thenReturn(List.of());
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(to));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionEntryRepository.save(any(TransactionEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response = transferService.transfer(
                new TransferRequest(1L, 2L, new BigDecimal("300.00"), "rent"), "key-123");

        assertEquals(0, new BigDecimal("700.00").compareTo(from.getBalance()));
        assertEquals(0, new BigDecimal("550.00").compareTo(to.getBalance()));
        assertNotNull(response.referenceId());
        assertEquals(0, new BigDecimal("300.00").compareTo(response.amount()));
        assertEquals(0, new BigDecimal("700.00").compareTo(response.fromAccountBalanceAfter()));
        assertEquals(0, new BigDecimal("550.00").compareTo(response.toAccountBalanceAfter()));
        // One DEBIT + one CREDIT row: the ledger always balances.
        verify(transactionEntryRepository, times(2)).save(any(TransactionEntry.class));
    }

    @Test
    void transfer_insufficientFunds_throwsAndChangesNothing() {
        Account from = account(1L, "100.00");
        Account to = account(2L, "0.00");
        when(transactionEntryRepository.findByIdempotencyKey("key-124")).thenReturn(List.of());
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(to));

        assertThrows(InsufficientFundsException.class, () -> transferService.transfer(
                new TransferRequest(1L, 2L, new BigDecimal("500.00"), null), "key-124"));

        assertEquals(0, new BigDecimal("100.00").compareTo(from.getBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(to.getBalance()));
        verify(transactionEntryRepository, never()).save(any(TransactionEntry.class));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void transfer_sameIdempotencyKey_replaysOriginalResultWithoutMovingMoneyAgain() {
        Account from = account(1L, "700.00");
        Account to = account(2L, "550.00");
        TransactionEntry debit = new TransactionEntry(from, EntryType.DEBIT,
                new BigDecimal("300.00"), new BigDecimal("700.00"), "ref-1", "key-9", "rent");
        debit.setCreatedAt(LocalDateTime.now());
        TransactionEntry credit = new TransactionEntry(to, EntryType.CREDIT,
                new BigDecimal("300.00"), new BigDecimal("550.00"), "ref-1", "key-9", "rent");
        credit.setCreatedAt(LocalDateTime.now());
        when(transactionEntryRepository.findByIdempotencyKey("key-9")).thenReturn(List.of(debit, credit));

        TransferResponse response = transferService.transfer(
                new TransferRequest(1L, 2L, new BigDecimal("300.00"), "rent"), "key-9");

        assertEquals("ref-1", response.referenceId());
        assertEquals(0, new BigDecimal("700.00").compareTo(response.fromAccountBalanceAfter()));
        verify(accountRepository, never()).findById(anyLong());
        verify(accountRepository, never()).save(any(Account.class));
    }

    private Account account(Long id, String balance) {
        Account account = new Account("10000000000" + id, "Holder " + id,
                "holder" + id + "@example.com", AccountType.CURRENT, new BigDecimal(balance));
        account.setId(id);
        return account;
    }
}
