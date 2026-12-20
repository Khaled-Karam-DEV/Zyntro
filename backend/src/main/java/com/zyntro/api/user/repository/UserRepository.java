package com.zyntro.api.user.repository;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.user.domain.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCaseAndDeletedFalse(String email);

    Optional<User> findByPhoneAndDeletedFalse(String phone);

    Optional<User> findByIdAndDeletedFalse(UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);

    long countByRoleAndDeletedFalse(Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.deleted = false")
    List<User> findActiveByRoleForUpdate(@Param("role") Role role);

    @Query("""
            SELECT u FROM User u
            WHERE u.deleted = false
              AND (:role IS NULL OR u.role = :role)
              AND (
                    :q IS NULL
                    OR LOWER(COALESCE(u.email, '')) LIKE CONCAT('%', LOWER(:q), '%')
                    OR LOWER(u.fullName) LIKE CONCAT('%', LOWER(:q), '%')
                    OR LOWER(COALESCE(u.phone, '')) LIKE CONCAT('%', LOWER(:q), '%')
                  )
            ORDER BY u.createdAt DESC
            """)
    Page<User> searchAdminUsers(
            @Param("role") Role role,
            @Param("q") String query,
            Pageable pageable
    );
}
