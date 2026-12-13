package com.zyntro.api.catalog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Multi-level catalog category node stored in MongoDB with materialized ancestor chain. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "categories")
@CompoundIndex(name = "idx_cat_parent_active_sort", def = "{'parentId': 1, 'active': 1, 'sortOrder': 1}")
public class CategoryDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String slug;

    @Indexed
    @Builder.Default
    private List<String> previousSlugs = new ArrayList<>();

    @Indexed
    private String parentId;

    @Indexed
    @Builder.Default
    private List<String> ancestors = new ArrayList<>();

    private int level;

    private String nameEn;
    private String nameAr;
    private String descriptionEn;
    private String descriptionAr;

    private String iconKey;
    private String imageUrl;

    @Indexed
    private String specTemplateId;

    private long productCount;
    private int sortOrder;

    @Builder.Default
    private boolean active = true;

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;
}
