package com.zyntro.api.storefront.repository;

import com.zyntro.api.storefront.domain.HeroBanner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HeroBannerRepository extends JpaRepository<HeroBanner, UUID> {

    List<HeroBanner> findAllByActiveTrueOrderBySortOrderAscCreatedAtDesc();

    List<HeroBanner> findAllByOrderBySortOrderAscCreatedAtDesc();
}
