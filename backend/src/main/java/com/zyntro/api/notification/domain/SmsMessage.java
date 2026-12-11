package com.zyntro.api.notification.domain;

public record SmsMessage(
        String toPhoneE164,
        String body
) {
}
