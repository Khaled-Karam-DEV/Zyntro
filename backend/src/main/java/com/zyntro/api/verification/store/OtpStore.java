package com.zyntro.api.verification.store;

import com.zyntro.api.verification.domain.OtpPurpose;

import java.time.Duration;
import java.util.Optional;

public interface OtpStore {

    void save(OtpPurpose purpose, String phoneE164, String otpHash, Duration ttl);

    Optional<OtpRecord> find(OtpPurpose purpose, String phoneE164);

    long incrementAttempts(OtpPurpose purpose, String phoneE164);

    void delete(OtpPurpose purpose, String phoneE164);

    record OtpRecord(String hash, int attempts) {
    }
}
