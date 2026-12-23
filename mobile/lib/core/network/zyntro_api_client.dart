import 'dart:async';
import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import '../../data/mock_catalog.dart';
import '../state/app_state.dart';

String formatEgp(num amount) {
  final intVal = amount.round();
  final digits = intVal.abs().toString();
  final buf = StringBuffer();
  for (var i = 0; i < digits.length; i++) {
    if (i > 0 && (digits.length - i) % 3 == 0) {
      buf.write(',');
    }
    buf.write(digits[i]);
  }
  return intVal < 0 ? '-${buf.toString()}' : buf.toString();
}

class MegaMenuNodeItem {
  const MegaMenuNodeItem({
    required this.id,
    required this.slug,
    required this.name,
    required this.iconKey,
    required this.itemCount,
    required this.children,
  });

  final String id;
  final String slug;
  final String name;
  final String iconKey;
  final int itemCount;
  final List<MegaMenuNodeItem> children;

  factory MegaMenuNodeItem.fromJson(Map<String, dynamic> json) {
    final rawChildren = json['children'] as List<dynamic>? ?? const [];
    return MegaMenuNodeItem(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      iconKey: (json['iconKey'] as String?) ?? 'smartphone',
      itemCount: (json['itemCount'] as num?)?.toInt() ?? 0,
      children: rawChildren
          .whereType<Map<String, dynamic>>()
          .map(MegaMenuNodeItem.fromJson)
          .toList(),
    );
  }
}

class PagedProductsResult {
  const PagedProductsResult({
    required this.items,
    required this.page,
    required this.size,
    required this.totalItems,
    required this.totalPages,
    required this.hasNext,
    required this.hasPrevious,
  });

  final List<ProductModel> items;
  final int page;
  final int size;
  final int totalItems;
  final int totalPages;
  final bool hasNext;
  final bool hasPrevious;
}

class CatalogBrandItem {
  const CatalogBrandItem({
    required this.id,
    required this.slug,
    required this.name,
    this.officialWarranty,
    required this.featured,
  });

  final String id;
  final String slug;
  final String name;
  final String? officialWarranty;
  final bool featured;

  factory CatalogBrandItem.fromJson(Map<String, dynamic> json) {
    return CatalogBrandItem(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      officialWarranty: json['officialWarranty'] as String?,
      featured: json['featured'] as bool? ?? false,
    );
  }
}

class CatalogSpecField {
  const CatalogSpecField({
    required this.key,
    required this.label,
    required this.dataType,
    this.unit,
    required this.filterable,
    required this.requiredField,
  });

  final String key;
  final String label;
  final String dataType;
  final String? unit;
  final bool filterable;
  final bool requiredField;

  factory CatalogSpecField.fromJson(Map<String, dynamic> json) {
    return CatalogSpecField(
      key: (json['key'] as String?) ?? '',
      label: (json['label'] as String?) ?? '',
      dataType: (json['dataType'] as String?) ?? 'TEXT',
      unit: json['unit'] as String?,
      filterable: json['filterable'] as bool? ?? false,
      requiredField: json['required'] as bool? ?? false,
    );
  }
}

class CatalogSpecTemplate {
  const CatalogSpecTemplate({
    required this.id,
    required this.slug,
    required this.name,
    required this.schemaVersion,
    required this.fields,
  });

  final String id;
  final String slug;
  final String name;
  final int schemaVersion;
  final List<CatalogSpecField> fields;

  factory CatalogSpecTemplate.fromJson(Map<String, dynamic> json) {
    final rawFields = json['fields'] as List<dynamic>? ?? const [];
    return CatalogSpecTemplate(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      schemaVersion: (json['schemaVersion'] as num?)?.toInt() ?? 1,
      fields: rawFields
          .whereType<Map<String, dynamic>>()
          .map(CatalogSpecField.fromJson)
          .toList(),
    );
  }
}

class CatalogCategoryDetail {
  const CatalogCategoryDetail({
    required this.id,
    required this.slug,
    required this.canonicalSlug,
    required this.name,
    this.resolvedSpecTemplate,
    this.inheritedFromCategorySlug,
    required this.brands,
  });

  final String id;
  final String slug;
  final String canonicalSlug;
  final String name;
  final CatalogSpecTemplate? resolvedSpecTemplate;
  final String? inheritedFromCategorySlug;
  final List<CatalogBrandItem> brands;

