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
    public CompletableFuture<Boolean> sendOrderConfirmationEmailAsync(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            int totalItems
    ) {
        EmailMessage email = emailTemplateRenderer.renderOrderConfirmation(
                toEmail, fullName, orderNumber, totalFormatted, totalItems
        );
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry("send-order-confirmation:" + orderNumber, () -> emailSender.send(email))
        );
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendOrderPaidEmailAsync(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            int totalItems,
            String paymentMethodLabel
    ) {
        EmailMessage email = emailTemplateRenderer.renderOrderPaidConfirmation(
                toEmail, fullName, orderNumber, totalFormatted, totalItems, paymentMethodLabel
        );
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry("send-order-paid:" + orderNumber, () -> emailSender.send(email))
        );
    }

    @Async("notificationExecutor")
    public CompletableFuture<Boolean> sendOrderOutOfStockRefundEmailAsync(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            boolean refundedAutomatically
    ) {
        EmailMessage email = emailTemplateRenderer.renderOrderOutOfStockRefund(
                toEmail, fullName, orderNumber, totalFormatted, refundedAutomatically
        );
        return CompletableFuture.completedFuture(
                retryExecutor.executeWithRetry("send-order-oos-refund:" + orderNumber, () -> emailSender.send(email))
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
}
