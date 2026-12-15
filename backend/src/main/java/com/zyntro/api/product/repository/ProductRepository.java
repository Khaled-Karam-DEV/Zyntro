package com.zyntro.api.product.repository;

import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ProductRepository extends MongoRepository<ProductDocument, String> {

    Optional<ProductDocument> findBySlug(String slug);

    Optional<ProductDocument> findByPreviousSlugsContaining(String slug);

    boolean existsByCategoryId(String categoryId);

    boolean existsByBrandId(String brandId);

    boolean existsByVariantsSku(String sku);

    boolean existsByVariantsSkuAndIdNot(String sku, String id);

    long countByCategoryPathIdsContainingAndStatus(String categoryId, ProductStatus status);

    long countByBrandIdAndStatus(String brandId, ProductStatus status);
}
