package com.celehub.backend.tuition;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface BankUnmatchedTransactionRepository extends JpaRepository<BankUnmatchedTransaction, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM BankUnmatchedTransaction t WHERE t.id = :id")
    Optional<BankUnmatchedTransaction> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query(value = """
        INSERT INTO bank_unmatched_transactions (bank_txn_id, amount, content, reason, status, created_at)
        VALUES (:bankTxnId, :amount, :content, :reason, 'PENDING', NOW())
        ON CONFLICT (bank_txn_id) DO NOTHING
        """, nativeQuery = true)
    void insertIgnoreDuplicate(@Param("bankTxnId") String bankTxnId,
                               @Param("amount") BigDecimal amount,
                               @Param("content") String content,
                               @Param("reason") String reason);

    @Query(value = """
            SELECT t FROM BankUnmatchedTransaction t
            LEFT JOIN FETCH t.resolvedBill
            LEFT JOIN FETCH t.resolvedBy
            ORDER BY t.createdAt DESC, t.id DESC""",
           countQuery = "SELECT COUNT(t) FROM BankUnmatchedTransaction t")
    Page<BankUnmatchedTransaction> findAllWithDetails(Pageable pageable);

    @Query(value = """
            SELECT t FROM BankUnmatchedTransaction t
            LEFT JOIN FETCH t.resolvedBill
            LEFT JOIN FETCH t.resolvedBy
            WHERE t.status = :status
            ORDER BY t.createdAt DESC, t.id DESC""",
           countQuery = "SELECT COUNT(t) FROM BankUnmatchedTransaction t WHERE t.status = :status")
    Page<BankUnmatchedTransaction> findByStatusWithDetails(@Param("status") UnmatchedStatus status, Pageable pageable);
}
