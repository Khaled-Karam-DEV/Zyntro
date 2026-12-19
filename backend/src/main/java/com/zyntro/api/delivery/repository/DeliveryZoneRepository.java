package com.zyntro.api.delivery.repository;

import com.zyntro.api.delivery.domain.DeliveryZone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliveryZoneRepository extends JpaRepository<DeliveryZone, UUID> {

    @Query("""
            SELECT z FROM DeliveryZone z
            JOIN FETCH z.governorate g
            WHERE z.active = TRUE AND g.active = TRUE
            ORDER BY g.sortOrder ASC, z.sortOrder ASC, z.nameEn ASC
            """)
    List<DeliveryZone> findAllActiveWithGovernorate();

    @Query("""
            SELECT z FROM DeliveryZone z
            JOIN FETCH z.governorate g
            WHERE z.id = :id AND z.active = TRUE AND g.active = TRUE
            """)
    Optional<DeliveryZone> findActiveByIdWithGovernorate(@Param("id") UUID id);

    @Query("""
            SELECT z FROM DeliveryZone z
            JOIN FETCH z.governorate g
            WHERE z.code = :code AND z.active = TRUE AND g.active = TRUE
            """)
    Optional<DeliveryZone> findActiveByCodeWithGovernorate(@Param("code") String code);
}
