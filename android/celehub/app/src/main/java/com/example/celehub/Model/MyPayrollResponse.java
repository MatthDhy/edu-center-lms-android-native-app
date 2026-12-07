package com.example.celehub.Model;

import java.util.List;

public class MyPayrollResponse {
    private String month;
    private String status;      // NOT_READY | APPROVED
    private long total;
    private double hours;
    private List<PayrollItem> items;

    public String getMonth() { return month; }
    public String getStatus() { return status; }
    public long getTotal() { return total; }
    public double getHours() { return hours; }
    public List<PayrollItem> getItems() { return items; }
    public boolean isApproved() { return "APPROVED".equals(status); }
}
