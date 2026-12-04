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

    public Long getBillId() { return billId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public long getAmount() { return amount; }
    public String getBankName() { return bankName; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountName() { return accountName; }
    public String getTransferContent() { return transferContent; }
    public String getQrImageUrl() { return qrImageUrl; }
}