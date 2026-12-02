package com.celehub.backend.tuition;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bean riêng để @Transactional(REQUIRES_NEW) được Spring AOP proxy kích hoạt khi ghi nhận
 * giao dịch ngân hàng chưa khớp — tránh rollback làm mất log đối soát.
 */
@Service
public class UnmatchedLogService {
    private final BankUnmatchedTransactionRepository repository;

    public UnmatchedLogService(BankUnmatchedTransactionRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logUnmatched(String bankTxnId, BigDecimal amount, String content, String reason) {
        String safeReason = cut(reason == null ? "UNKNOWN" : reason, 40);
        if (bankTxnId != null && !bankTxnId.isBlank()) {
            repository.insertIgnoreDuplicate(cut(bankTxnId.trim(), 100), amount, content, safeReason);
        } else {
            repository.save(new BankUnmatchedTransaction(null, amount, content, safeReason));
        }
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
