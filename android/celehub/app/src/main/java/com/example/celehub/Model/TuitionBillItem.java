package com.example.celehub.Model;

/** Khoản học phí của học viên (khớp BillDto của backend). status: UNPAID | OVERDUE | PAID. */
public class TuitionBillItem {
    private Long id;
    private Long courseId;
    private String courseName;
    private String title;
    private long amount;
    private long paid;
    private String dueDate;          // "2026-11-20" (chỉ ngày)
    private String status;
    private String transferContent;
    private String paidAt;
    private Long paymentId;          // null nếu chưa có thanh toán

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public long getAmount() { return amount; }
    public long getPaid() { return paid; }
    public String getDueDate() { return dueDate; }
    public String getStatus() { return status; }
    public String getTransferContent() { return transferContent; }
    public String getPaidAt() { return paidAt; }
    public Long getPaymentId() { return paymentId; }

    public boolean isPaid() { return "PAID".equals(status); }
    public boolean isOverdue() { return "OVERDUE".equals(status); }
    public long getRemaining() { return Math.max(0, amount - paid); }
}