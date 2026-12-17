package com.zyntro.api.search.typesense;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Defines the Typesense 27.1 collection schema and typed dynamic spec field mapping for Zyntro products. */
public final class TypesenseProductSchema {

    public static final String DEFAULT_SORTING_FIELD = "createdAtEpoch";
    public static final String SPEC_NUM_PREFIX = "spec_num_";
    public static final String SPEC_ENUM_PREFIX = "spec_enum_";
    public static final String SPEC_MULTI_PREFIX = "spec_multi_";
    public static final String SPEC_BOOL_PREFIX = "spec_bool_";

    private TypesenseProductSchema() {
    }

    public static String specFieldName(SpecFieldDefinition field) {
        if (field == null || field.getKey() == null || field.getDataType() == null) {
            return null;
        }
        return specFieldName(field.getDataType(), field.getKey());
    }

    public static String specFieldName(SpecFieldType dataType, String key) {
        if (dataType == null || key == null || key.isBlank()) {
            return null;
        }
        return switch (dataType) {
            case NUMBER -> SPEC_NUM_PREFIX + key;
            case ENUM -> SPEC_ENUM_PREFIX + key;
            case MULTI_ENUM -> SPEC_MULTI_PREFIX + key;
            case BOOLEAN -> SPEC_BOOL_PREFIX + key;
            case TEXT -> null;
        };
    }

    public static Map<String, Object> buildCollectionSchema(String collectionName) {
        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(field("slug", "string", false, false, false));
        fields.add(field("nameEn", "string", false, false, false));
        fields.add(field("nameAr", "string", false, false, false));
        fields.add(field("nameSearch", "string", false, false, false));
        fields.add(field("shortDescriptionEn", "string", false, true, false));
        fields.add(field("shortDescriptionAr", "string", false, true, false));
        fields.add(field("descriptionSearch", "string", false, true, false));
        fields.add(field("modelNumber", "string", false, true, false));
        fields.add(field("skus", "string[]", false, true, false));

        fields.add(field("brandId", "string", false, false, false));
        fields.add(field("brandSlug", "string", true, false, false));
        fields.add(field("brandNameEn", "string", false, false, false));
        fields.add(field("brandNameAr", "string", false, false, false));
        fields.add(field("brandSearch", "string", false, false, false));

        fields.add(field("categoryId", "string", false, false, false));
        fields.add(field("categorySlug", "string", false, false, false));
        fields.add(field("categoryNameEn", "string", false, false, false));
        fields.add(field("categoryNameAr", "string", false, false, false));
        fields.add(field("categoryPathIds", "string[]", false, false, false));
        fields.add(field("categoryPathSlugs", "string[]", true, false, false));
        fields.add(field("categorySearch", "string", false, false, false));

        fields.add(field("specSearch", "string", false, true, false));

        fields.add(unindexedOptional("primaryImageKey", "string"));
        fields.add(unindexedOptional("primaryImageUrl", "string"));

        fields.add(field("minPrice", "float", true, false, true));
        fields.add(field("maxPrice", "float", true, false, false));
        fields.add(unindexedOptional("minPriceExact", "string"));
        fields.add(unindexedOptional("maxPriceExact", "string"));
        fields.add(unindexedOptional("compareAtPriceExact", "string"));
        fields.add(unindexedOptional("discountPercent", "int32"));

        fields.add(field("hasDiscount", "bool", true, false, false));
        fields.add(field("inStock", "bool", true, false, false));
        fields.add(unindexedOptional("hasVariants", "bool"));
        fields.add(unindexedOptional("hasWarranty", "bool"));
        fields.add(field("featured", "bool", true, false, true));

        fields.add(field("averageRating", "float", false, false, true));
        fields.add(field("reviewCount", "int32", false, false, true));
        fields.add(field(DEFAULT_SORTING_FIELD, "int64", false, false, true));

        // Dynamic typed regex fields keep identically named keys across categories collision-free.
        fields.add(field(SPEC_NUM_PREFIX + ".*", "float", true, true, false));
        fields.add(field(SPEC_ENUM_PREFIX + ".*", "string", true, true, false));
        fields.add(field(SPEC_MULTI_PREFIX + ".*", "string[]", true, true, false));
        fields.add(field(SPEC_BOOL_PREFIX + ".*", "bool", true, true, false));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("name", collectionName);
        schema.put("default_sorting_field", DEFAULT_SORTING_FIELD);
        schema.put("token_separators", List.of("-", "/", "."));
        schema.put("fields", fields);
        return schema;
    }

    private static Map<String, Object> field(
            String name,
            String type,
            boolean facet,
            boolean optional,
            boolean sort
    ) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("type", type);
        map.put("facet", facet);
        map.put("optional", optional);
        if (sort) {
            map.put("sort", true);
        }
        return map;
    }

    private static Map<String, Object> unindexedOptional(String name, String type) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("type", type);
        map.put("facet", false);
        map.put("optional", true);
        map.put("index", false);
        return map;
    }
}
