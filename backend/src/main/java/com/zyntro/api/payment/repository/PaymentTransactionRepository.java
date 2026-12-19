package com.zyntro.api.payment.repository;

import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByProviderSessionId(String providerSessionId);

    Optional<PaymentTransaction> findByProviderSessionIdAndUserId(String providerSessionId, UUID userId);

    Optional<PaymentTransaction> findTopByOrderIdOrderByCreatedAtDesc(UUID orderId);

    List<PaymentTransaction> findByOrderIdAndStatus(UUID orderId, PaymentTransactionStatus status);

    List<PaymentTransaction> findByOrderIdInAndStatus(Collection<UUID> orderIds, PaymentTransactionStatus status);
}
