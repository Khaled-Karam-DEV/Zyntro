package com.zyntro.api.notification.provider;

import com.zyntro.api.notification.config.NotificationProperties;
import com.zyntro.api.notification.domain.EmailMessage;
import com.zyntro.api.notification.exception.DeliveryException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;

@Component
@ConditionalOnProperty(prefix = "zyntro.notification.mail", name = "provider", havingValue = "smtp", matchIfMissing = true)
@RequiredArgsConstructor
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final NotificationProperties notificationProperties;

    @Override
    public void send(EmailMessage message) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            NotificationProperties.Mail mailProps = notificationProperties.mail();

            helper.setFrom(mailProps.fromAddress(), mailProps.fromName());
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            helper.setText(message.plainTextBody(), message.htmlBody());

            mailSender.send(mimeMessage);
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            throw new DeliveryException("Failed to send SMTP email to " + message.to(), ex);
        }
    }
}
