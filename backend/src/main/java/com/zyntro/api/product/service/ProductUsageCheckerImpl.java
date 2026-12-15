package com.zyntro.api.product.service;

import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.service.CatalogProductUsageChecker;
import com.zyntro.api.media.service.ReferencedMediaKeyProvider;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ProductUsageCheckerImpl implements CatalogProductUsageChecker, ReferencedMediaKeyProvider {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final MongoTemplate mongoTemplate;

    @Override
    public boolean hasProductsInCategory(String categoryId) {
        return productRepository.existsByCategoryId(categoryId);
    }

    @Override
    public boolean hasProductsForBrand(String brandId) {
        return productRepository.existsByBrandId(brandId);
    }

    @Override
    public void onCategoryReparented(String movedCategoryId, Set<String> affectedAncestorIds) {
        if (movedCategoryId == null || movedCategoryId.isBlank()) {
            return;
        }
        Set<String> countsToRefresh = new LinkedHashSet<>();
        if (affectedAncestorIds != null) {
            countsToRefresh.addAll(affectedAncestorIds);
        }

        List<CategoryDocument> subtreeNodes = new ArrayList<>();
        categoryRepository.findById(movedCategoryId).ifPresent(subtreeNodes::add);
        subtreeNodes.addAll(categoryRepository.findAllByAncestorsContaining(movedCategoryId));

        for (CategoryDocument cat : subtreeNodes) {
            countsToRefresh.add(cat.getId());
            List<String> newPathIds = new ArrayList<>();
            if (cat.getAncestors() != null) {
                newPathIds.addAll(cat.getAncestors());
            }
            newPathIds.add(cat.getId());
            mongoTemplate.updateMulti(
                    Query.query(Criteria.where("categoryId").is(cat.getId())),
                    new Update().set("categoryPathIds", newPathIds),
                    ProductDocument.class
            );
        }

        for (String targetCatId : countsToRefresh) {
            if (targetCatId == null || targetCatId.isBlank()) {
                continue;
            }
            long count = productRepository.countByCategoryPathIdsContainingAndStatus(targetCatId, ProductStatus.PUBLISHED);
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(targetCatId)),
                    new Update().set("productCount", count),
                    CategoryDocument.class
            );
        }
    }

    @Override
    public Set<String> findAllReferencedMediaKeys() {
        Query query = new Query();
        query.fields().include("gallery.objectKey").include("variants.imageKeys");
        List<ProductDocument> docs = mongoTemplate.find(query, ProductDocument.class);
        return extractMediaKeysFromDocs(docs, null);
    }

    @Override
    public Set<String> findReferencedMediaKeysIn(Set<String> candidateKeys) {
        if (candidateKeys == null || candidateKeys.isEmpty()) {
            return Set.of();
        }
        Query query = new Query(new Criteria().orOperator(
                Criteria.where("gallery.objectKey").in(candidateKeys),
                Criteria.where("variants.imageKeys").in(candidateKeys)
        ));
        query.fields().include("gallery.objectKey").include("variants.imageKeys");
        List<ProductDocument> docs = mongoTemplate.find(query, ProductDocument.class);
        return extractMediaKeysFromDocs(docs, candidateKeys);
    }

    private Set<String> extractMediaKeysFromDocs(List<ProductDocument> docs, Set<String> filterSet) {
        Set<String> keys = new HashSet<>();
        for (ProductDocument doc : docs) {
            if (doc.getGallery() != null) {
                for (ProductMediaItem item : doc.getGallery()) {
                    String key = item.getObjectKey();
                    if (key != null && !key.isBlank() && (filterSet == null || filterSet.contains(key))) {
                        keys.add(key);
                    }
                }
            }
            if (doc.getVariants() != null) {
                for (ProductVariant variant : doc.getVariants()) {
                    if (variant.getImageKeys() != null) {
                        for (String key : variant.getImageKeys()) {
                            if (key != null && !key.isBlank() && (filterSet == null || filterSet.contains(key))) {
                                keys.add(key);
                            }
                        }
                    }
                }
            }
        }
        return keys;
    }
}
