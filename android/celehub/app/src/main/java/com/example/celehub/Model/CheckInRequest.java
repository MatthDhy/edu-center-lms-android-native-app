package com.example.celehub.Model;

public class CheckInRequest {
    private final String qrPayload;
    private final String pinCode;

    public CheckInRequest(String qrPayload, String pinCode) {
        this.qrPayload = qrPayload;
        this.pinCode = pinCode;
    }
}
