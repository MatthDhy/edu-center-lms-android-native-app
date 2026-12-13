package com.example.celehub.Model;

/** GET /api/tuition/bills/{id}/vietqr */
public class VietQrResponse {
    private Long billId;
    private String courseName;
    private String title;
    private long amount;             // số tiền còn phải đóng
    private String bankName;
    private String accountNumber;
    private String accountName;
    private String transferContent;
    private String qrImageUrl;
    private String bankId;

    public Long getBillId() { return billId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public long getAmount() { return amount; }
    public String getBankName() { return bankName; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountName() { return accountName; }
    public String getTransferContent() { return transferContent; }
    public String getQrImageUrl() { return qrImageUrl; }

    /** Mã ngân hàng VietQR (vd "MB", "VCB", "970422"); fallback trích từ qrImageUrl nếu backend cũ chưa trả. */
    public String getBankId() {
        if (bankId != null && !bankId.trim().isEmpty()) {
            return bankId.trim();
        }
        if (qrImageUrl != null) {
            String prefix = "https://img.vietqr.io/image/";
            int start = qrImageUrl.indexOf(prefix);
            if (start >= 0) {
                String rest = qrImageUrl.substring(start + prefix.length());
                int dash = rest.indexOf('-');
                if (dash > 0) {
                    return rest.substring(0, dash).trim();
                }
            }
        }
        return null;
    }
}
