package com.zyntro.api.user.repository;

import com.zyntro.api.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCaseAndDeletedFalse(String email);

    Optional<User> findByPhoneAndDeletedFalse(String phone);

    Optional<User> findByIdAndDeletedFalse(UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);
}
