package com.example.celehub.Model;

/** Body của POST /api/devices: gửi FCM token của máy lên để server đẩy thông báo. */
public class RegisterDeviceRequest {
    private final String fcmToken;

    public RegisterDeviceRequest(String fcmToken) {
        this.fcmToken = fcmToken;
    }
}