package com.zyntro.api.notification.provider;

import com.zyntro.api.notification.config.NotificationProperties;
import com.zyntro.api.notification.domain.SmsMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "zyntro.notification.sms", name = "provider", havingValue = "mock", matchIfMissing = false)
@RequiredArgsConstructor
public class MockSmsSender implements SmsSender {

    private final NotificationProperties notificationProperties;

    @Override
    public void send(SmsMessage message) {
        String senderId = notificationProperties.sms().senderId();
        log.info("[MOCK-SMS] sender={} to={} body=\"{}\"", senderId, message.toPhoneE164(), message.body());
    }
}
