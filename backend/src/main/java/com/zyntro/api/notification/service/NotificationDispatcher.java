package com.zyntro.api.notification.service;

import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.notification.domain.EmailMessage;
import com.zyntro.api.notification.domain.SmsMessage;
import com.zyntro.api.notification.provider.EmailSender;
import com.zyntro.api.notification.provider.SmsSender;
import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.notification.template.EmailTemplateRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final RetryExecutor retryExecutor;
    private final EmailTemplateRenderer emailTemplateRenderer;

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendEmailAsync(EmailMessage message) {
        boolean delivered = retryExecutor.executeWithRetry(
                "send-email:" + message.subject(),
                () -> emailSender.send(message)
        );
        return CompletableFuture.completedFuture(delivered);
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendSmsAsync(SmsMessage message) {
        boolean delivered = retryExecutor.executeWithRetry(
                "send-sms:" + PhoneNormalizer.mask(message.toPhoneE164()),
                () -> smsSender.send(message)
        );
        return CompletableFuture.completedFuture(delivered);
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendVerificationEmailAsync(
            String toEmail,
            String fullName,
            String verifyUrl,
            int expiryMinutes
    ) {
        EmailMessage email = emailTemplateRenderer.renderEmailVerification(toEmail, fullName, verifyUrl, expiryMinutes);
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry("send-verification-email", () -> emailSender.send(email))
        );
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendPasswordResetEmailAsync(
            String toEmail,
            String fullName,
            String resetUrl,
            int expiryMinutes
    ) {
        EmailMessage email = emailTemplateRenderer.renderPasswordReset(toEmail, fullName, resetUrl, expiryMinutes);
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry("send-password-reset-email", () -> emailSender.send(email))
        );
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendOtpSmsAsync(String phoneE164, String otpCode, int ttlMinutes) {
        String body = "Your ZYNTRO verification code is " + otpCode + ". It expires in " + ttlMinutes + " minutes. Never share this code.";
        SmsMessage sms = new SmsMessage(phoneE164, body);
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry(
                        "send-otp-sms:" + PhoneNormalizer.mask(phoneE164),
                        () -> smsSender.send(sms)
                )
        );
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendOrderConfirmationAsync(
            String toEmail,
            String phoneE164,
            String fullName,
            String orderNumber,
            String formattedTotal,
            String itemSummary
    ) {
        boolean emailDelivered = true;
        if (toEmail != null && !toEmail.isBlank()) {
            EmailMessage email = emailTemplateRenderer.renderOrderConfirmation(
                    toEmail, fullName, orderNumber, formattedTotal, itemSummary
            );
            emailDelivered = retryExecutor.executeWithRetry(
                    "send-order-email:" + orderNumber,
                    () -> emailSender.send(email)
            );
        }

        boolean smsDelivered = true;
        if (phoneE164 != null && !phoneE164.isBlank()) {
            SmsMessage sms = new SmsMessage(
                    phoneE164,
                    "ZYNTRO Order #" + orderNumber + " confirmed! Total: " + formattedTotal + ". Thank you for shopping with us."
            );
            smsDelivered = retryExecutor.executeWithRetry(
                    "send-order-sms:" + orderNumber,
                    () -> smsSender.send(sms)
            );
        }

        return CompletableFuture.completedFuture(emailDelivered && smsDelivered);
    }
}
