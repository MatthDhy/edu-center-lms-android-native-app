package com.celehub.backend.tuition;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.celehub.backend.user.User;

@Entity
@Table(name = "bank_unmatched_transactions")
public class BankUnmatchedTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bank_txn_id", unique = true, length = 100)
    private String bankTxnId;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 40)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UnmatchedStatus status = UnmatchedStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_bill_id")
    private TuitionBill resolvedBill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected BankUnmatchedTransaction() {}

    public BankUnmatchedTransaction(String bankTxnId, BigDecimal amount, String content, String reason) {
        this.bankTxnId = bankTxnId;
        this.amount = amount;
        this.content = content;
        this.reason = reason;
    }

    public void resolve(TuitionBill bill, User admin, String note) {
        this.status = UnmatchedStatus.RESOLVED;
        this.resolvedBill = bill;
        this.resolvedBy = admin;
        this.resolvedAt = LocalDateTime.now();
        this.note = note;
    }

    public void ignore(User admin, String note) {
        this.status = UnmatchedStatus.IGNORED;
        this.resolvedBy = admin;
        this.resolvedAt = LocalDateTime.now();
        this.note = note;
    }

    public Long getId() { return id; }
    public String getBankTxnId() { return bankTxnId; }
    public BigDecimal getAmount() { return amount; }
    public String getContent() { return content; }
    public String getReason() { return reason; }
    public UnmatchedStatus getStatus() { return status; }
    public TuitionBill getResolvedBill() { return resolvedBill; }
    public User getResolvedBy() { return resolvedBy; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
