package com.zyntro.api.notification.provider;

import com.zyntro.api.notification.domain.SmsMessage;

public interface SmsSender {

    void send(SmsMessage message);
}
