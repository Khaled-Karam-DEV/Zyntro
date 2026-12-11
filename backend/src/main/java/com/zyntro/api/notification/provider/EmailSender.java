package com.zyntro.api.notification.provider;

import com.zyntro.api.notification.domain.EmailMessage;

public interface EmailSender {

    void send(EmailMessage message);
}
