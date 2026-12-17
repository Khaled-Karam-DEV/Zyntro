import '../../core/network/zyntro_api_client.dart';
import '../../data/mock_catalog.dart';

const Map<String, List<HardwareKind>> _departmentKindMap = <String, List<HardwareKind>>{
  'phones': [HardwareKind.smartphone, HardwareKind.smartwatch],
  'laptops': [HardwareKind.laptop],
  'tvs': [HardwareKind.tv],
  'appliances': [HardwareKind.appliance],
  'audio': [HardwareKind.audio, HardwareKind.speaker],
  'gaming': [HardwareKind.gaming],
};

String? findDepartmentSlug(String slug, List<MegaMenuNodeItem> menuNodes) {
  if (slug == 'all' || slug.trim().isEmpty) return null;
  for (final l1 in menuNodes) {
    if (l1.slug == slug) return l1.slug;
    for (final l2 in l1.children) {
      if (l2.slug == slug) return l1.slug;
      for (final l3 in l2.children) {
        if (l3.slug == slug) return l1.slug;
      }
    }
  }
  return null;
}

bool _matchesCategory(
  ProductModel product,
  String? categorySlug,
  List<MegaMenuNodeItem> menuNodes,
) {
  if (categorySlug == null || categorySlug.trim().isEmpty || categorySlug == 'all') {
    return true;
  }
  final parentSlug = findDepartmentSlug(categorySlug, menuNodes) ?? categorySlug;
  final allowed = _departmentKindMap[parentSlug];
  if (allowed != null) {
    return allowed.contains(product.kind);
  }
  return product.kind == hardwareKindFromCategorySlug(categorySlug);
}

bool _matchesNonBrandFilters(
  ProductModel product,
  SearchFilterParams params,
  List<MegaMenuNodeItem> menuNodes,
) {
  final q = params.query?.trim().toLowerCase() ?? '';
  if (q.isNotEmpty) {
    final matchesText = product.titleEn.toLowerCase().contains(q) ||
        product.titleAr.toLowerCase().contains(q) ||
        product.brand.toLowerCase().contains(q) ||
        product.specChip.toLowerCase().contains(q);
    if (!matchesText) return false;
  }

  if (!_matchesCategory(product, params.category, menuNodes)) {
    return false;
  }

  if (params.minPrice != null && product.priceEgp < params.minPrice!) {
    return false;
  }
  if (params.maxPrice != null && product.priceEgp > params.maxPrice!) {
    return false;
  }
  if (params.inStock && !product.inStock) {
    return false;
  }
  if (params.discounted &&
      (product.oldPriceEgp == null || product.oldPriceEgp! <= product.priceEgp)) {
    return false;
  }
  if (params.minRating != null && product.rating < params.minRating!) {
    return false;
  }
  return true;
}

