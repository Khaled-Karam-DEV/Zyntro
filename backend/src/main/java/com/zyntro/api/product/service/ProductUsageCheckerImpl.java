package com.zyntro.api.product.service;

import com.zyntro.api.catalog.service.CatalogProductUsageChecker;
import com.zyntro.api.media.service.ReferencedMediaKeyProvider;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ProductUsageCheckerImpl implements CatalogProductUsageChecker, ReferencedMediaKeyProvider {

    private final ProductRepository productRepository;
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
    public Set<String> findAllReferencedMediaKeys() {
        Query query = new Query();
        query.fields().include("gallery.objectKey").include("variants.imageKeys");
        List<ProductDocument> docs = mongoTemplate.find(query, ProductDocument.class);
        Set<String> keys = new HashSet<>();
        for (ProductDocument doc : docs) {
            if (doc.getGallery() != null) {
                for (ProductMediaItem item : doc.getGallery()) {
                    if (item.getObjectKey() != null && !item.getObjectKey().isBlank()) {
                        keys.add(item.getObjectKey());
                    }
                }
            }
            if (doc.getVariants() != null) {
                for (ProductVariant variant : doc.getVariants()) {
                    if (variant.getImageKeys() != null) {
                        for (String key : variant.getImageKeys()) {
                            if (key != null && !key.isBlank()) {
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
