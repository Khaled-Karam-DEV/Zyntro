package com.zyntro.api.notification.provider;

import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.notification.config.NotificationProperties;
import com.zyntro.api.notification.domain.SmsMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile({"dev", "local", "test"})
@ConditionalOnProperty(prefix = "zyntro.notification.sms", name = "provider", havingValue = "mock", matchIfMissing = false)
@RequiredArgsConstructor
public class MockSmsSender implements SmsSender {

    private final NotificationProperties notificationProperties;

    @Override
    public void send(SmsMessage message) {
        String senderId = notificationProperties.sms().senderId();
        String masked = PhoneNormalizer.mask(message.toPhoneE164());
        log.info("[MOCK-SMS] sender={} to={} length={}", senderId, masked, message.body().length());
        log.debug("[MOCK-SMS] sender={} to={} body=\"{}\"", senderId, masked, message.body());
    }
}
