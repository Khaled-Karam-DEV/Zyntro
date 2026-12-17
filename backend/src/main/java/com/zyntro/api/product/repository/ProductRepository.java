package com.zyntro.api.product.repository;

import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends MongoRepository<ProductDocument, String> {

    Optional<ProductDocument> findBySlug(String slug);

    List<ProductDocument> findBySlugIn(Collection<String> slugs);

    Optional<ProductDocument> findByPreviousSlugsContaining(String slug);

    boolean existsByCategoryId(String categoryId);

    boolean existsByBrandId(String brandId);

    boolean existsByVariantsSku(String sku);

    boolean existsByVariantsSkuAndIdNot(String sku, String id);

    List<ProductDocument> findByVariantsSkuIn(Collection<String> skus);

    List<ProductDocument> findByVariantsSkuInAndIdNot(Collection<String> skus, String id);

    long countByCategoryPathIdsContainingAndStatus(String categoryId, ProductStatus status);

    long countByBrandIdAndStatus(String brandId, ProductStatus status);
}
