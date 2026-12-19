package com.zyntro.api.payment.repository;

import com.zyntro.api.payment.domain.PaymentWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaymentWebhookEventRepository extends JpaRepository<PaymentWebhookEvent, UUID> {

    boolean existsByProviderAndProviderEventId(String provider, String providerEventId);
}
