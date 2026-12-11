package com.zyntro.api.storefront.repository;

import com.zyntro.api.storefront.domain.MegaMenuNode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MegaMenuNodeRepository extends JpaRepository<MegaMenuNode, UUID> {

    List<MegaMenuNode> findAllByActiveTrueOrderBySortOrderAscNameEnAsc();

    Optional<MegaMenuNode> findBySlugAndActiveTrue(String slug);

    boolean existsBySlug(String slug);
}
