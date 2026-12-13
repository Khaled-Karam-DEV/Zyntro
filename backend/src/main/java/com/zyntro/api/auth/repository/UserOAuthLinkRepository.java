package com.zyntro.api.auth.repository;

import com.zyntro.api.auth.domain.UserOAuthLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserOAuthLinkRepository extends JpaRepository<UserOAuthLink, UUID> {

    void deleteAllByUserId(UUID userId);
}
