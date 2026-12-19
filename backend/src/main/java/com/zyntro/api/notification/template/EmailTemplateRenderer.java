package com.zyntro.api.notification.template;

import com.zyntro.api.notification.domain.EmailMessage;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class EmailTemplateRenderer {

    public EmailMessage renderEmailVerification(
            String toEmail,
            String fullName,
            String verifyUrl,
            int expiryMinutes
    ) {
        String safeName = escape(fullName);
        String safeUrl = escape(verifyUrl);
        String subject = "Confirm your ZYNTRO account email";

        String bodyHtml = """
                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                  Hi <strong>%s</strong>, welcome to ZYNTRO Electronics. Please confirm your email address to activate your account and start shopping.
                </p>
                <div style="margin:28px 0;text-align:center;">
                  <a href="%s" style="display:inline-block;background-color:#2563EB;color:#FFFFFF;text-decoration:none;font-weight:600;font-size:15px;padding:14px 28px;border-radius:10px;">
                    Verify Email Address
                  </a>
                </div>
                <p style="margin:0 0 12px;font-size:13px;line-height:1.6;color:#64748B;">
                  This single-use link expires in <strong>%d minutes</strong>. If the button doesn't work, copy and paste this URL into your browser:
                </p>
                <p style="margin:0;font-size:12px;word-break:break-all;color:#2563EB;">%s</p>
                """.formatted(safeName, safeUrl, expiryMinutes, safeUrl);

        String plainText = """
                Hi %s,

                Welcome to ZYNTRO Electronics. Confirm your email address using this single-use link (valid for %d minutes):
                %s

                If you did not create this account, you can safely ignore this email.
                """.formatted(fullName, expiryMinutes, verifyUrl);

        return new EmailMessage(
                toEmail,
                subject,
                renderLayout("Verify Your Email", bodyHtml),
                plainText
        );
    }

    public EmailMessage renderPasswordReset(
            String toEmail,
            String fullName,
            String resetUrl,
            int expiryMinutes
    ) {
        String safeName = escape(fullName);
        String safeUrl = escape(resetUrl);
        String subject = "Reset your ZYNTRO password";

        String bodyHtml = """
                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                  Hi <strong>%s</strong>, we received a request to reset the password on your ZYNTRO account.
                </p>
                <div style="margin:28px 0;text-align:center;">
                  <a href="%s" style="display:inline-block;background-color:#2563EB;color:#FFFFFF;text-decoration:none;font-weight:600;font-size:15px;padding:14px 28px;border-radius:10px;">
                    Reset Password
                  </a>
                </div>
                <p style="margin:0 0 12px;font-size:13px;line-height:1.6;color:#64748B;">
                  This single-use link expires in <strong>%d minutes</strong>. If you didn't request a password reset, you can safely ignore this email.
                </p>
                <p style="margin:0;font-size:12px;word-break:break-all;color:#2563EB;">%s</p>
                """.formatted(safeName, safeUrl, expiryMinutes, safeUrl);

        String plainText = """
                Hi %s,

                Use this single-use link to reset your ZYNTRO password (valid for %d minutes):
                %s

                If you did not request a password reset, ignore this email.
                """.formatted(fullName, expiryMinutes, resetUrl);

        return new EmailMessage(
                toEmail,
                subject,
                renderLayout("Password Reset Request", bodyHtml),
                plainText
        );
    }

    public EmailMessage renderOrderConfirmation(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            int totalItems
    ) {
        String safeName = escape(fullName);
        String safeOrderNumber = escape(orderNumber);
        String safeTotal = escape(totalFormatted);
        String subject = "ZYNTRO Order Confirmed: " + orderNumber;

        String bodyHtml = """
                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                  Hi <strong>%s</strong>, thank you for your order with ZYNTRO Electronics. We have received your Cash on Delivery order and it is awaiting confirmation.
                </p>
                <div style="margin:20px 0;padding:16px 20px;background-color:#F8FAFC;border-radius:12px;border:1px solid #E2E8F0;">
                  <p style="margin:0 0 8px;font-size:13px;color:#64748B;">Order Number</p>
                  <p style="margin:0 0 14px;font-size:18px;font-weight:700;color:#0F172A;direction:ltr;">%s</p>
                  <p style="margin:0 0 4px;font-size:13px;color:#64748B;">Items: <strong>%d</strong></p>
                  <p style="margin:0;font-size:15px;font-weight:700;color:#2563EB;">Total (COD): %s</p>
                </div>
                <p style="margin:0;font-size:13px;line-height:1.6;color:#64748B;">
                  Please have the exact amount ready upon delivery. You can track or manage your order anytime from My Orders.
                </p>
                """.formatted(safeName, safeOrderNumber, totalItems, safeTotal);

        String plainText = """
                Hi %s,

                Thank you for your order with ZYNTRO Electronics.
                Order Number: %s
                Items: %d
                Total (Cash on Delivery): %s

                You can track or manage your order anytime from My Orders.
                """.formatted(fullName, orderNumber, totalItems, totalFormatted);

        return new EmailMessage(
                toEmail,
                subject,
                renderLayout("Order Confirmed", bodyHtml),
                plainText
        );
    }

    public EmailMessage renderOrderPaidConfirmation(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            int totalItems,
            String paymentMethodLabel
    ) {
        String safeName = escape(fullName);
        String safeOrderNumber = escape(orderNumber);
        String safeTotal = escape(totalFormatted);
        String safeMethod = escape(paymentMethodLabel);
        String subject = "ZYNTRO Payment Confirmed: " + orderNumber;

        String bodyHtml = """
                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                  Hi <strong>%s</strong>, your payment has been verified and your ZYNTRO order is now confirmed for fulfillment.
                </p>
                <div style="margin:20px 0;padding:16px 20px;background-color:#F8FAFC;border-radius:12px;border:1px solid #E2E8F0;">
                  <p style="margin:0 0 8px;font-size:13px;color:#64748B;">Order Number</p>
                  <p style="margin:0 0 14px;font-size:18px;font-weight:700;color:#0F172A;direction:ltr;">%s</p>
                  <p style="margin:0 0 4px;font-size:13px;color:#64748B;">Payment Method: <strong>%s</strong></p>
                  <p style="margin:0 0 4px;font-size:13px;color:#64748B;">Items: <strong>%d</strong></p>
                  <p style="margin:0;font-size:15px;font-weight:700;color:#2563EB;">Total Paid: %s</p>
                </div>
                <p style="margin:0;font-size:13px;line-height:1.6;color:#64748B;">
                  Track your order status anytime from My Orders.
                </p>
                """.formatted(safeName, safeOrderNumber, safeMethod, totalItems, safeTotal);

        String plainText = """
                Hi %s,

                Your payment has been verified and your ZYNTRO order is confirmed.
                Order Number: %s
                Payment Method: %s
                Items: %d
                Total Paid: %s

                Track your order anytime from My Orders.
                """.formatted(fullName, orderNumber, paymentMethodLabel, totalItems, totalFormatted);

        return new EmailMessage(
                toEmail,
                subject,
                renderLayout("Payment Confirmed", bodyHtml),
                plainText
        );
    }

    public EmailMessage renderOrderOutOfStockRefund(
            String toEmail,
            String fullName,
            String orderNumber,
            String totalFormatted,
            boolean refundedAutomatically
    ) {
        String safeName = escape(fullName);
        String safeOrderNumber = escape(orderNumber);
        String safeTotal = escape(totalFormatted);
        String refundLine = refundedAutomatically
                ? "Your payment has been refunded automatically."
                : "Our support team has flagged your payment for immediate full refund.";
        String subject = "ZYNTRO Update — Refund Initiated for " + orderNumber;

        String bodyHtml = """
                <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                  Hi <strong>%s</strong>, your payment for order <strong style="direction:ltr;">%s</strong> arrived after the reservation expired, and one or more items sold out in the meantime.
                </p>
                <div style="margin:20px 0;padding:16px 20px;background-color:#FEF2F2;border-radius:12px;border:1px solid #FECACA;">
                  <p style="margin:0 0 6px;font-size:14px;font-weight:700;color:#991B1B;">Amount: %s</p>
                  <p style="margin:0;font-size:13px;color:#7F1D1D;">%s</p>
                </div>
                """.formatted(safeName, safeOrderNumber, safeTotal, escape(refundLine));

        String plainText = """
                Hi %s,

                Your payment for order %s arrived after the reservation expired and an item sold out.
                Amount: %s
                %s
                """.formatted(fullName, orderNumber, totalFormatted, refundLine);

        return new EmailMessage(
                toEmail,
                subject,
                renderLayout("Refund Initiated", bodyHtml),
                plainText
        );
    }

    private String renderLayout(String heading, String innerHtml) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:24px 12px;background-color:#F8FAFC;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#0F172A;">
                  <div style="max-width:560px;margin:0 auto;background-color:#FFFFFF;border:1px solid #E2E8F0;border-radius:16px;overflow:hidden;">
                    <div style="padding:24px 28px;border-bottom:1px solid #E2E8F0;background-color:#FFFFFF;">
                      <span style="font-size:20px;font-weight:800;letter-spacing:0.06em;color:#0F172A;">ZYNTRO</span>
                      <span style="font-size:12px;font-weight:600;color:#2563EB;margin-left:8px;">ELECTRONICS</span>
                    </div>
                    <div style="padding:28px;">
                      <h1 style="margin:0 0 18px;font-size:22px;font-weight:700;color:#0F172A;">%s</h1>
                      %s
                    </div>
                    <div style="padding:16px 28px;background-color:#F8FAFC;border-top:1px solid #E2E8F0;font-size:12px;color:#94A3B8;">
                      ZYNTRO Electronics &amp; Appliances • Automated security notification
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(escape(heading), escape(heading), innerHtml);
    }

    private static String escape(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }
}
