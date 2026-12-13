package com.zyntro.api.catalog.repository;

import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface SpecTemplateRepository extends MongoRepository<SpecTemplateDocument, String> {

    Optional<SpecTemplateDocument> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<SpecTemplateDocument> findAllByActiveTrueOrderByNameEnAsc();

    List<SpecTemplateDocument> findAllByOrderByNameEnAsc();
}