SearchResultModel filterMockCatalog(
  SearchFilterParams params, {
  List<ProductModel> products = mockProducts,
  List<MegaMenuNodeItem> menuNodes = const [],
  bool isArabic = false,
}) {
  final baseMatches = products
      .where((p) => _matchesNonBrandFilters(p, params, menuNodes))
      .toList();

  final selectedBrandsLower = params.brands
      .map((b) => b.trim().toLowerCase())
      .where((b) => b.isNotEmpty)
      .toSet();

  final filtered = selectedBrandsLower.isEmpty
      ? List<ProductModel>.from(baseMatches)
      : baseMatches
          .where((p) => selectedBrandsLower.contains(p.brand.toLowerCase()))
          .toList();

  final sort = params.effectiveSort;
  switch (sort) {
    case 'price_asc':
      filtered.sort((a, b) => a.priceEgp.compareTo(b.priceEgp));
      break;
    case 'price_desc':
      filtered.sort((a, b) => b.priceEgp.compareTo(a.priceEgp));
      break;
    case 'rating_desc':
      filtered.sort((a, b) => b.rating.compareTo(a.rating));
      break;
    case 'relevance':
      final q = params.query?.trim().toLowerCase() ?? '';
      if (q.isNotEmpty) {
        filtered.sort((a, b) {
          final aStarts = a.titleEn.toLowerCase().startsWith(q) ||
                  a.titleAr.toLowerCase().startsWith(q)
              ? 0
              : 1;
          final bStarts = b.titleEn.toLowerCase().startsWith(q) ||
                  b.titleAr.toLowerCase().startsWith(q)
              ? 0
              : 1;
          return aStarts.compareTo(bStarts);
        });
      }
      break;
    default:
      break;
  }

  final pageSize = params.size < 1 ? 12 : params.size;
  final totalPages = filtered.isEmpty ? 1 : ((filtered.length - 1) ~/ pageSize) + 1;
  final safePage = params.page.clamp(0, totalPages - 1);
  final start = safePage * pageSize;
  final end = (start + pageSize).clamp(0, filtered.length);
  final pageItems = filtered.isEmpty ? const <ProductModel>[] : filtered.sublist(start, end);

  final brandCounts = <String, int>{};
  final brandLabels = <String, String>{};
  for (final p in baseMatches) {
    final slug = p.brand.toLowerCase();
    brandCounts[slug] = (brandCounts[slug] ?? 0) + 1;
    brandLabels[slug] = p.brand;
  }
  final brandFacets = brandCounts.entries
      .map(
        (e) => FacetOptionModel(
          value: e.key,
          label: brandLabels[e.key] ?? e.key,
          count: e.value,
          selected: selectedBrandsLower.contains(e.key),
        ),
      )
      .toList()
    ..sort((a, b) => b.count.compareTo(a.count));

  final categoryFacets = mockCategories.map((cat) {
    final count = products
        .where(
          (p) => _matchesNonBrandFilters(
            p,
            params.copyWith(category: cat.id),
            menuNodes,
          ),
        )
        .length;
    return FacetOptionModel(
      value: cat.id,
      label: isArabic ? cat.nameAr : cat.nameEn,
      count: count,
      selected: params.category == cat.id,
      level: 1,
    );
  }).toList();

  double? minPriceBound;
  double? maxPriceBound;
  var inStockCount = 0;
  var discountedCount = 0;
  for (final p in filtered) {
    final price = p.priceEgp.toDouble();
    if (minPriceBound == null || price < minPriceBound) minPriceBound = price;
    if (maxPriceBound == null || price > maxPriceBound) maxPriceBound = price;
    if (p.inStock) inStockCount++;
    if (p.oldPriceEgp != null && p.oldPriceEgp! > p.priceEgp) discountedCount++;
  }

  return SearchResultModel(
    items: pageItems,
    page: safePage,
    size: pageSize,
    totalItems: filtered.length,
    totalPages: totalPages,
    hasNext: safePage + 1 < totalPages,
    hasPrevious: safePage > 0,
    query: params.query ?? '',
    sort: sort,
    fallbackUsed: true,
    facets: SearchFacetsModel(
      categories: categoryFacets,
      brands: brandFacets,
      priceRange: PriceRangeFacetModel(
        min: minPriceBound,
        max: maxPriceBound,
        selectedMin: params.minPrice,
        selectedMax: params.maxPrice,
      ),
      inStockCount: inStockCount,
      discountedCount: discountedCount,
    ),
  );
}

SearchSuggestResultModel suggestFromMockCatalog(
  String query, {
  List<ProductModel> products = mockProducts,
  bool isArabic = false,
  int limit = 6,
}) {
  final q = query.trim().toLowerCase();
  if (q.isEmpty) {
    return SearchSuggestResultModel(query: query, fallbackUsed: true);
  }

  final matchedProducts = products
      .where(
        (p) =>
            p.titleEn.toLowerCase().contains(q) ||
            p.titleAr.toLowerCase().contains(q) ||
            p.brand.toLowerCase().contains(q) ||
            p.specChip.toLowerCase().contains(q),
      )
      .take(limit)
      .map(
        (p) => ProductSuggestModel(
          id: p.id,
          slug: p.slug ?? p.id,
          name: isArabic ? p.titleAr : p.titleEn,
          brandName: p.brand,
          categoryName: '',
          primaryImageUrl: p.imageUrl,
          minPrice: p.priceEgp.toDouble(),
          discountPercent: null,
          inStock: p.inStock,
        ),
      )
      .toList();

  final matchedCategories = mockCategories
      .where(
        (c) =>
            c.nameEn.toLowerCase().contains(q) ||
            c.nameAr.toLowerCase().contains(q) ||
            c.id.toLowerCase().contains(q),
      )
      .take(4)
      .map(
        (c) => SimpleSuggestRef(
          slug: c.id,
          name: isArabic ? c.nameAr : c.nameEn,
          productCount: c.count,
        ),
      )
      .toList();

  final seenBrands = <String>{};
  final matchedBrands = <SimpleSuggestRef>[];
  for (final p in products) {
    final lower = p.brand.toLowerCase();
    if (lower.contains(q) && seenBrands.add(lower)) {
      final count = products.where((item) => item.brand.toLowerCase() == lower).length;
      matchedBrands.add(
        SimpleSuggestRef(
          slug: lower,
          name: p.brand,
          productCount: count,
        ),
      );
    }
  }

  return SearchSuggestResultModel(
    query: query,
    products: matchedProducts,
    categories: matchedCategories,
    brands: matchedBrands,
    fallbackUsed: true,
  );
}