  factory CatalogCategoryDetail.fromJson(Map<String, dynamic> json) {
    final rawTemplate = json['resolvedSpecTemplate'] as Map<String, dynamic>?;
    final rawBrands = json['brands'] as List<dynamic>? ?? const [];
    return CatalogCategoryDetail(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      canonicalSlug: (json['canonicalSlug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      resolvedSpecTemplate:
          rawTemplate == null ? null : CatalogSpecTemplate.fromJson(rawTemplate),
      inheritedFromCategorySlug: json['inheritedFromCategorySlug'] as String?,
      brands: rawBrands
          .whereType<Map<String, dynamic>>()
          .map(CatalogBrandItem.fromJson)
          .toList(),
    );
  }
}

class ProductMediaModel {
  const ProductMediaModel({
    required this.objectKey,
    required this.url,
    this.alt,
    required this.sortOrder,
    required this.primary,
  });

  final String objectKey;
  final String url;
  final String? alt;
  final int sortOrder;
  final bool primary;
}

class VariantOptionModel {
  const VariantOptionModel({required this.name, required this.value});
  final String name;
  final String value;

  factory VariantOptionModel.fromJson(Map<String, dynamic> json) {
    return VariantOptionModel(
      name: (json['name'] as String?) ?? '',
      value: (json['value'] as String?) ?? '',
    );
  }
}

class ProductVariantModel {
  const ProductVariantModel({
    required this.id,
    required this.sku,
    this.label,
    required this.options,
    required this.price,
    this.compareAtPrice,
    this.discountPercent,
    required this.stockQuantity,
    required this.inStock,
    required this.defaultVariant,
    required this.imageKeys,
  });

  final String id;
  final String sku;
  final String? label;
  final List<VariantOptionModel> options;
  final double price;
  final double? compareAtPrice;
  final int? discountPercent;
  final int stockQuantity;
  final bool inStock;
  final bool defaultVariant;
  final List<String> imageKeys;

  factory ProductVariantModel.fromJson(Map<String, dynamic> json) {
    final rawOptions = json['options'] as List<dynamic>? ?? const [];
    final rawImgKeys = json['imageKeys'] as List<dynamic>? ?? const [];
    return ProductVariantModel(
      id: (json['id'] as String?) ?? '',
      sku: (json['sku'] as String?) ?? '',
      label: json['label'] as String?,
      options: rawOptions
          .whereType<Map<String, dynamic>>()
          .map(VariantOptionModel.fromJson)
          .toList(),
      price: (json['price'] as num?)?.toDouble() ?? 0.0,
      compareAtPrice: (json['compareAtPrice'] as num?)?.toDouble(),
      discountPercent: (json['discountPercent'] as num?)?.toInt(),
      stockQuantity: (json['stockQuantity'] as num?)?.toInt() ?? 0,
      inStock: json['inStock'] as bool? ?? false,
      defaultVariant: json['defaultVariant'] as bool? ?? false,
      imageKeys: rawImgKeys.map((e) => e.toString()).toList(),
    );
  }
}

class ProductSpecEntryModel {
  const ProductSpecEntryModel({
    required this.key,
    required this.label,
    required this.displayValue,
    this.unit,
  });

  final String key;
  final String label;
  final String displayValue;
  final String? unit;

  factory ProductSpecEntryModel.fromJson(Map<String, dynamic> json) {
    return ProductSpecEntryModel(
      key: (json['key'] as String?) ?? '',
      label: (json['label'] as String?) ?? '',
      displayValue: (json['displayValue'] as String?) ?? '',
      unit: json['unit'] as String?,
    );
  }
}

class ProductSpecGroupModel {
  const ProductSpecGroupModel({required this.groupName, required this.items});
  final String groupName;
  final List<ProductSpecEntryModel> items;

  factory ProductSpecGroupModel.fromJson(Map<String, dynamic> json) {
    final rawItems = json['items'] as List<dynamic>? ?? const [];
    return ProductSpecGroupModel(
      groupName: (json['groupName'] as String?) ?? '',
      items: rawItems
          .whereType<Map<String, dynamic>>()
          .map(ProductSpecEntryModel.fromJson)
          .toList(),
    );
  }
}

class ProductKeyFeatureGroupModel {
  const ProductKeyFeatureGroupModel({
    required this.title,
    required this.bullets,
  });

  final String title;
  final List<String> bullets;

  factory ProductKeyFeatureGroupModel.fromJson(Map<String, dynamic> json) {
    final rawBullets = json['bullets'] as List<dynamic>? ?? const [];
    return ProductKeyFeatureGroupModel(
      title: (json['title'] as String?) ?? '',
      bullets: rawBullets
          .map((e) => e?.toString().trim() ?? '')
          .where((e) => e.isNotEmpty)
          .toList(),
    );
  }
}

class ProductWarrantyModel {
  const ProductWarrantyModel({
    required this.durationMonths,
    required this.type,
    required this.provider,
    this.notes,
  });

  final int durationMonths;
  final String type;
  final String provider;
  final String? notes;

  factory ProductWarrantyModel.fromJson(Map<String, dynamic> json) {
    return ProductWarrantyModel(
      durationMonths: (json['durationMonths'] as num?)?.toInt() ?? 12,
      type: (json['type'] as String?) ?? 'MANUFACTURER',
      provider: (json['provider'] as String?) ?? '',
      notes: json['notes'] as String?,
    );
  }
}

class RatingSummaryModel {
  const RatingSummaryModel({
    required this.averageRating,
    required this.reviewCount,
    required this.verifiedReviewCount,
    required this.distribution,
  });

  final double averageRating;
  final int reviewCount;
  final int verifiedReviewCount;
  final Map<int, int> distribution;

  factory RatingSummaryModel.fromJson(Map<String, dynamic> json) {
    final rawDist = json['distribution'] as Map<String, dynamic>? ?? const {};
    final dist = <int, int>{};
    for (final entry in rawDist.entries) {
      final k = int.tryParse(entry.key);
      if (k != null) {
        dist[k] = (entry.value as num?)?.toInt() ?? 0;
      }
    }
    return RatingSummaryModel(
      averageRating: (json['averageRating'] as num?)?.toDouble() ?? 0.0,
      reviewCount: (json['reviewCount'] as num?)?.toInt() ?? 0,
      verifiedReviewCount: (json['verifiedReviewCount'] as num?)?.toInt() ?? 0,
      distribution: dist,
    );
  }
}

class ProductDetailModel {
  const ProductDetailModel({
    required this.id,
    required this.canonicalSlug,
    required this.name,
    this.shortDescription,
    this.description,
    this.modelNumber,
    required this.brandName,
    required this.categorySlug,
    required this.gallery,
    required this.variants,
    this.defaultSelectedVariantId,
    required this.specGroups,
    this.keyFeatures = const [],
    this.warranty,
    required this.ratingSummary,
  });

  final String id;
  final String canonicalSlug;
  final String name;
  final String? shortDescription;
  final String? description;
  final String? modelNumber;
  final String brandName;
  final String categorySlug;
  final List<ProductMediaModel> gallery;
  final List<ProductVariantModel> variants;
  final String? defaultSelectedVariantId;
  final List<ProductSpecGroupModel> specGroups;
  final List<ProductKeyFeatureGroupModel> keyFeatures;
  final ProductWarrantyModel? warranty;
  final RatingSummaryModel ratingSummary;
}

class ProductReviewModel {
  const ProductReviewModel({
    required this.id,
    required this.productId,
    required this.authorName,
    required this.rating,
    required this.title,
    required this.comment,
    required this.verifiedPurchase,
    required this.ownReview,
    required this.createdAt,
  });

  final String id;
  final String productId;
  final String authorName;
  final int rating;
  final String title;
  final String comment;
  final bool verifiedPurchase;
  final bool ownReview;
  final String createdAt;

  factory ProductReviewModel.fromJson(Map<String, dynamic> json) {
    return ProductReviewModel(
      id: (json['id'] as String?) ?? '',
      productId: (json['productId'] as String?) ?? '',
      authorName: (json['authorName'] as String?) ?? 'Zyntro Customer',
      rating: (json['rating'] as num?)?.toInt() ?? 5,
      title: (json['title'] as String?) ?? '',
      comment: (json['comment'] as String?) ?? '',
      verifiedPurchase: json['verifiedPurchase'] as bool? ?? false,
      ownReview: json['ownReview'] as bool? ?? false,
      createdAt: (json['createdAt'] as String?) ?? '',
    );
  }
}

class ProductReviewsPageModel {
  const ProductReviewsPageModel({
    required this.summary,
    required this.items,
    required this.totalItems,
    required this.totalPages,
    this.myReview,
  });

  final RatingSummaryModel summary;
  final List<ProductReviewModel> items;
  final int totalItems;
  final int totalPages;
  final ProductReviewModel? myReview;
}

String _formatQueryNumber(double value) {
  if (value == value.roundToDouble()) {
    return value.round().toString();
  }
  return value.toString();
}

String _capSearchQuery(String raw) {
  final trimmed = raw.trim();
  if (trimmed.length <= 100) return trimmed;
  return trimmed.substring(0, 100);
}

class SearchFilterParams {
  const SearchFilterParams({
    this.query,
    this.category,
    this.brands = const [],
    this.minPrice,
    this.maxPrice,
    this.inStock = false,
    this.discounted = false,
    this.minRating,
    this.specValues = const {},
    this.specMin = const {},
    this.specMax = const {},
    this.sort,
    this.locale = 'en',
    this.page = 0,
    this.size = 12,
  });

  final String? query;
  final String? category;
  final List<String> brands;
  final double? minPrice;
  final double? maxPrice;
  final bool inStock;
  final bool discounted;
  final double? minRating;
  final Map<String, List<String>> specValues;
  final Map<String, double> specMin;
  final Map<String, double> specMax;
  final String? sort;
  final String locale;
  final int page;
  final int size;

  String get effectiveSort {
    final explicit = sort?.trim();
    if (explicit != null && explicit.isNotEmpty) {
      return explicit;
    }
    return (query != null && query!.trim().isNotEmpty) ? 'relevance' : 'featured';
  }

  int get activeFilterCount => countActiveFilters();

  int countActiveFilters({bool includeCategory = false}) {
    var count = 0;
    if (includeCategory && category != null && category!.trim().isNotEmpty && category!.trim() != 'all') {
      count++;
    }
    final uniqueBrands = brands.map((b) => b.trim()).where((b) => b.isNotEmpty).toSet();
    count += uniqueBrands.length;
    if (minPrice != null || maxPrice != null) {
      count++;
    }
    if (inStock) count++;
    if (discounted) count++;
    if (minRating != null && minRating! > 0) count++;
    for (final entry in specValues.entries) {
      if (entry.key.trim().isEmpty) continue;
      final uniqueVals = entry.value.map((v) => v.trim()).where((v) => v.isNotEmpty).toSet();
      count += uniqueVals.length;
    }
    final rangeKeys = <String>{...specMin.keys, ...specMax.keys};
    count += rangeKeys.length;
    return count;
  }

  Map<String, List<String>> toQueryParameters() {
    final params = <String, List<String>>{};

    final q = query == null ? '' : _capSearchQuery(query!);
    if (q.isNotEmpty) {
      params['q'] = [q];
    }

    final cat = category?.trim();
    if (cat != null && cat.isNotEmpty && cat != 'all') {
      params['category'] = [cat];
    }

    final cleanBrands = <String>[];
    for (final b in brands) {
      final trimmed = b.trim();
      if (trimmed.isNotEmpty && !cleanBrands.contains(trimmed)) {
        cleanBrands.add(trimmed);
      }
      if (cleanBrands.length >= 20) break;
    }
    if (cleanBrands.isNotEmpty) {
      params['brand'] = cleanBrands;
    }

    if (minPrice != null && minPrice! >= 0) {
      params['minPrice'] = [_formatQueryNumber(minPrice!)];
    }
    if (maxPrice != null && maxPrice! >= 0) {
      params['maxPrice'] = [_formatQueryNumber(maxPrice!)];
    }
    if (inStock) {
      params['inStock'] = ['true'];
    }
    if (discounted) {
      params['discounted'] = ['true'];
    }
    if (minRating != null && minRating! > 0) {
      params['minRating'] = [_formatQueryNumber(minRating!)];
    }

    for (final entry in specValues.entries) {
      final key = entry.key.trim();
      if (key.isEmpty) continue;
      final cleanValues = <String>[];
      for (final val in entry.value) {
        final trimmed = val.trim();
        if (trimmed.isNotEmpty && !cleanValues.contains(trimmed)) {
          cleanValues.add(trimmed);
        }
      }
      if (cleanValues.isNotEmpty) {
        params['spec.$key'] = cleanValues;
      }
    }

    for (final entry in specMin.entries) {
      final key = entry.key.trim();
      if (key.isNotEmpty) {
        params['specMin.$key'] = [_formatQueryNumber(entry.value)];
      }
    }

    for (final entry in specMax.entries) {
      final key = entry.key.trim();
      if (key.isNotEmpty) {
        params['specMax.$key'] = [_formatQueryNumber(entry.value)];
      }
    }

    params['sort'] = [effectiveSort];
    params['locale'] = [locale];
    params['page'] = ['$page'];
    params['size'] = ['$size'];
    return params;
  }

  SearchFilterParams copyWith({
    String? query,
    bool clearQuery = false,
    String? category,
    bool clearCategory = false,
    List<String>? brands,
    double? minPrice,
    bool clearMinPrice = false,
    double? maxPrice,
    bool clearMaxPrice = false,
    bool? inStock,
    bool? discounted,
    double? minRating,
    bool clearMinRating = false,
    Map<String, List<String>>? specValues,
    Map<String, double>? specMin,
    Map<String, double>? specMax,
    String? sort,
    bool clearSort = false,
    String? locale,
    int? page,
    int? size,
  }) {
    return SearchFilterParams(
      query: clearQuery ? null : (query ?? this.query),
      category: clearCategory ? null : (category ?? this.category),
      brands: brands ?? this.brands,
      minPrice: clearMinPrice ? null : (minPrice ?? this.minPrice),
      maxPrice: clearMaxPrice ? null : (maxPrice ?? this.maxPrice),
      inStock: inStock ?? this.inStock,
      discounted: discounted ?? this.discounted,
      minRating: clearMinRating ? null : (minRating ?? this.minRating),
      specValues: specValues ?? this.specValues,
      specMin: specMin ?? this.specMin,
      specMax: specMax ?? this.specMax,
      sort: clearSort ? null : (sort ?? this.sort),
      locale: locale ?? this.locale,
      page: page ?? this.page,
      size: size ?? this.size,
    );
  }

  SearchFilterParams clearFilters({
    bool keepQuery = true,
    bool keepCategory = true,
    bool keepSort = false,
  }) {
    return SearchFilterParams(
      query: keepQuery ? query : null,
      category: keepCategory ? category : null,
      sort: keepSort ? sort : null,
      locale: locale,
      page: 0,
      size: size,
    );
  }

  SearchFilterParams withCategory(String? nextCategory, {bool resetPage = true}) {
    final trimmedNext = nextCategory?.trim();
    final normalizedNext =
        (trimmedNext == null || trimmedNext.isEmpty || trimmedNext == 'all')
            ? null
            : trimmedNext;
    final trimmedCurrent = category?.trim();
    final normalizedCurrent =
        (trimmedCurrent == null || trimmedCurrent.isEmpty || trimmedCurrent == 'all')
            ? null
            : trimmedCurrent;
    final categoryChanged = normalizedNext != normalizedCurrent;
    return SearchFilterParams(
      query: query,
      category: normalizedNext,
      brands: brands,
      minPrice: minPrice,
      maxPrice: maxPrice,
      inStock: inStock,
      discounted: discounted,
      minRating: minRating,
      specValues: categoryChanged ? const {} : specValues,
      specMin: categoryChanged ? const {} : specMin,
      specMax: categoryChanged ? const {} : specMax,
      sort: sort,
      locale: locale,
      page: resetPage ? 0 : page,
      size: size,
    );
  }
}

class FacetOptionModel {
  const FacetOptionModel({
    required this.value,
    required this.label,
    required this.count,
    this.selected = false,
    this.level,
  });

  final String value;
  final String label;
  final int count;
  final bool selected;
  final int? level;

  factory FacetOptionModel.fromJson(Map<String, dynamic> json) {
    return FacetOptionModel(
      value: (json['value'] as String?) ?? '',
      label: (json['label'] as String?) ?? (json['value'] as String?) ?? '',
      count: (json['count'] as num?)?.toInt() ?? 0,
      selected: json['selected'] as bool? ?? false,
      level: (json['level'] as num?)?.toInt(),
    );
  }
}

class PriceRangeFacetModel {
  const PriceRangeFacetModel({
    this.min,
    this.max,
    this.selectedMin,
    this.selectedMax,
  });

  final double? min;
  final double? max;
  final double? selectedMin;
  final double? selectedMax;

  factory PriceRangeFacetModel.fromJson(Map<String, dynamic> json) {
    return PriceRangeFacetModel(
      min: (json['min'] as num?)?.toDouble(),
      max: (json['max'] as num?)?.toDouble(),
      selectedMin: (json['selectedMin'] as num?)?.toDouble(),
      selectedMax: (json['selectedMax'] as num?)?.toDouble(),
    );
  }
}

class SpecFacetModel {
  const SpecFacetModel({
    required this.key,
    required this.label,
    this.group = '',
    required this.dataType,
    this.unit,
    this.options = const [],
    this.minValue,
    this.maxValue,
    this.selectedValues = const [],
    this.selectedMin,
    this.selectedMax,
  });

  final String key;
  final String label;
  final String group;
  final String dataType;
  final String? unit;
  final List<FacetOptionModel> options;
  final double? minValue;
  final double? maxValue;
  final List<String> selectedValues;
  final double? selectedMin;
  final double? selectedMax;

  factory SpecFacetModel.fromJson(Map<String, dynamic> json) {
    final rawOptions = json['options'] as List<dynamic>? ?? const [];
    final rawSelected = json['selectedValues'] as List<dynamic>? ?? const [];
    return SpecFacetModel(
      key: (json['key'] as String?) ?? '',
      label: (json['label'] as String?) ?? (json['key'] as String?) ?? '',
      group: (json['group'] as String?) ?? '',
      dataType: (json['dataType'] as String?) ?? 'TEXT',
      unit: json['unit'] as String?,
      options: rawOptions
          .whereType<Map<String, dynamic>>()
          .map(FacetOptionModel.fromJson)
          .toList(),
      minValue: (json['minValue'] as num?)?.toDouble(),
      maxValue: (json['maxValue'] as num?)?.toDouble(),
      selectedValues: rawSelected.map((e) => e.toString()).toList(),
      selectedMin: (json['selectedMin'] as num?)?.toDouble(),
      selectedMax: (json['selectedMax'] as num?)?.toDouble(),
    );
  }
}

class SearchCategoryContextModel {
  const SearchCategoryContextModel({
    required this.slug,
    required this.name,
    this.parentSlug,
    this.specTemplateName,
    this.inheritedFromCategorySlug,
    this.hasMixedChildTemplates = false,
  });

  final String slug;
  final String name;
  final String? parentSlug;
  final String? specTemplateName;
  final String? inheritedFromCategorySlug;
  final bool hasMixedChildTemplates;

  factory SearchCategoryContextModel.fromJson(Map<String, dynamic> json) {
    return SearchCategoryContextModel(
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      parentSlug: json['parentSlug'] as String?,
      specTemplateName: json['specTemplateName'] as String?,
      inheritedFromCategorySlug: json['inheritedFromCategorySlug'] as String?,
      hasMixedChildTemplates: json['hasMixedChildTemplates'] as bool? ?? false,
    );
  }
}

class SearchFacetsModel {
  const SearchFacetsModel({
    this.categories = const [],
    this.brands = const [],
    this.priceRange = const PriceRangeFacetModel(),
    this.inStockCount = 0,
    this.discountedCount = 0,
    this.specs = const [],
  });

  final List<FacetOptionModel> categories;
  final List<FacetOptionModel> brands;
  final PriceRangeFacetModel priceRange;
  final int inStockCount;
  final int discountedCount;
  final List<SpecFacetModel> specs;

  factory SearchFacetsModel.fromJson(Map<String, dynamic> json) {
    final rawCategories = json['categories'] as List<dynamic>? ?? const [];
    final rawBrands = json['brands'] as List<dynamic>? ?? const [];
    final rawPriceRange = json['priceRange'] as Map<String, dynamic>?;
    final rawSpecs = json['specs'] as List<dynamic>? ?? const [];
    return SearchFacetsModel(
      categories: rawCategories
          .whereType<Map<String, dynamic>>()
          .map(FacetOptionModel.fromJson)
          .toList(),
      brands: rawBrands
          .whereType<Map<String, dynamic>>()
          .map(FacetOptionModel.fromJson)
          .toList(),
      priceRange: rawPriceRange == null
          ? const PriceRangeFacetModel()
          : PriceRangeFacetModel.fromJson(rawPriceRange),
      inStockCount: (json['inStockCount'] as num?)?.toInt() ?? 0,
      discountedCount: (json['discountedCount'] as num?)?.toInt() ?? 0,
      specs: rawSpecs
          .whereType<Map<String, dynamic>>()
          .map(SpecFacetModel.fromJson)
          .toList(),
    );
  }
}

class SearchResultModel {
  const SearchResultModel({
    required this.items,
    required this.page,
    required this.size,
    required this.totalItems,
    required this.totalPages,
    required this.hasNext,
    required this.hasPrevious,
    this.query = '',
    this.sort = 'featured',
    this.searchTimeMs = 0,
    this.fallbackUsed = false,
    this.resolvedCategory,
    this.facets = const SearchFacetsModel(),
  });

  final List<ProductModel> items;
  final int page;
  final int size;
  final int totalItems;
  final int totalPages;
  final bool hasNext;
  final bool hasPrevious;
  final String query;
  final String sort;
  final int searchTimeMs;
  final bool fallbackUsed;
  final SearchCategoryContextModel? resolvedCategory;
  final SearchFacetsModel facets;
}

class ProductSuggestModel {
  const ProductSuggestModel({
    required this.id,
    required this.slug,
    required this.name,
    required this.brandName,
    required this.categoryName,
    this.primaryImageUrl,
    required this.minPrice,
    this.discountPercent,
    required this.inStock,
  });

  final String id;
  final String slug;
  final String name;
  final String brandName;
  final String categoryName;
  final String? primaryImageUrl;
  final double minPrice;
  final int? discountPercent;
  final bool inStock;

  factory ProductSuggestModel.fromJson(
    Map<String, dynamic> json, {
    String? Function(String?)? resolveUrl,
  }) {
    final rawImg = json['primaryImageUrl'] as String?;
    return ProductSuggestModel(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      brandName: (json['brandName'] as String?) ?? '',
      categoryName: (json['categoryName'] as String?) ?? '',
      primaryImageUrl: resolveUrl != null ? resolveUrl(rawImg) : rawImg,
      minPrice: (json['minPrice'] as num?)?.toDouble() ?? 0.0,
      discountPercent: (json['discountPercent'] as num?)?.toInt(),
      inStock: json['inStock'] as bool? ?? true,
    );
  }
}

class SimpleSuggestRef {
  const SimpleSuggestRef({
    required this.slug,
    required this.name,
    required this.productCount,
  });

  final String slug;
  final String name;
  final int productCount;

  factory SimpleSuggestRef.fromJson(Map<String, dynamic> json) {
    return SimpleSuggestRef(
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      productCount: (json['productCount'] as num?)?.toInt() ?? 0,
    );
  }
}

class SearchSuggestResultModel {
  const SearchSuggestResultModel({
    required this.query,
    this.products = const [],
    this.categories = const [],
    this.brands = const [],
    this.fallbackUsed = false,
  });

  final String query;
  final List<ProductSuggestModel> products;
  final List<SimpleSuggestRef> categories;
  final List<SimpleSuggestRef> brands;
  final bool fallbackUsed;
}

class CategoryTreeNodeModel {
  const CategoryTreeNodeModel({
    required this.slug,
    required this.name,
    this.specTemplateId,
    this.children = const [],
  });

  final String slug;
  final String name;
  final String? specTemplateId;
  final List<CategoryTreeNodeModel> children;

  factory CategoryTreeNodeModel.fromJson(Map<String, dynamic> json) {
    final rawChildren = json['children'] as List<dynamic>? ?? const [];
    return CategoryTreeNodeModel(
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      specTemplateId: json['specTemplateId'] as String?,
      children: rawChildren
          .whereType<Map<String, dynamic>>()
          .map(CategoryTreeNodeModel.fromJson)
          .toList(),
    );
  }
}

class ComparedProductModel {
  const ComparedProductModel({
    required this.id,
    required this.slug,
    required this.name,
    required this.brandName,
    required this.categoryName,
    required this.categorySlug,
    this.specTemplateId,
    this.modelNumber,
    this.primaryImageUrl,
    required this.minPrice,
    required this.maxPrice,
    this.compareAtPrice,
    this.discountPercent,
    required this.inStock,
    required this.averageRating,
    required this.reviewCount,
    this.warrantySummary,
    this.variantOptionsSummary = const {},
  });

  final String id;
  final String slug;
  final String name;
  final String brandName;
  final String categoryName;
  final String categorySlug;
  final String? specTemplateId;
  final String? modelNumber;
  final String? primaryImageUrl;
  final num minPrice;
  final num maxPrice;
  final num? compareAtPrice;
  final int? discountPercent;
  final bool inStock;
  final double averageRating;
  final int reviewCount;
  final String? warrantySummary;
  final Map<String, List<String>> variantOptionsSummary;
}

class ComparisonSpecValueModel {
  const ComparisonSpecValueModel({
    required this.display,
    this.raw,
    required this.missing,
  });

  final String display;
  final Object? raw;
  final bool missing;
}

class ComparisonSpecRowModel {
  const ComparisonSpecRowModel({
    required this.key,
    required this.label,
    this.unit,
    required this.dataType,
    required this.hasDifference,
    required this.values,
  });

  final String key;
  final String label;
  final String? unit;
  final String dataType;
  final bool hasDifference;
  final List<ComparisonSpecValueModel> values;
}

class ComparisonSpecGroupModel {
  const ComparisonSpecGroupModel({
    required this.groupLabel,
    required this.rows,
  });

  final String groupLabel;
  final List<ComparisonSpecRowModel> rows;
}

class ProductComparisonModel {
  const ProductComparisonModel({
    required this.products,
    required this.specGroups,
    required this.categoryMismatchWarning,
    required this.droppedSlugs,
    required this.resolvedRedirects,
  });

  final List<ComparedProductModel> products;
  final List<ComparisonSpecGroupModel> specGroups;
  final bool categoryMismatchWarning;
  final List<String> droppedSlugs;
  final Map<String, String> resolvedRedirects;
}

class UserAddressModel {
  const UserAddressModel({
    required this.id,
    required this.label,
    this.recipientName,
    this.phone,
    required this.governorate,
    this.governorateCode,
    this.zoneId,
    required this.city,
    this.area,
    this.streetAddress,
    required this.isDefault,
  });

  final String id;
  final String label;
  final String? recipientName;
  final String? phone;
  final String governorate;
  final String? governorateCode;
  final String? zoneId;
  final String city;
  final String? area;
  final String? streetAddress;
  final bool isDefault;

  factory UserAddressModel.fromJson(Map<String, dynamic> j) => UserAddressModel(
        id: (j['id'] as String?) ?? '',
        label: (j['label'] as String?) ?? '',
        recipientName: j['recipientName'] as String?,
        phone: j['phone'] as String?,
        governorate: (j['governorate'] as String?) ?? '',
        governorateCode: j['governorateCode'] as String?,
        zoneId: j['zoneId'] as String?,
        city: (j['city'] as String?) ?? '',
        area: j['area'] as String?,
        streetAddress: j['streetAddress'] as String?,
        isDefault: j['isDefault'] as bool? ?? false,
      );
}

class DeliveryZoneModel {
  const DeliveryZoneModel({
    required this.id,
    required this.governorateId,
    required this.governorateCode,
    required this.governorateName,
    required this.code,
    required this.name,
    required this.baseShippingFee,
    required this.heavyApplianceSurcharge,
    this.freeShippingThreshold,
    required this.minEtaDays,
    required this.maxEtaDays,
    required this.heavyExtraDays,
    required this.codSupported,
    required this.homeDeliverySupported,
    required this.heavyDeliverySupported,
  });

  final String id;
  final String governorateId;
  final String governorateCode;
  final String governorateName;
  final String code;
  final String name;
  final num baseShippingFee;
  final num heavyApplianceSurcharge;
  final num? freeShippingThreshold;
  final int minEtaDays;
  final int maxEtaDays;
  final int heavyExtraDays;
  final bool codSupported;
  final bool homeDeliverySupported;
  final bool heavyDeliverySupported;

  factory DeliveryZoneModel.fromJson(Map<String, dynamic> json) {
    return DeliveryZoneModel(
      id: (json['id'] as String?) ?? '',
      governorateId: (json['governorateId'] as String?) ?? '',
      governorateCode: (json['governorateCode'] as String?) ?? '',
      governorateName: (json['governorateName'] as String?) ?? '',
      code: (json['code'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      baseShippingFee: (json['baseShippingFee'] as num?) ?? 0,
      heavyApplianceSurcharge: (json['heavyApplianceSurcharge'] as num?) ?? 0,
      freeShippingThreshold: json['freeShippingThreshold'] as num?,
      minEtaDays: (json['minEtaDays'] as num?)?.toInt() ?? 1,
      maxEtaDays: (json['maxEtaDays'] as num?)?.toInt() ?? 2,
      heavyExtraDays: (json['heavyExtraDays'] as num?)?.toInt() ?? 1,
      codSupported: json['codSupported'] as bool? ?? true,
      homeDeliverySupported: json['homeDeliverySupported'] as bool? ?? true,
      heavyDeliverySupported: json['heavyDeliverySupported'] as bool? ?? true,
    );
  }
}

class GovernorateZonesModel {
  const GovernorateZonesModel({
    required this.id,
    required this.code,
    required this.name,
    required this.region,
    required this.zones,
  });

  final String id;
  final String code;
  final String name;
  final String region;
  final List<DeliveryZoneModel> zones;

  factory GovernorateZonesModel.fromJson(Map<String, dynamic> json) {
    final rawZones = json['zones'] as List<dynamic>? ?? const [];
    return GovernorateZonesModel(
      id: (json['id'] as String?) ?? '',
      code: (json['code'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      region: (json['region'] as String?) ?? '',
      zones: rawZones
          .whereType<Map<String, dynamic>>()
          .map(DeliveryZoneModel.fromJson)
          .toList(),
    );
  }
}

class DeliveryZonesResponseModel {
  const DeliveryZonesResponseModel({
    this.defaultZoneId,
    this.defaultGovernorateCode,
    required this.governorates,
  });

  final String? defaultZoneId;
  final String? defaultGovernorateCode;
  final List<GovernorateZonesModel> governorates;

  DeliveryZoneModel? resolveDefaultZone({
    String? preferredZoneId,
    String? preferredZoneCode,
  }) {
    if (preferredZoneId != null && preferredZoneId.isNotEmpty) {
      for (final g in governorates) {
        for (final z in g.zones) {
          if (z.id == preferredZoneId) return z;
        }
      }
    }
    if (preferredZoneCode != null && preferredZoneCode.isNotEmpty) {
      for (final g in governorates) {
        for (final z in g.zones) {
          if (z.code == preferredZoneCode) return z;
        }
      }
    }
    if (defaultZoneId != null && defaultZoneId!.isNotEmpty) {
      for (final g in governorates) {
        for (final z in g.zones) {
          if (z.id == defaultZoneId) return z;
        }
      }
    }
    for (final g in governorates) {
      if (g.zones.isNotEmpty) return g.zones.first;
    }
    return null;
  }
}

class ReturnFaqModel {
  const ReturnFaqModel({
    required this.question,
    required this.answer,
  });

  final String question;
  final String answer;
}

class ReturnPolicyModel {
  const ReturnPolicyModel({
    required this.standardReturnDays,
    required this.defectiveExchangeDays,
    required this.headline,
    required this.summary,
    this.heavyApplianceNote,
    required this.faqs,
  });

  final int standardReturnDays;
  final int defectiveExchangeDays;
  final String headline;
  final String summary;
  final String? heavyApplianceNote;
  final List<ReturnFaqModel> faqs;
}

class DeliveryEstimateModel {
  const DeliveryEstimateModel({
    required this.zone,
    required this.productSlug,
    required this.sku,
    required this.quantity,
    required this.itemSubtotal,
    required this.inStock,
    required this.heavyAppliance,
    required this.deliveryAvailable,
    this.unavailableReason,
    this.shippingFee,
    required this.baseShippingFee,
    required this.heavyApplianceSurcharge,
    required this.freeShipping,
    this.freeShippingThreshold,
    this.amountForFreeShipping,
    required this.codSupported,
    this.estimatedWindowText,
    required this.cutoffTimeCairo,
    required this.ordersBeforeCutoff,
    this.handlingNote,
    required this.returnPolicy,
  });

  final DeliveryZoneModel zone;
  final String productSlug;
  final String sku;
  final int quantity;
  final num itemSubtotal;
  final bool inStock;
  final bool heavyAppliance;
  final bool deliveryAvailable;
  final String? unavailableReason;
  final num? shippingFee;
  final num baseShippingFee;
  final num heavyApplianceSurcharge;
  final bool freeShipping;
  final num? freeShippingThreshold;
  final num? amountForFreeShipping;
  final bool codSupported;
  final String? estimatedWindowText;
  final String cutoffTimeCairo;
  final bool ordersBeforeCutoff;
  final String? handlingNote;
  final ReturnPolicyModel returnPolicy;
}

class PickupStoreModel {
  const PickupStoreModel({
    required this.id,
    required this.code,
    required this.name,
    required this.governorateCode,
    required this.governorateName,
    this.zoneId,
    required this.address,
    required this.phone,
    required this.workingHours,
    this.distanceKm,
    required this.pickupStatus,
    required this.pickupLabel,
    required this.pickupFee,
    required this.heavyPickupSupported,
  });

  final String id;
  final String code;
  final String name;
  final String governorateCode;
  final String governorateName;
  final String? zoneId;
  final String address;
  final String phone;
  final String workingHours;
  final double? distanceKm;
  final String pickupStatus;
  final String pickupLabel;
  final num pickupFee;
  final bool heavyPickupSupported;
}

class PickupStoresResponseModel {
  const PickupStoresResponseModel({
    required this.productSlug,
    required this.sku,
    required this.heavyAppliance,
    required this.readyStoreCount,
    required this.totalStoreCount,
    required this.stores,
  });

  final String productSlug;
  final String sku;
  final bool heavyAppliance;
  final int readyStoreCount;
  final int totalStoreCount;
  final List<PickupStoreModel> stores;
}

class ApiException implements Exception {
  ApiException(this.errorCode, this.message, {this.statusCode});
  final String errorCode;
  final String message;
  final int? statusCode;

  @override
  String toString() => message;
}

const bool kZyntroDemoMode = bool.fromEnvironment('DEMO_MODE', defaultValue: false);

String _resolveDefaultBaseUrl() {
  const envUrl = String.fromEnvironment('API_BASE_URL');
  if (envUrl.isNotEmpty) {
    return envUrl;
  }
  if (!kIsWeb && defaultTargetPlatform == TargetPlatform.android) {
    return 'http://10.0.2.2:8080';
  }
  return 'http://localhost:8080';
}

class ZyntroApiClient {
  ZyntroApiClient({
    String? baseUrl,
    http.Client? client,
  })  : baseUrl = baseUrl ?? _resolveDefaultBaseUrl(),
        _client = client ?? http.Client() {
    if (kReleaseMode && !this.baseUrl.startsWith('https://')) {
      throw StateError('Release builds must use an HTTPS API_BASE_URL');
    }
  }

  final String baseUrl;
  final http.Client _client;
  Future<UserSession?>? _refreshInFlight;

  String? resolveMediaUrl(String? rawUrl) {
    if (rawUrl == null || rawUrl.trim().isEmpty) {
      return null;
    }
    final parsed = Uri.tryParse(rawUrl.trim());
    if (parsed == null || !parsed.hasScheme || parsed.host.isEmpty) {
      return null;
    }
    final scheme = parsed.scheme.toLowerCase();
    if (scheme != 'http' && scheme != 'https') {
      return null;
    }
    final baseUri = Uri.tryParse(baseUrl);
    if (baseUri != null &&
        baseUri.host.isNotEmpty &&
        (parsed.host == 'localhost' || parsed.host == '127.0.0.1') &&
        (baseUri.host != parsed.host ||
            (baseUri.scheme.isNotEmpty && baseUri.scheme.toLowerCase() != scheme))) {
      final rewritten = parsed.replace(
        scheme: baseUri.scheme.isNotEmpty ? baseUri.scheme : scheme,
        host: baseUri.host,
      );
      if (kReleaseMode && rewritten.scheme.toLowerCase() != 'https') {
        return null;
      }
      return rewritten.toString();
    }
    if (kReleaseMode && scheme != 'https') {
      return null;
    }
    return parsed.toString();
  }

  Future<Map<String, dynamic>> _sendWithBody(
    String method,
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) async {
    if (kZyntroDemoMode) {
      throw ApiException('DEMO_MODE', 'Running in offline demo mode.');
    }
    final uri = Uri.parse('$baseUrl$path');
    final headers = {
      'Content-Type': 'application/json',
      if (token != null) 'Authorization': 'Bearer $token',
    };
    final encoded = jsonEncode(body);
    final http.Response response;
    try {
      if (method == 'PUT') {
        response = await _client
            .put(uri, headers: headers, body: encoded)
            .timeout(const Duration(seconds: 15));
      } else {
        response = await _client
            .post(uri, headers: headers, body: encoded)
            .timeout(const Duration(seconds: 15));
      }
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }
    return _decodeEnvelope(response);
  }

  Future<Map<String, dynamic>> sendCommerceRequest(
    String method,
    String path, {
    Map<String, dynamic>? body,
    String? token,
    Map<String, String>? extraHeaders,
  }) async {
    if (kZyntroDemoMode) {
      throw ApiException('DEMO_MODE', 'Running in offline demo mode.');
    }
    final uri = Uri.parse('$baseUrl$path');
    final headers = <String, String>{
      if (body != null) 'Content-Type': 'application/json',
      'Authorization': ?(token != null ? 'Bearer $token' : null),
      ...?extraHeaders,
    };
    final encoded = body != null ? jsonEncode(body) : null;
    final http.Response response;
    try {
      switch (method.toUpperCase()) {
        case 'POST':
          response = await _client
              .post(uri, headers: headers, body: encoded)
              .timeout(const Duration(seconds: 15));
          break;
        case 'PUT':
          response = await _client
              .put(uri, headers: headers, body: encoded)
              .timeout(const Duration(seconds: 15));
          break;
        case 'PATCH':
          response = await _client
              .patch(uri, headers: headers, body: encoded)
              .timeout(const Duration(seconds: 15));
          break;
        case 'DELETE':
          response = await _client
              .delete(uri, headers: headers)
              .timeout(const Duration(seconds: 15));
          break;
        default:
          response = await _client
              .get(uri, headers: headers)
              .timeout(const Duration(seconds: 15));
      }
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }
    return _decodeEnvelope(response);
  }

  Future<Map<String, dynamic>> _post(
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) =>
      _sendWithBody('POST', path, body, token: token);

  Future<Map<String, dynamic>> _delete(String path, {String? token}) async {
    if (kZyntroDemoMode) {
      throw ApiException('DEMO_MODE', 'Running in offline demo mode.');
    }
    final uri = Uri.parse('$baseUrl$path');
    final http.Response response;
    try {
      response = await _client
          .delete(
            uri,
            headers: {
              if (token != null) 'Authorization': 'Bearer $token',
            },
          )
          .timeout(const Duration(seconds: 12));
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }
    return _decodeEnvelope(response);
  }

  Map<String, dynamic> _decodeEnvelope(http.Response response) {
    final Map<String, dynamic> decoded;
    try {
      decoded = jsonDecode(response.body) as Map<String, dynamic>;
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to parse server response.');
    }
    if (response.statusCode < 200 ||
        response.statusCode >= 300 ||
        decoded['success'] != true) {
      throw ApiException(
        (decoded['errorCode'] as String?) ?? 'REQUEST_FAILED',
        (decoded['message'] as String?) ?? 'Request failed',
        statusCode: response.statusCode,
      );
    }
    return decoded;
  }

  Future<UserSession> refreshSession(String refreshToken) async {
    final res = await _post('/api/v1/auth/refresh', {
      'refreshToken': refreshToken,
    });
    return _sessionFromAuth(res['data'] as Map<String, dynamic>);
  }

  Future<T> runWithRefresh<T>(
    AppState appState,
    Future<T> Function(String token) action,
  ) async {
    final session = appState.session;
    if (session == null) {
      throw ApiException('UNAUTHORIZED', 'Authentication required.', statusCode: 401);
    }
    try {
      return await action(session.accessToken);
    } on ApiException catch (ex) {
      final refreshToken = session.refreshToken;
      if (ex.statusCode != 401 || refreshToken == null || refreshToken.isEmpty) {
        rethrow;
      }
      final refreshed = await _coalesceRefresh(refreshToken);
      if (refreshed == null) rethrow;
      appState.setSession(refreshed);
      return await action(refreshed.accessToken);
    }
  }

  Future<UserSession?> _coalesceRefresh(String refreshToken) async {
    if (_refreshInFlight != null) return _refreshInFlight;
    final future = () async {
      try {
        return await refreshSession(refreshToken);
      } catch (_) {
        return null;
      } finally {
        _refreshInFlight = null;
      }
    }();
    _refreshInFlight = future;
    return future;
  }

  void close() => _client.close();

  Future<UserSession> loginWithEmail(String email, String password) async {
    final res = await _post('/api/v1/auth/login', {
      'email': email.trim(),
      'password': password,
    });
    return _sessionFromAuth(res['data'] as Map<String, dynamic>);
  }

  Future<void> logout(String token, {String? refreshToken}) async {
    if (refreshToken != null && refreshToken.isNotEmpty) {
      await _post('/api/v1/auth/logout', {'refreshToken': refreshToken}, token: token);
    } else {
      await _post('/api/v1/auth/logout-all', {}, token: token);
    }
  }

  Future<void> register({
    required String fullName,
    required String email,
    String? phone,
    required String password,
  }) async {
    await _post('/api/v1/auth/register', {
      'fullName': fullName.trim(),
      'email': email.trim(),
      if (phone != null && phone.trim().isNotEmpty) 'phone': phone.trim(),
      'password': password,
    });
  }

  Future<void> resendVerificationEmail(String email) async {
    await _post('/api/v1/auth/email/resend', {'email': email.trim()});
  }

  Future<void> sendLoginOtp(String phone) async {
    await _post('/api/v1/auth/otp/login/send', {'phone': phone.trim()});
  }

  Future<UserSession> verifyLoginOtp(String phone, String code) async {
    final res = await _post('/api/v1/auth/otp/login/verify', {
      'phone': phone.trim(),
      'code': code.trim(),
    });
    return _sessionFromAuth(res['data'] as Map<String, dynamic>);
  }

  Future<Map<String, dynamic>> _get(String path, {String? token}) =>
      _getUri(Uri.parse('$baseUrl$path'), token: token);

  Future<Map<String, dynamic>> _getUri(Uri uri, {String? token}) async {
    if (kZyntroDemoMode) {
      throw ApiException('DEMO_MODE', 'Running in offline demo mode.');
    }
    final http.Response response;
    try {
      response = await _client
          .get(
            uri,
            headers: {
              if (token != null) 'Authorization': 'Bearer $token',
            },
          )
          .timeout(const Duration(seconds: 8));
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }

    return _decodeEnvelope(response);
  }

  ProductModel _parseProductCard(Map<String, dynamic> item) {
    final minPrice = (item['minPrice'] as num?)?.round() ?? 0;
    final compareAt = (item['compareAtPrice'] as num?)?.round();
    final discountPercent = (item['discountPercent'] as num?)?.toInt() ?? 0;
    final title = (item['name'] as String?) ?? '';
    final catSlug = (item['categorySlug'] as String?) ?? '';
    final avgRating = (item['averageRating'] as num?)?.toDouble() ?? 0.0;
    return ProductModel(
      id: (item['id'] as String?) ?? '',
      slug: item['slug'] as String?,
      titleEn: title,
      titleAr: title,
      brand: (item['brandName'] as String?) ?? '',
      specChip: (item['shortDescription'] as String?) ??
          (item['modelNumber'] as String?) ??
          (item['categoryName'] as String?) ??
          '',
      priceEgp: minPrice,
      oldPriceEgp: (compareAt != null && compareAt > minPrice) ? compareAt : null,
      monthlyInstallmentEgp: minPrice <= 0 ? 0 : (minPrice / 12).round().clamp(1, 999999),
      rating: avgRating,
      reviewCount: (item['reviewCount'] as num?)?.toInt() ?? 0,
      badgeEn: discountPercent > 0 ? '-$discountPercent%' : null,
      badgeAr: discountPercent > 0 ? '-$discountPercent%' : null,
      imageUrl: resolveMediaUrl(item['primaryImageUrl'] as String?),
      inStock: item['inStock'] as bool? ?? true,
      hasVariants: item['hasVariants'] as bool? ?? false,
      hasWarranty: item['hasWarranty'] as bool? ?? false,
      categorySlug: catSlug,
      categoryName: (item['categoryName'] as String?) ?? '',
      kind: hardwareKindFromCategorySlug(catSlug),
    );
  }

  Future<SearchResultModel> searchProducts(SearchFilterParams params) async {
    final uri = Uri.parse('$baseUrl/api/v1/search').replace(
      queryParameters: params.toQueryParameters(),
    );
    final res = await _getUri(uri);
    final data = res['data'] as Map<String, dynamic>;
    final rawItems = data['items'] as List<dynamic>? ?? const [];
    final items = rawItems
        .whereType<Map<String, dynamic>>()
        .map(_parseProductCard)
        .toList();
    final rawResolvedCat = data['resolvedCategory'] as Map<String, dynamic>?;
    final rawFacets = data['facets'] as Map<String, dynamic>?;

    return SearchResultModel(
      items: items,
      page: (data['page'] as num?)?.toInt() ?? params.page,
      size: (data['size'] as num?)?.toInt() ?? params.size,
      totalItems: (data['totalItems'] as num?)?.toInt() ?? items.length,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
      hasNext: data['hasNext'] as bool? ?? false,
      hasPrevious: data['hasPrevious'] as bool? ?? false,
      query: (data['query'] as String?) ?? '',
      sort: (data['sort'] as String?) ?? params.effectiveSort,
      searchTimeMs: (data['searchTimeMs'] as num?)?.toInt() ?? 0,
      fallbackUsed: data['fallbackUsed'] as bool? ?? false,
      resolvedCategory: rawResolvedCat == null
          ? null
          : SearchCategoryContextModel.fromJson(rawResolvedCat),
      facets: rawFacets == null
          ? const SearchFacetsModel()
          : SearchFacetsModel.fromJson(rawFacets),
    );
  }

  Future<SearchSuggestResultModel> fetchSearchSuggestions({
    required String query,
    required String locale,
    int limit = 6,
  }) async {
    final uri = Uri.parse('$baseUrl/api/v1/search/suggest').replace(
      queryParameters: {
        'q': _capSearchQuery(query),
        'locale': locale,
        'limit': '$limit',
      },
    );
    final res = await _getUri(uri);
    final data = res['data'] as Map<String, dynamic>;
    final rawProducts = data['products'] as List<dynamic>? ?? const [];
    final rawCategories = data['categories'] as List<dynamic>? ?? const [];
    final rawBrands = data['brands'] as List<dynamic>? ?? const [];

    return SearchSuggestResultModel(
      query: (data['query'] as String?) ?? query,
      products: rawProducts
          .whereType<Map<String, dynamic>>()
          .map(
            (item) => ProductSuggestModel.fromJson(
              item,
              resolveUrl: resolveMediaUrl,
            ),
          )
          .toList(),
      categories: rawCategories
          .whereType<Map<String, dynamic>>()
          .map(SimpleSuggestRef.fromJson)
          .toList(),
      brands: rawBrands
          .whereType<Map<String, dynamic>>()
          .map(SimpleSuggestRef.fromJson)
          .toList(),
      fallbackUsed: data['fallbackUsed'] as bool? ?? false,
    );
  }

  Future<List<MegaMenuNodeItem>> fetchMegaMenu(String locale) async {
    final res = await _get('/api/v1/mega-menu?locale=${Uri.encodeQueryComponent(locale)}');
    final list = res['data'] as List<dynamic>? ?? const [];
    return list
        .whereType<Map<String, dynamic>>()
        .map(MegaMenuNodeItem.fromJson)
        .toList();
  }

  Future<List<CatalogBrandItem>> fetchCatalogBrands({
    String? categorySlug,
    required String locale,
  }) async {
    final hasCategory = categorySlug != null && categorySlug.isNotEmpty && categorySlug != 'all';
    final query = hasCategory
        ? 'category=${Uri.encodeQueryComponent(categorySlug)}&locale=${Uri.encodeQueryComponent(locale)}'
        : 'locale=${Uri.encodeQueryComponent(locale)}';
    final res = await _get('/api/v1/catalog/brands?$query');
    final list = res['data'] as List<dynamic>? ?? const [];
    return list
        .whereType<Map<String, dynamic>>()
        .map(CatalogBrandItem.fromJson)
        .toList();
  }

  Future<List<CategoryTreeNodeModel>> fetchCategoryTree(String locale) async {
    final res = await _get(
      '/api/v1/catalog/categories/tree?locale=${Uri.encodeQueryComponent(locale)}',
    );
    final rawList = res['data'] as List<dynamic>? ?? const [];
    return rawList
        .whereType<Map<String, dynamic>>()
        .map(CategoryTreeNodeModel.fromJson)
        .toList();
  }

  Future<CatalogCategoryDetail> fetchCategoryDetail({
    required String slug,
    required String locale,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/catalog/categories/$safeSlug?locale=${Uri.encodeQueryComponent(locale)}',
    );
    return CatalogCategoryDetail.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<PagedProductsResult> fetchProducts({
    String? categorySlug,
    String? brandSlug,
    bool? featured,
    bool? discounted,
    String sort = 'featured',
    required String locale,
    int page = 0,
    int size = 12,
  }) async {
    final params = <String, String>{
      'sort': sort,
      'locale': locale,
      'page': '$page',
      'size': '$size',
      if (categorySlug != null && categorySlug.isNotEmpty && categorySlug != 'all')
        'category': categorySlug,
      if (brandSlug != null && brandSlug.isNotEmpty) 'brand': brandSlug,
      if (featured != null) 'featured': '$featured',
      if (discounted != null) 'discounted': '$discounted',
    };
    final query = params.entries
        .map((e) => '${Uri.encodeQueryComponent(e.key)}=${Uri.encodeQueryComponent(e.value)}')
        .join('&');
    final res = await _get('/api/v1/products?$query');
    final data = res['data'] as Map<String, dynamic>;
    final rawItems = data['items'] as List<dynamic>? ?? const [];
    final items = rawItems
        .whereType<Map<String, dynamic>>()
        .map(_parseProductCard)
        .toList();

    return PagedProductsResult(
      items: items,
      page: (data['page'] as num?)?.toInt() ?? page,
      size: (data['size'] as num?)?.toInt() ?? size,
      totalItems: (data['totalItems'] as num?)?.toInt() ?? items.length,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
      hasNext: data['hasNext'] as bool? ?? false,
      hasPrevious: data['hasPrevious'] as bool? ?? false,
    );
  }

  Future<ProductDetailModel> fetchProductDetail({
    required String slug,
    required String locale,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/products/$safeSlug?locale=${Uri.encodeQueryComponent(locale)}',
    );
    final data = res['data'] as Map<String, dynamic>;
    final brandMap = data['brand'] as Map<String, dynamic>? ?? const {};
    final rawCrumbs = data['breadcrumbs'] as List<dynamic>? ?? const [];
    final leafSlug = rawCrumbs.whereType<Map<String, dynamic>>().isNotEmpty
        ? (rawCrumbs.whereType<Map<String, dynamic>>().last['slug'] as String? ?? slug)
        : slug;

    final rawGallery = data['gallery'] as List<dynamic>? ?? const [];
    final gallery = rawGallery.whereType<Map<String, dynamic>>().map((g) {
      return ProductMediaModel(
        objectKey: (g['objectKey'] as String?) ?? '',
        url: resolveMediaUrl(g['url'] as String?) ?? '',
        alt: g['alt'] as String?,
        sortOrder: (g['sortOrder'] as num?)?.toInt() ?? 0,
        primary: g['primary'] as bool? ?? false,
      );
    }).toList();

    final rawVariants = data['variants'] as List<dynamic>? ?? const [];
    final variants = rawVariants
        .whereType<Map<String, dynamic>>()
        .map(ProductVariantModel.fromJson)
        .toList();

    final rawSpecGroups = data['specGroups'] as List<dynamic>? ?? const [];
    final specGroups = rawSpecGroups
        .whereType<Map<String, dynamic>>()
        .map(ProductSpecGroupModel.fromJson)
        .toList();

    final rawKeyFeatures = data['keyFeatures'] as List<dynamic>? ?? const [];
    final keyFeatures = rawKeyFeatures
        .whereType<Map<String, dynamic>>()
        .map(ProductKeyFeatureGroupModel.fromJson)
        .where((g) => g.title.isNotEmpty || g.bullets.isNotEmpty)
        .toList();

    final rawWarranty = data['warranty'] as Map<String, dynamic>?;
    final rawSummary = data['ratingSummary'] as Map<String, dynamic>? ?? const {};

    return ProductDetailModel(
      id: (data['id'] as String?) ?? '',
      canonicalSlug: (data['canonicalSlug'] as String?) ?? slug,
      name: (data['name'] as String?) ?? '',
      shortDescription: data['shortDescription'] as String?,
      description: data['description'] as String?,
      modelNumber: data['modelNumber'] as String?,
      brandName: (brandMap['name'] as String?) ?? '',
      categorySlug: leafSlug,
      gallery: gallery,
      variants: variants,
      defaultSelectedVariantId: data['defaultSelectedVariantId'] as String?,
      specGroups: specGroups,
      keyFeatures: keyFeatures,
      warranty: rawWarranty == null ? null : ProductWarrantyModel.fromJson(rawWarranty),
      ratingSummary: RatingSummaryModel.fromJson(rawSummary),
    );
  }

  Future<ProductReviewsPageModel> fetchProductReviews({
    required String slug,
    bool verifiedOnly = false,
    int? rating,
    String sort = 'newest',
    required String locale,
    int page = 0,
    int size = 10,
    String? token,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final params = <String, String>{
      'sort': sort,
      'locale': locale,
      'page': '$page',
      'size': '$size',
      if (verifiedOnly) 'verifiedOnly': 'true',
      if (rating != null) 'rating': '$rating',
    };
    final query = params.entries
        .map((e) => '${Uri.encodeQueryComponent(e.key)}=${Uri.encodeQueryComponent(e.value)}')
        .join('&');
    final res = await _get('/api/v1/products/$safeSlug/reviews?$query', token: token);
    final data = res['data'] as Map<String, dynamic>;
    final summary = RatingSummaryModel.fromJson(
      data['summary'] as Map<String, dynamic>? ?? const {},
    );
    final reviewsPage = data['reviews'] as Map<String, dynamic>? ?? const {};
    final rawItems = reviewsPage['items'] as List<dynamic>? ?? const [];
    final myReviewMap = data['myReview'] as Map<String, dynamic>?;
    return ProductReviewsPageModel(
      summary: summary,
      items: rawItems
          .whereType<Map<String, dynamic>>()
          .map(ProductReviewModel.fromJson)
          .toList(),
      totalItems: (reviewsPage['totalItems'] as num?)?.toInt() ?? 0,
      totalPages: (reviewsPage['totalPages'] as num?)?.toInt() ?? 1,
      myReview: myReviewMap == null ? null : ProductReviewModel.fromJson(myReviewMap),
    );
  }

  Future<ProductReviewModel> createProductReview({
    required String slug,
    required String token,
    required int rating,
    required String title,
    required String comment,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _sendWithBody(
      'POST',
      '/api/v1/products/$safeSlug/reviews',
      {'rating': rating, 'title': title.trim(), 'comment': comment.trim()},
      token: token,
    );
    return ProductReviewModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<ProductReviewModel> updateOwnProductReview({
    required String slug,
    required String token,
    required int rating,
    required String title,
    required String comment,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _sendWithBody(
      'PUT',
      '/api/v1/products/$safeSlug/reviews/me',
      {'rating': rating, 'title': title.trim(), 'comment': comment.trim()},
      token: token,
    );
    return ProductReviewModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<void> deleteOwnProductReview({
    required String slug,
    required String token,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    await _delete('/api/v1/products/$safeSlug/reviews/me', token: token);
  }

  Future<PagedProductsResult> fetchCategoryItems({
    required String slug,
    required String locale,
    int page = 0,
    int size = 12,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/categories/$safeSlug/items?locale=${Uri.encodeQueryComponent(locale)}&page=$page&size=$size',
    );
    final data = res['data'] as Map<String, dynamic>;
    final rawItems = data['items'] as List<dynamic>? ?? const [];
    final items = rawItems.whereType<Map<String, dynamic>>().map((item) {
      final dealPrice = (item['dealPrice'] as num?)?.toInt() ?? 0;
      final originalPrice = (item['originalPrice'] as num?)?.toInt();
      final discountPercent = (item['discountPercent'] as num?)?.toInt() ?? 0;
      final title = (item['title'] as String?) ?? '';
      return ProductModel(
        id: (item['id'] as String?) ?? '',
        titleEn: title,
        titleAr: title,
        brand: (item['brand'] as String?) ?? '',
        specChip: (item['specSummary'] as String?) ?? '',
        priceEgp: dealPrice,
        oldPriceEgp:
            (originalPrice != null && originalPrice > dealPrice) ? originalPrice : null,
        monthlyInstallmentEgp: (item['monthlyInstallment'] as num?)?.toInt() ?? 0,
        rating: (item['rating'] as num?)?.toDouble() ?? 0.0,
        badgeEn: discountPercent > 0 ? '-$discountPercent%' : null,
        badgeAr: discountPercent > 0 ? '-$discountPercent%' : null,
        kind: hardwareKindFromIconKey((item['iconKey'] as String?) ?? 'smartphone'),
      );
    }).toList();

    return PagedProductsResult(
      items: items,
      page: (data['page'] as num?)?.toInt() ?? page,
      size: (data['size'] as num?)?.toInt() ?? size,
      totalItems: (data['totalItems'] as num?)?.toInt() ?? items.length,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
      hasNext: data['hasNext'] as bool? ?? false,
      hasPrevious: data['hasPrevious'] as bool? ?? false,
    );
  }

  Future<ProductComparisonModel> fetchProductComparison(
    List<String> slugs,
    String locale,
  ) async {
    final joined = slugs.join(',');
    final res = await _get(
      '/api/v1/products/compare?slugs=${Uri.encodeQueryComponent(joined)}&locale=${Uri.encodeQueryComponent(locale)}',
    );
    final data = res['data'] as Map<String, dynamic>;
    final rawProducts = data['products'] as List<dynamic>? ?? const [];
    final products = rawProducts.whereType<Map<String, dynamic>>().map((p) {
      final rawOpts = p['variantOptionsSummary'] as Map<String, dynamic>? ?? const {};
      final opts = <String, List<String>>{};
      rawOpts.forEach((k, v) {
        if (v is List) {
          opts[k] = v.map((e) => e.toString()).toList();
        }
      });
      return ComparedProductModel(
        id: (p['id'] as String?) ?? '',
        slug: (p['slug'] as String?) ?? '',
        name: (p['name'] as String?) ?? '',
        brandName: (p['brandName'] as String?) ?? '',
        categoryName: (p['categoryName'] as String?) ?? '',
        categorySlug: (p['categorySlug'] as String?) ?? '',
        specTemplateId: p['specTemplateId'] as String?,
        modelNumber: p['modelNumber'] as String?,
        primaryImageUrl: resolveMediaUrl(p['primaryImageUrl'] as String?),
        minPrice: (p['minPrice'] as num?) ?? 0,
        maxPrice: (p['maxPrice'] as num?) ?? 0,
        compareAtPrice: p['compareAtPrice'] as num?,
        discountPercent: (p['discountPercent'] as num?)?.toInt(),
        inStock: p['inStock'] as bool? ?? true,
        averageRating: (p['averageRating'] as num?)?.toDouble() ?? 0.0,
        reviewCount: (p['reviewCount'] as num?)?.toInt() ?? 0,
        warrantySummary: p['warrantySummary'] as String?,
        variantOptionsSummary: opts,
      );
    }).toList();

    final rawGroups = data['specGroups'] as List<dynamic>? ?? const [];
    final specGroups = rawGroups.whereType<Map<String, dynamic>>().map((g) {
      final rawRows = g['rows'] as List<dynamic>? ?? const [];
      final rows = rawRows.whereType<Map<String, dynamic>>().map((r) {
        final rawVals = r['values'] as List<dynamic>? ?? const [];
        final vals = rawVals.whereType<Map<String, dynamic>>().map((v) {
          return ComparisonSpecValueModel(
            display: (v['display'] as String?) ?? '—',
            raw: v['raw'],
            missing: v['missing'] as bool? ?? false,
          );
        }).toList();
        return ComparisonSpecRowModel(
          key: (r['key'] as String?) ?? '',
          label: (r['label'] as String?) ?? '',
          unit: r['unit'] as String?,
          dataType: (r['dataType'] as String?) ?? 'TEXT',
          hasDifference: r['hasDifference'] as bool? ?? false,
          values: vals,
        );
      }).toList();
      return ComparisonSpecGroupModel(
        groupLabel: (g['groupLabel'] as String?) ?? '',
        rows: rows,
      );
    }).toList();

    final dropped = (data['droppedSlugs'] as List<dynamic>? ?? const [])
        .map((e) => e.toString())
        .toList();
    final rawRedirects = data['resolvedRedirects'] as Map<String, dynamic>? ?? const {};
    final redirects = rawRedirects.map((k, v) => MapEntry(k, v.toString()));

    return ProductComparisonModel(
      products: products,
      specGroups: specGroups,
      categoryMismatchWarning: data['categoryMismatchWarning'] as bool? ?? false,
      droppedSlugs: dropped,
      resolvedRedirects: redirects,
    );
  }

  Future<List<UserAddressModel>> fetchUserAddresses(String token) async {
    final res = await _get('/api/v1/users/me/addresses', token: token);
    final rawList = res['data'] as List<dynamic>? ?? const [];
    return rawList.whereType<Map<String, dynamic>>().map((json) {
      return UserAddressModel(
        id: (json['id'] as String?) ?? '',
        label: (json['label'] as String?) ?? '',
        governorate: (json['governorate'] as String?) ?? '',
        governorateCode: json['governorateCode'] as String?,
        zoneId: json['zoneId'] as String?,
        city: (json['city'] as String?) ?? '',
        area: json['area'] as String?,
        isDefault: json['isDefault'] as bool? ?? false,
      );
    }).toList();
  }

  Future<DeliveryZonesResponseModel> fetchDeliveryZones({
    String locale = 'en',
  }) async {
    final res = await _get(
      '/api/v1/delivery/zones?locale=${Uri.encodeQueryComponent(locale)}',
    );
    final data = res['data'] as Map<String, dynamic>;
    final rawGovs = data['governorates'] as List<dynamic>? ?? const [];
    return DeliveryZonesResponseModel(
      defaultZoneId: data['defaultZoneId'] as String?,
      defaultGovernorateCode: data['defaultGovernorateCode'] as String?,
      governorates: rawGovs
          .whereType<Map<String, dynamic>>()
          .map(GovernorateZonesModel.fromJson)
          .toList(),
    );
  }

  Future<DeliveryEstimateModel> fetchDeliveryEstimate({
    required String zoneId,
    required String productSlug,
    String? sku,
    int quantity = 1,
    String locale = 'en',
  }) async {
    final qs = <String>[
      'zoneId=${Uri.encodeQueryComponent(zoneId)}',
      'productSlug=${Uri.encodeQueryComponent(productSlug)}',
      if (sku != null && sku.trim().isNotEmpty) 'sku=${Uri.encodeQueryComponent(sku.trim())}',
      'quantity=$quantity',
      'locale=${Uri.encodeQueryComponent(locale)}',
    ].join('&');
    final res = await _get('/api/v1/delivery/estimate?$qs');
    final data = res['data'] as Map<String, dynamic>;
    final rawPolicy = data['returnPolicy'] as Map<String, dynamic>? ?? const {};
    final rawFaqs = rawPolicy['faqs'] as List<dynamic>? ?? const [];
    final faqs = rawFaqs
        .whereType<Map<String, dynamic>>()
        .map(
          (f) => ReturnFaqModel(
            question: (f['question'] as String?) ?? '',
            answer: (f['answer'] as String?) ?? '',
          ),
        )
        .toList();
    return DeliveryEstimateModel(
      zone: DeliveryZoneModel.fromJson(data['zone'] as Map<String, dynamic>),
      productSlug: (data['productSlug'] as String?) ?? productSlug,
      sku: (data['sku'] as String?) ?? (sku ?? ''),
      quantity: (data['quantity'] as num?)?.toInt() ?? quantity,
      itemSubtotal: (data['itemSubtotal'] as num?) ?? 0,
      inStock: data['inStock'] as bool? ?? true,
      heavyAppliance: data['heavyAppliance'] as bool? ?? false,
      deliveryAvailable: data['deliveryAvailable'] as bool? ?? false,
      unavailableReason: data['unavailableReason'] as String?,
      shippingFee: data['shippingFee'] as num?,
      baseShippingFee: (data['baseShippingFee'] as num?) ?? 0,
      heavyApplianceSurcharge: (data['heavyApplianceSurcharge'] as num?) ?? 0,
      freeShipping: data['freeShipping'] as bool? ?? false,
      freeShippingThreshold: data['freeShippingThreshold'] as num?,
      amountForFreeShipping: data['amountForFreeShipping'] as num?,
      codSupported: data['codSupported'] as bool? ?? false,
      estimatedWindowText: data['estimatedWindowText'] as String?,
      cutoffTimeCairo: (data['cutoffTimeCairo'] as String?) ?? '16:00',
      ordersBeforeCutoff: data['ordersBeforeCutoff'] as bool? ?? false,
      handlingNote: data['handlingNote'] as String?,
      returnPolicy: ReturnPolicyModel(
        standardReturnDays: (rawPolicy['standardReturnDays'] as num?)?.toInt() ?? 14,
        defectiveExchangeDays: (rawPolicy['defectiveExchangeDays'] as num?)?.toInt() ?? 30,
        headline: (rawPolicy['headline'] as String?) ?? '',
        summary: (rawPolicy['summary'] as String?) ?? '',
        heavyApplianceNote: rawPolicy['heavyApplianceNote'] as String?,
        faqs: faqs,
      ),
    );
  }

  Future<PickupStoresResponseModel> fetchPickupStores({
    required String productSlug,
    String? sku,
    String? governorateCode,
    String locale = 'en',
  }) async {
    final qs = <String>[
      'productSlug=${Uri.encodeQueryComponent(productSlug)}',
      if (sku != null && sku.trim().isNotEmpty) 'sku=${Uri.encodeQueryComponent(sku.trim())}',
      if (governorateCode != null && governorateCode.trim().isNotEmpty)
        'governorateCode=${Uri.encodeQueryComponent(governorateCode.trim())}',
      'locale=${Uri.encodeQueryComponent(locale)}',
    ].join('&');
    final res = await _get('/api/v1/delivery/pickup-stores?$qs');
    final data = res['data'] as Map<String, dynamic>;
    final rawStores = data['stores'] as List<dynamic>? ?? const [];
    final stores = rawStores.whereType<Map<String, dynamic>>().map((s) {
      return PickupStoreModel(
        id: (s['id'] as String?) ?? '',
        code: (s['code'] as String?) ?? '',
        name: (s['name'] as String?) ?? '',
        governorateCode: (s['governorateCode'] as String?) ?? '',
        governorateName: (s['governorateName'] as String?) ?? '',
        zoneId: s['zoneId'] as String?,
        address: (s['address'] as String?) ?? '',
        phone: (s['phone'] as String?) ?? '',
        workingHours: (s['workingHours'] as String?) ?? '',
        distanceKm: (s['distanceKm'] as num?)?.toDouble(),
        pickupStatus: (s['pickupStatus'] as String?) ?? 'OUT_OF_STOCK',
        pickupLabel: (s['pickupLabel'] as String?) ?? '',
        pickupFee: (s['pickupFee'] as num?) ?? 0,
        heavyPickupSupported: s['heavyPickupSupported'] as bool? ?? false,
      );
    }).toList();
    return PickupStoresResponseModel(
      productSlug: (data['productSlug'] as String?) ?? productSlug,
      sku: (data['sku'] as String?) ?? (sku ?? ''),
      heavyAppliance: data['heavyAppliance'] as bool? ?? false,
      readyStoreCount: (data['readyStoreCount'] as num?)?.toInt() ?? 0,
      totalStoreCount: (data['totalStoreCount'] as num?)?.toInt() ?? stores.length,
      stores: stores,
    );
  }

  UserSession _sessionFromAuth(Map<String, dynamic> data) {
    final user = data['user'] as Map<String, dynamic>;
    return UserSession(
      accessToken: data['accessToken'] as String,
      refreshToken: data['refreshToken'] as String?,
      fullName: user['fullName'] as String,
      email: user['email'] as String,
      phone: user['phone'] as String?,
      emailVerified: user['emailVerified'] as bool? ?? false,
      phoneVerified: user['phoneVerified'] as bool? ?? false,
    );
  }
}
