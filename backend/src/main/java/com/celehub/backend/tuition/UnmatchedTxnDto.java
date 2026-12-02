package com.celehub.backend.tuition;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record UnmatchedTxnDto(
        Long id,
        String bankTxnId,
        BigDecimal amount,
        String content,
        String reason,
        UnmatchedStatus status,
        Long resolvedBillId,
        Long resolvedById,
        String resolvedByName,
        LocalDateTime resolvedAt,
        String note,
        LocalDateTime createdAt) {

    public static UnmatchedTxnDto from(BankUnmatchedTransaction t) {
        return new UnmatchedTxnDto(
                t.getId(),
                t.getBankTxnId(),
                t.getAmount(),
                t.getContent(),
                t.getReason(),
                t.getStatus(),
                t.getResolvedBill() == null ? null : t.getResolvedBill().getId(),
                t.getResolvedBy() == null ? null : t.getResolvedBy().getId(),
                t.getResolvedBy() == null ? null : t.getResolvedBy().getFullName(),
                t.getResolvedAt(),
                t.getNote(),
                t.getCreatedAt()
        );
    }
}
