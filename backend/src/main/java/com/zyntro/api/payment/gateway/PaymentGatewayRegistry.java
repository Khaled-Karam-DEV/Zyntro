package com.zyntro.api.payment.gateway;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class PaymentGatewayRegistry {

    private final PaymentProperties properties;
    private final Map<PaymentProviderCode, PaymentGatewayProvider> providers = new EnumMap<>(PaymentProviderCode.class);

    public PaymentGatewayRegistry(PaymentProperties properties, List<PaymentGatewayProvider> providerList) {
        this.properties = properties;
        for (PaymentGatewayProvider p : providerList) {
            providers.put(p.providerCode(), p);
        }
    }

    public PaymentGatewayProvider activeProvider() {
        PaymentProviderCode code = parseProviderCode(properties.provider());
        return requireProvider(code);
    }

    public PaymentGatewayProvider requireProvider(String rawCode) {
        return requireProvider(parseProviderCode(rawCode));
    }

    public PaymentGatewayProvider requireProvider(PaymentProviderCode code) {
        PaymentGatewayProvider provider = providers.get(code);
        if (provider == null) {
            throw new AppException(
                    "PAYMENT_PROVIDER_NOT_FOUND",
                    "Payment provider is not available: " + code,
                    HttpStatus.NOT_FOUND
            );
        }
        return provider;
    }

    public static PaymentProviderCode parseProviderCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return PaymentProviderCode.SANDBOX;
        }
        try {
            return PaymentProviderCode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new AppException(
                    "PAYMENT_PROVIDER_NOT_FOUND",
                    "Unknown payment provider.",
                    HttpStatus.NOT_FOUND
            );
        }
    }
}
