package com.zyntro.api.auth.repository;

import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.auth.domain.UserOAuthLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserOAuthLinkRepository extends JpaRepository<UserOAuthLink, UUID> {

    Optional<UserOAuthLink> findByProviderAndProviderUserId(OAuthProvider provider, String providerUserId);

    Optional<UserOAuthLink> findByUserIdAndProvider(UUID userId, OAuthProvider provider);

    void deleteAllByUserId(UUID userId);
}
