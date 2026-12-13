package com.zyntro.api.catalog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Reusable specification schema attached to a category or inherited by subcategories. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "spec_templates")
public class SpecTemplateDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String slug;

    private String nameEn;
    private String nameAr;
    private String descriptionEn;
    private String descriptionAr;

    @Builder.Default
    private int schemaVersion = 1;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private List<SpecFieldDefinition> fields = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;
}
