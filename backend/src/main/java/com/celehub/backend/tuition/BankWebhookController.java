package com.celehub.backend.tuition;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.celehub.backend.common.AppException;

/**
 * Nhận webhook "tiền vào" từ SePay / Casso (khớp định dạng SePay):
 * header "Authorization: Apikey <BANK_WEBHOOK_SECRET>", body { id, content, transferAmount, transferType, referenceCode }.
 * Phải trả HTTP 2xx + {"success": true} thì SePay mới coi là đã nhận.
 */
@RestController
@RequestMapping("/api/webhooks")
public class BankWebhookController {
    private static final Logger log = LoggerFactory.getLogger(BankWebhookController.class);
    private final TuitionService tuitionService;
    private final UnmatchedLogService unmatchedLogService;
    private final String secret;

    public BankWebhookController(TuitionService tuitionService, String secret) {
        this(tuitionService, (UnmatchedLogService) null, secret);
    }

    public BankWebhookController(TuitionService tuitionService, UnmatchedLogService unmatchedLogService, String secret) {
        this.tuitionService = tuitionService;
        this.unmatchedLogService = unmatchedLogService;
        this.secret = secret;
    }

    @Autowired
    public BankWebhookController(TuitionService tuitionService, ObjectProvider<UnmatchedLogService> unmatchedLogServiceProvider,
                                 @Value("${app.bank.webhook-secret:}") String secret) {
        this(tuitionService, unmatchedLogServiceProvider.getIfAvailable(), secret);
    }

    @PostMapping("/bank")
    public Map<String, Object> bank(@RequestHeader(value = "Authorization", required = false) String auth,
                                    @RequestHeader(value = "X-Webhook-Secret", required = false) String xSecret,
                                    @RequestBody Map<String, Object> body) {
        if (secret == null || secret.isBlank()) throw new AppException(HttpStatus.FORBIDDEN, "Webhook chưa được cấu hình");
        String given = xSecret != null ? xSecret : (auth == null ? "" : auth.replaceFirst("(?i)^(apikey|bearer)\\s+", ""));
        if (!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8), given.trim().getBytes(StandardCharsets.UTF_8))) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Sai khóa webhook");
        }
        Object type = body.get("transferType");
        if (type != null && !"in".equalsIgnoreCase(String.valueOf(type))) return Map.of("success", true);   // bỏ qua tiền ra

        String txn = normalizeTxnId(body.get("id"), body.get("referenceCode"));
        String content = firstNonNull(body.get("content"), body.get("description"));
        BigDecimal amount = null;
        Object a = body.get("transferAmount") != null ? body.get("transferAmount") : body.get("amount");
        if (a != null) {
            try { amount = new BigDecimal(String.valueOf(a)); } catch (NumberFormatException ignored) { }
        }
        try {
            String result = tuitionService.processBank(txn, content, amount);
            return Map.of("success", true, "result", result);
        } catch (DataIntegrityViolationException ex) {
            return Map.of("success", true, "result", "DUPLICATE");
        } catch (Exception ex) {
            log.error("SePay webhook processing failed for txnId={}: {}", txn, ex.getMessage(), ex);
            if (unmatchedLogService != null) {
                try {
                    unmatchedLogService.logUnmatched(txn, amount, content, "WEBHOOK_ERROR");
                } catch (Exception logEx) {
                    log.warn("Could not record WEBHOOK_ERROR for txnId={}: {}", txn, logEx.getMessage());
                }
            }
            return Map.of("success", true, "result", "ERROR_LOGGED");
        }
    }

    private static String normalizeTxnId(Object id, Object referenceCode) {
        if (id != null) {
            String s = String.valueOf(id).trim();
            if (!s.isEmpty() && !"null".equalsIgnoreCase(s)) return "SEPAY_" + s;
        }
        if (referenceCode != null) {
            String ref = String.valueOf(referenceCode).trim();
            if (!ref.isEmpty() && !"null".equalsIgnoreCase(ref)) return ref;
        }
        return null;
    }

    private static String firstNonNull(Object a, Object b) {
        Object v = a != null ? a : b;
        return v == null ? null : String.valueOf(v);
    }
}
