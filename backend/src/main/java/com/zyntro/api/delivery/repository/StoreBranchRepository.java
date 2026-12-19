package com.zyntro.api.delivery.repository;

import com.zyntro.api.delivery.domain.StoreBranch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface StoreBranchRepository extends JpaRepository<StoreBranch, UUID> {

    @Query("""
            SELECT b FROM StoreBranch b
            JOIN FETCH b.governorate g
            LEFT JOIN FETCH b.zone z
            WHERE b.active = TRUE AND b.pickupEnabled = TRUE AND g.active = TRUE
            ORDER BY b.sortOrder ASC, b.nameEn ASC
            """)
    List<StoreBranch> findAllActivePickupWithGovernorate();
}
