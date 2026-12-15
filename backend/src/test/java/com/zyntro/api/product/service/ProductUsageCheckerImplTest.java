package com.zyntro.api.product.service;

import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductUsageCheckerImplTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private MongoTemplate mongoTemplate;

    @Test
    void onCategoryReparentedUpdatesSubtreeProductPathsAndAncestorCounts() {
        CategoryDocument moved = CategoryDocument.builder()
                .id("sub-5g")
                .ancestors(List.of("new-parent"))
                .build();
        CategoryDocument leaf = CategoryDocument.builder()
                .id("leaf-ultra")
                .ancestors(List.of("new-parent", "sub-5g"))
                .build();

        when(categoryRepository.findById("sub-5g")).thenReturn(Optional.of(moved));
        when(categoryRepository.findAllByAncestorsContaining("sub-5g")).thenReturn(List.of(leaf));
        when(productRepository.countByCategoryPathIdsContainingAndStatus(any(), eq(ProductStatus.PUBLISHED)))
                .thenReturn(4L);

        ProductUsageCheckerImpl checker = new ProductUsageCheckerImpl(
                productRepository, categoryRepository, mongoTemplate
        );
        checker.onCategoryReparented("sub-5g", Set.of("old-parent", "new-parent"));

        verify(mongoTemplate).updateMulti(
                any(Query.class),
                eq(new Update().set("categoryPathIds", List.of("new-parent", "sub-5g"))),
                eq(ProductDocument.class)
        );
        verify(mongoTemplate).updateMulti(
                any(Query.class),
                eq(new Update().set("categoryPathIds", List.of("new-parent", "sub-5g", "leaf-ultra"))),
                eq(ProductDocument.class)
        );
        verify(productRepository).countByCategoryPathIdsContainingAndStatus("old-parent", ProductStatus.PUBLISHED);
        verify(productRepository).countByCategoryPathIdsContainingAndStatus("new-parent", ProductStatus.PUBLISHED);
        verify(productRepository).countByCategoryPathIdsContainingAndStatus("sub-5g", ProductStatus.PUBLISHED);
        verify(productRepository).countByCategoryPathIdsContainingAndStatus("leaf-ultra", ProductStatus.PUBLISHED);
    }
}
