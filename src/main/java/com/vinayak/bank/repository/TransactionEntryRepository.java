package com.vinayak.bank.repository;

import com.vinayak.bank.entity.TransactionEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionEntryRepository extends JpaRepository<TransactionEntry, Long> {

    /** Account statement: newest entries first. */
    Page<TransactionEntry> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);

    /** Both rows of a transfer carry the same idempotency key. */
    List<TransactionEntry> findByIdempotencyKey(String idempotencyKey);
}
