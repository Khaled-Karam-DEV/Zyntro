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

/** Hardware manufacturer / brand profile stored in MongoDB. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "brands")
public class BrandDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String slug;

    private String nameEn;
    private String nameAr;
    private String logoUrl;
    private String countryOfOrigin;
    private String officialWarrantyEn;
    private String officialWarrantyAr;

    @Indexed
    @Builder.Default
    private List<String> categorySlugs = new ArrayList<>();

    private long productCount;
    private boolean featured;
    private int sortOrder;

    @Builder.Default
    private boolean active = true;

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;
}
