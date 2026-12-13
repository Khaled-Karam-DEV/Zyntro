package com.zyntro.api.catalog.repository;

import com.zyntro.api.catalog.domain.BrandDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface BrandRepository extends MongoRepository<BrandDocument, String> {

    boolean existsBySlug(String slug);

    List<BrandDocument> findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc();

    List<BrandDocument> findAllByOrderBySortOrderAscNameEnAsc();
}
