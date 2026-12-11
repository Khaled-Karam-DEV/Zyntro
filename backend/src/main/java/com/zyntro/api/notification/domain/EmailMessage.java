package com.zyntro.api.notification.domain;

public record EmailMessage(
        String to,
        String subject,
        String htmlBody,
        String plainTextBody
) {
}
