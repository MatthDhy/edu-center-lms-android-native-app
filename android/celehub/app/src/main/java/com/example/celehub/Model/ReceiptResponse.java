package com.example.celehub.Model;

/** GET /api/tuition/receipts/{paymentId}. method: VIETQR | CASH. */
public class ReceiptResponse {
    private Long paymentId;
    private String receiptNo;
    private Long billId;
    private String studentName;
    private String courseName;
    private String title;
    private long amount;
    private String method;
    private String paidAt;           // "2026-11-20T09:30:00"
    private String transferContent;

    public Long getPaymentId() { return paymentId; }
    public String getReceiptNo() { return receiptNo; }
    public String getStudentName() { return studentName; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public long getAmount() { return amount; }
    public String getMethod() { return method; }
    public String getPaidAt() { return paidAt; }
    public String getTransferContent() { return transferContent; }
}