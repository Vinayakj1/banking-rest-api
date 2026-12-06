package com.vinayak.bank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One row in the transaction ledger.
 *
 * The ledger is the source of truth, the account balance is a (verified)
 * summary of it. A transfer always writes exactly TWO entries that share a
 * referenceId: a DEBIT on the source account and a CREDIT on the target.
 * Entries are never updated or deleted, only appended — the same model real
 * core-banking systems use, because an auditor can replay the ledger and
 * must arrive at today's balance.
 *
 * balanceAfter snapshots the owning account's balance immediately after this
 * entry, so a statement is self-contained and never has to be recomputed.
 */
@Entity
@Table(name = "transaction_entries",
        indexes = {
                @Index(name = "idx_entries_account", columnList = "account_id"),
                @Index(name = "idx_entries_reference", columnList = "reference_id"),
                @Index(name = "idx_entries_idempotency", columnList = "idempotency_key")
        })
public class TransactionEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EntryType entryType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    /** Shared by the DEBIT and CREDIT rows of one transfer. */
    @Column(name = "reference_id", nullable = false, length = 36)
    private String referenceId;

    /** Client-supplied Idempotency-Key of the transfer, if any. */
    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(length = 250)
    private String description;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public TransactionEntry() {
    }

    public TransactionEntry(Account account, EntryType entryType, BigDecimal amount,
                            BigDecimal balanceAfter, String referenceId,
                            String idempotencyKey, String description) {
        this.account = account;
        this.entryType = entryType;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.referenceId = referenceId;
        this.idempotencyKey = idempotencyKey;
        this.description = description;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Account getAccount() {
        return account;
    }

    public void setAccount(Account account) {
        this.account = account;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public void setEntryType(EntryType entryType) {
        this.entryType = entryType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(BigDecimal balanceAfter) {
        this.balanceAfter = balanceAfter;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
