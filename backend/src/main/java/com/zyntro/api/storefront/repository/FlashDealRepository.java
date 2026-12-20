package com.zyntro.api.storefront.repository;

import com.zyntro.api.storefront.domain.FlashDeal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface FlashDealRepository extends JpaRepository<FlashDeal, UUID> {

    @Query("""
            SELECT d FROM FlashDeal d
            WHERE d.active = true
              AND d.startsAt <= :now
              AND d.endsAt > :now
            ORDER BY d.sortOrder ASC, d.createdAt DESC
            """)
    List<FlashDeal> findAllActiveAt(@Param("now") Instant now);

    @Query("""
            SELECT d FROM FlashDeal d
            WHERE d.active = true
              AND d.startsAt <= :now
              AND d.endsAt > :now
            ORDER BY d.sortOrder ASC, d.createdAt DESC
            """)
    Page<FlashDeal> findPageActiveAt(@Param("now") Instant now, Pageable pageable);

    @Query("""
            SELECT d FROM FlashDeal d
            WHERE d.active = true
              AND d.startsAt <= :now
              AND d.endsAt > :now
              AND d.categorySlug IN :slugs
            ORDER BY d.sortOrder ASC, d.createdAt DESC
            """)
    Page<FlashDeal> findPageActiveByCategorySlugs(
            @Param("slugs") Collection<String> slugs,
            @Param("now") Instant now,
            Pageable pageable
    );

    List<FlashDeal> findAllByActiveTrueAndStartsAtAfter(Instant now);

    List<FlashDeal> findAllByOrderBySortOrderAscCreatedAtDesc();
}
