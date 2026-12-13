package com.zyntro.api.catalog.repository;

import com.zyntro.api.catalog.domain.CategoryDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends MongoRepository<CategoryDocument, String> {

    Optional<CategoryDocument> findBySlug(String slug);

    Optional<CategoryDocument> findByPreviousSlugsContaining(String slug);

    boolean existsByParentId(String parentId);

    boolean existsBySpecTemplateId(String specTemplateId);

    List<CategoryDocument> findAllByActiveTrueOrderBySortOrderAscNameEnAsc();

    List<CategoryDocument> findAllByOrderByLevelAscSortOrderAscNameEnAsc();

    List<CategoryDocument> findAllByAncestorsContaining(String ancestorId);

    List<CategoryDocument> findAllByAncestorsContainingAndActiveTrueOrderBySortOrderAscNameEnAsc(String ancestorId);

    List<CategoryDocument> findAllByIdIn(Collection<String> ids);
}
