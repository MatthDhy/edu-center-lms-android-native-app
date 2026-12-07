package com.example.celehub.Model;

public class BankAccountDto {
    private String bankName;
    private String accountNumber;
    private String accountHolder;

    public BankAccountDto() {}

    public BankAccountDto(String bankName, String accountNumber, String accountHolder) {
        this.bankName = bankName;
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
    }

    public String getBankName() { return bankName; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountHolder() { return accountHolder; }

    public boolean hasAccount() {
        return bankName != null && !bankName.trim().isEmpty()
                && accountNumber != null && !accountNumber.trim().isEmpty();
    }
}
