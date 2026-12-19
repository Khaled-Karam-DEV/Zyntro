import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/staggered_fade_in.dart';
import '../../shared/widgets/zyntro_product_card.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../comparison/compare_toggle_helper.dart';
import '../products/product_detail_screen.dart';
import '../search/active_filter_chips.dart';
import '../search/dynamic_filter_sheet.dart';
import '../search/search_fallback.dart';
import '../search/search_screen.dart';

class CategoriesScreen extends StatefulWidget {
  const CategoriesScreen({
    super.key,
    required this.appState,
    this.apiClient,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<CategoriesScreen> createState() => _CategoriesScreenState();
}

class _CategoriesScreenState extends State<CategoriesScreen> {
  static const int _pageSize = 12;

  late final ZyntroApiClient _api;
  late final bool _ownsClient;

  List<MegaMenuNodeItem> _menuNodes = const [];
  List<ProductModel> _items = const [];
  List<CatalogBrandItem> _brands = const [];
  CatalogCategoryDetail? _categoryDetail;
  SearchResultModel? _searchResult;
  SearchFilterParams _filters = const SearchFilterParams(
    sort: 'featured',
    size: _pageSize,
  );
  String _selectedSlug = 'all';
  int _page = 0;
  int _totalPages = 1;
  int _totalItems = 0;
  int _requestSeq = 0;
  bool _loading = true;
  bool _usedSearchEndpoint = false;
  bool _usingFallback = false;
  String? _lastLocale;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _lastLocale = widget.appState.locale.languageCode;
    _selectedSlug = widget.appState.selectedCategorySlug;
    _filters = _filters.copyWith(locale: _lastLocale);
    _loadMenuAndItems();
  }

  @override
  void didUpdateWidget(covariant CategoriesScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    final currentLocale = widget.appState.locale.languageCode;
    final incomingSlug = widget.appState.selectedCategorySlug;
    if (currentLocale != _lastLocale) {
      _lastLocale = currentLocale;
      _selectedSlug = incomingSlug;
      _filters = SearchFilterParams(
        sort: _filters.sort,
        locale: currentLocale,
        size: _pageSize,
      );
      _page = 0;
      _loadMenuAndItems();
    } else if (incomingSlug != _selectedSlug) {
      _selectedSlug = incomingSlug;
      _filters = SearchFilterParams(
        sort: _filters.sort,
        locale: currentLocale,
        size: _pageSize,
      );
      _page = 0;
      _loadItems();
    }
  }

  @override
  void dispose() {
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  List<MegaMenuNodeItem> _buildFallbackMenu(bool isAr) {
    return mockCategories
        .map(
          (cat) => MegaMenuNodeItem(
            id: cat.id,
            slug: cat.id,
            name: isAr ? cat.nameAr : cat.nameEn,
            iconKey: cat.kind.name,
            itemCount: cat.count,
            children: const [],
          ),
        )
        .toList();
  }

  SearchResultModel _buildFallbackResult(String slug, int page) {
    final params = _filters.copyWith(
      category: slug == 'all' ? null : slug,
      clearCategory: slug == 'all',
      locale: widget.appState.locale.languageCode,
      page: page,
      size: _pageSize,
    );
    return filterMockCatalog(
      params,
      menuNodes: _menuNodes,
      isArabic: widget.appState.isArabic,
    );
  }

  MegaMenuNodeItem? _findParentDepartment(String slug) {
    if (slug == 'all') return null;
    for (final l1 in _menuNodes) {
      if (l1.slug == slug) return l1;
      for (final l2 in l1.children) {
        if (l2.slug == slug) return l1;
        for (final l3 in l2.children) {
          if (l3.slug == slug) return l1;
        }
      }
    }
    return null;
  }

  Future<void> _loadMenuAndItems() async {
    final isAr = widget.appState.isArabic;
    final locale = widget.appState.locale.languageCode;
    setState(() => _loading = true);
    Future<void> loadMenu() async {
      try {
        final menu = await _api.fetchMegaMenu(locale);
        if (!mounted) return;
        setState(() {
          _menuNodes = menu.isNotEmpty ? menu : _buildFallbackMenu(isAr);
        });
      } catch (_) {
        if (!mounted) return;
        setState(() {
          _menuNodes = _buildFallbackMenu(isAr);
        });
      }
    }

    await Future.wait([
      loadMenu(),
      _loadItems(),
    ]);
  }

  Future<void> _loadItems() async {
    final locale = widget.appState.locale.languageCode;
    final slug = _selectedSlug;
    final seq = ++_requestSeq;

    final searchParams = _filters.copyWith(
      category: slug == 'all' ? null : slug,
      clearCategory: slug == 'all',
      locale: locale,
      page: _page,
      size: _pageSize,
    );

    setState(() => _loading = true);

    try {
      final result = await _api.searchProducts(searchParams);
      if (!mounted || seq != _requestSeq) return;
      setState(() {
        _searchResult = result;
        _items = result.items;
        _categoryDetail = null;
        _usedSearchEndpoint = true;
        _usingFallback = false;
        _totalPages = result.totalPages < 1 ? 1 : result.totalPages;
        _totalItems = result.totalItems;
        _loading = false;
      });
      return;
    } on ApiException catch (ex) {
      if (ex.errorCode == 'NETWORK_ERROR' || ex.errorCode == 'NETWORK_TIMEOUT') {
        if (!mounted || seq != _requestSeq) return;
        final fallback = _buildFallbackResult(slug, _page);
        setState(() {
          _searchResult = fallback;
          _items = fallback.items;
          _usedSearchEndpoint = false;
          _usingFallback = true;
          _totalPages = fallback.totalPages;
          _totalItems = fallback.totalItems;
          _loading = false;
        });
        return;
      }
    } catch (_) {
      if (!mounted || seq != _requestSeq) return;
      final fallback = _buildFallbackResult(slug, _page);
      setState(() {
        _searchResult = fallback;
        _items = fallback.items;
        _usedSearchEndpoint = false;
        _usingFallback = true;
        _totalPages = fallback.totalPages;
        _totalItems = fallback.totalItems;
        _loading = false;
      });
      return;
    }

    // Backward-compatible fallback for servers/mocks without /api/v1/search.
    unawaited(_loadCatalogMetadata(slug, locale, seq));

    try {
      PagedProductsResult result;
      try {
        result = await _api.fetchProducts(
          categorySlug: slug == 'all' ? null : slug,
          brandSlug: _filters.brands.isNotEmpty ? _filters.brands.first : null,
          discounted: _filters.discounted ? true : null,
          sort: _filters.effectiveSort,
          locale: locale,
          page: _page,
          size: _pageSize,
        );
      } catch (_) {
        result = await _api.fetchCategoryItems(
          slug: slug,
          locale: locale,
          page: _page,
          size: _pageSize,
        );
      }
      if (!mounted || seq != _requestSeq) return;
      setState(() {
        _searchResult = null;
        _items = result.items;
        _usedSearchEndpoint = false;
        _usingFallback = false;
        _totalPages = result.totalPages < 1 ? 1 : result.totalPages;
        _totalItems = result.totalItems;
        _loading = false;
      });
    } catch (_) {
      if (!mounted || seq != _requestSeq) return;
      final fallback = _buildFallbackResult(slug, _page);
      setState(() {
        _searchResult = fallback;
        _items = fallback.items;
        _usedSearchEndpoint = false;
        _usingFallback = true;
        _totalPages = fallback.totalPages;
        _totalItems = fallback.totalItems;
        _loading = false;
      });
    }
  }

  Future<void> _loadCatalogMetadata(String slug, String locale, int seq) async {
    final brandsFuture = _api
        .fetchCatalogBrands(categorySlug: slug, locale: locale)
        .catchError((_) => const <CatalogBrandItem>[]);
    final detailFuture = slug == 'all'
        ? Future<CatalogCategoryDetail?>.value(null)
        : _api
            .fetchCategoryDetail(slug: slug, locale: locale)
            .then<CatalogCategoryDetail?>((value) => value)
            .catchError((_) => null);

    final brands = await brandsFuture;
    final detail = await detailFuture;
    if (!mounted || seq != _requestSeq) return;
    setState(() {
      _brands = brands;
      _categoryDetail = detail;
    });
  }

  SearchFacetsModel _effectiveFacets() {
    if (_usedSearchEndpoint && _searchResult != null) {
      return _searchResult!.facets;
    }
    if (_usingFallback && _searchResult != null) {
      return _searchResult!.facets;
    }
    final brandOptions = _brands
        .map(
          (b) => FacetOptionModel(
            value: b.slug,
            label: b.name,
            count: 0,
            selected: _filters.brands.contains(b.slug),
          ),
        )
        .toList();
    final templateFields =
        _categoryDetail?.resolvedSpecTemplate?.fields ?? const <CatalogSpecField>[];
    final specs = templateFields
        .where((f) => f.filterable)
        .map(
          (f) => SpecFacetModel(
            key: f.key,
            label: f.label,
            dataType: f.dataType,
            unit: f.unit,
          ),
        )
        .toList();
    return SearchFacetsModel(brands: brandOptions, specs: specs);
  }

  List<FacetOptionModel> _effectiveBrandOptions() {
    final List<FacetOptionModel> base;
    if (_usedSearchEndpoint && _searchResult != null) {
      base = _searchResult!.facets.brands;
    } else if (_brands.isNotEmpty) {
      base = _brands
          .map(
            (b) => FacetOptionModel(
              value: b.slug,
              label: b.name,
              count: 0,
              selected: _filters.brands.contains(b.slug),
            ),
          )
          .toList();
    } else if (_usingFallback && _searchResult != null) {
      base = _searchResult!.facets.brands;
    } else {
      base = const [];
    }
    if (_filters.brands.isEmpty) return base;
    final existingValues = base.map((b) => b.value).toSet();
    return [
      ...base,
      for (final slug in _filters.brands)
        if (!existingValues.contains(slug))
          FacetOptionModel(value: slug, label: slug, count: 0, selected: true),
    ];
  }

  void _selectSlug(String slug) {
    if (_selectedSlug == slug && _page == 0 && _filters.activeFilterCount == 0) return;
    widget.appState.setSelectedCategorySlug(slug);
    setState(() {
      _selectedSlug = slug;
      _filters = SearchFilterParams(
        sort: _filters.sort,
        locale: widget.appState.locale.languageCode,
        size: _pageSize,
      );
      _page = 0;
    });
    _loadItems();
  }

  void _updateFilters(SearchFilterParams next) {
    setState(() {
      _filters = next;
      _page = next.page;
    });
    _loadItems();
  }

  Future<void> _openFilterSheet() async {
    final updated = await showDynamicFilterSheet(
      context: context,
      initialParams: _filters.copyWith(
        category: _selectedSlug == 'all' ? null : _selectedSlug,
        clearCategory: _selectedSlug == 'all',
      ),
      facets: _effectiveFacets(),
      isArabic: widget.appState.isArabic,
      showCategories: false,
    );
    if (!mounted || updated == null) return;
    _updateFilters(updated.copyWith(page: 0));
  }

  void _openSearchScreen() {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => SearchScreen(
          appState: widget.appState,
          apiClient: _api,
          initialCategorySlug: _selectedSlug == 'all' ? null : _selectedSlug,
        ),
      ),
    );
  }

  void _goToPage(int nextPage) {
    if (nextPage < 0 || nextPage >= _totalPages) return;
    setState(() {
      _page = nextPage;
      _filters = _filters.copyWith(page: nextPage);
    });
    _loadItems();
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = widget.appState.isDark;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final activeDept = _findParentDepartment(_selectedSlug);
    final brandOptions = _effectiveBrandOptions();
    final facets = _effectiveFacets();
    final activeFilterCount = _filters.activeFilterCount;

    final displayedItems = (!_usedSearchEndpoint && !_usingFallback)
        ? _items.where((p) {
            if (_filters.brands.isNotEmpty) {
              final brandLower = p.brand.toLowerCase();
              final matchesBrand = _filters.brands.any((slug) {
                if (brandLower == slug.toLowerCase()) return true;
                for (final b in brandOptions) {
                  if (b.value == slug && brandLower == b.label.toLowerCase()) {
                    return true;
                  }
                }
                return false;
              });
              if (!matchesBrand) return false;
            }
            if (_filters.minPrice != null && p.priceEgp < _filters.minPrice!) {
              return false;
            }
            if (_filters.maxPrice != null && p.priceEgp > _filters.maxPrice!) {
              return false;
            }
            if (_filters.inStock && !p.inStock) {
              return false;
            }
            if (_filters.discounted &&
                (p.oldPriceEgp == null || p.oldPriceEgp! <= p.priceEgp)) {
              return false;
            }
            if (_filters.minRating != null && p.rating < _filters.minRating!) {
              return false;
            }
            return true;
          }).toList()
        : _items;

    final specTemplateName = _usedSearchEndpoint
        ? _searchResult?.resolvedCategory?.specTemplateName
        : _categoryDetail?.resolvedSpecTemplate?.name;
    final specPreviewItems = <String>[
      if (_usedSearchEndpoint && _searchResult != null && _searchResult!.facets.specs.isNotEmpty)
        for (final s in _searchResult!.facets.specs.take(6))
          s.unit == null ? s.label : '${s.label} (${s.unit})'
      else if (_categoryDetail?.resolvedSpecTemplate != null)
        for (final f in _categoryDetail!.resolvedSpecTemplate!.fields.take(6))
          f.unit == null ? f.label : '${f.label} (${f.unit})',
    ];

    return CustomScrollView(
      slivers: [
        SliverToBoxAdapter(
          child: Container(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 14),
            color: Theme.of(context).cardColor,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            isAr ? 'الأقسام' : 'Departments',
                            style: const TextStyle(
                              fontSize: 20,
                              fontWeight: FontWeight.w500,
                              letterSpacing: -0.3,
                            ),
                          ),
                          Text(
                            isAr ? '$_totalItems منتج' : '$_totalItems items',
                            style: TextStyle(
                              fontSize: 12,
                              color: muted,
                              fontFeatures: const [FontFeature.tabularFigures()],
                            ),
                          ),
                        ],
                      ),
                    ),
                    InkWell(
                      key: const Key('categories_search_btn'),
                      onTap: _openSearchScreen,
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      child: Container(
                        height: 36,
                        width: 36,
                        decoration: BoxDecoration(
                          color: raised,
                          borderRadius: BorderRadius.circular(ZyntroRadii.button),
                        ),
                        child: Icon(
                          Icons.search_rounded,
                          size: 18,
                          color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    InkWell(
                      key: const Key('categories_filter_btn'),
                      onTap: _openFilterSheet,
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      child: Container(
                        height: 36,
                        padding: const EdgeInsetsDirectional.symmetric(horizontal: 12),
                        decoration: BoxDecoration(
                          color: activeFilterCount > 0 ? accent : raised,
                          borderRadius: BorderRadius.circular(ZyntroRadii.button),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Icon(
                              Icons.tune_rounded,
                              size: 16,
                              color: activeFilterCount > 0
                                  ? Colors.white
                                  : (isDark
                                      ? ZyntroColors.darkText
                                      : ZyntroColors.lightText),
                            ),
                            const SizedBox(width: 5),
                            Text(
                              activeFilterCount > 0
                                  ? '${isAr ? 'تصفية' : 'Filters'} ($activeFilterCount)'
                                  : (isAr ? 'تصفية' : 'Filters'),
                              style: TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                                color: activeFilterCount > 0
                                    ? Colors.white
                                    : (isDark
                                        ? ZyntroColors.darkText
                                        : ZyntroColors.lightText),
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                SizedBox(
                  height: 36,
                  child: ListView(
                    scrollDirection: Axis.horizontal,
                    children: [
                      _FilterChipButton(
                        label: isAr ? 'الكل' : 'All departments',
                        selected: _selectedSlug == 'all',
                        accent: accent,
                        raised: raised,
                        onTap: () => _selectSlug('all'),
                      ),
                      const SizedBox(width: 8),
                      for (final dept in _menuNodes) ...[
                        _FilterChipButton(
                          label: dept.name,
                          selected: activeDept?.slug == dept.slug,
                          accent: accent,
                          raised: raised,
                          onTap: () => _selectSlug(dept.slug),
                        ),
                        const SizedBox(width: 8),
                      ],
                    ],
                  ),
                ),
                if (activeDept != null && activeDept.children.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  SizedBox(
                    height: 32,
                    child: ListView(
                      scrollDirection: Axis.horizontal,
                      children: [
                        for (final sub in activeDept.children) ...[
                          _SubChipButton(
                            label: sub.name,
                            selected: _selectedSlug == sub.slug,
                            accent: accent,
                            raised: raised,
                            onTap: () => _selectSlug(sub.slug),
                          ),
                          const SizedBox(width: 8),
                          for (final leaf in sub.children) ...[
                            _SubChipButton(
                              label: leaf.name,
                              selected: _selectedSlug == leaf.slug,
                              accent: accent,
                              raised: raised,
                              onTap: () => _selectSlug(leaf.slug),
                            ),
                            const SizedBox(width: 8),
                          ],
                        ],
                      ],
                    ),
                  ),
                ],
                if (brandOptions.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  SizedBox(
                    height: 30,
                    child: ListView(
                      scrollDirection: Axis.horizontal,
                      children: [
                        _SubChipButton(
                          label: isAr ? 'كل الماركات' : 'All brands',
                          selected: _filters.brands.isEmpty,
                          accent: accent,
                          raised: raised,
                          onTap: () {
                            _updateFilters(_filters.copyWith(brands: const [], page: 0));
                          },
                        ),
                        const SizedBox(width: 8),
                        for (final brand in brandOptions) ...[
                          _SubChipButton(
                            label: brand.label,
                            selected: _filters.brands.contains(brand.value),
                            accent: accent,
                            raised: raised,
                            onTap: () {
                              final nextBrands = List<String>.from(_filters.brands);
                              if (nextBrands.contains(brand.value)) {
                                nextBrands.remove(brand.value);
                              } else {
                                nextBrands.add(brand.value);
                              }
                              _updateFilters(
                                _filters.copyWith(brands: nextBrands, page: 0),
                              );
                            },
                          ),
                          const SizedBox(width: 8),
                        ],
                      ],
                    ),
                  ),
                ],
                const SizedBox(height: 10),
                SizedBox(
                  height: 30,
                  child: ListView(
                    scrollDirection: Axis.horizontal,
                    children: [
                      for (final opt in [
                        ('featured', isAr ? 'المميزة' : 'Featured'),
                        ('price_asc', isAr ? 'الأقل سعراً' : 'Price ↑'),
                        ('price_desc', isAr ? 'الأعلى سعراً' : 'Price ↓'),
                        ('rating_desc', isAr ? 'الأعلى تقييماً' : 'Top Rated'),
                        ('newest', isAr ? 'الأحدث' : 'Newest'),
                      ]) ...[
                        _SubChipButton(
                          label: opt.$2,
                          selected: _filters.effectiveSort == opt.$1,
                          accent: accent,
                          raised: raised,
                          onTap: () {
                            _updateFilters(_filters.copyWith(sort: opt.$1, page: 0));
                          },
                        ),
                        const SizedBox(width: 8),
                      ],
                    ],
                  ),
                ),
                if (activeFilterCount > 0) ...[
                  const SizedBox(height: 10),
                  ActiveFilterChips(
                    params: _filters,
                    facets: facets,
                    isArabic: isAr,
                    showCategoryChip: false,
                    onChanged: _updateFilters,
                  ),
                ],
                if (specTemplateName != null &&
                    specTemplateName.isNotEmpty &&
                    specPreviewItems.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  InkWell(
                    onTap: _openFilterSheet,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          isAr
                              ? 'قالب المواصفات: $specTemplateName'
                              : 'Spec template: $specTemplateName',
                          style: TextStyle(
                            fontSize: 11.5,
                            fontWeight: FontWeight.w500,
                            color: muted,
                          ),
                        ),
                        const SizedBox(height: 6),
                        SizedBox(
                          height: 22,
                          child: ListView.separated(
                            scrollDirection: Axis.horizontal,
                            itemCount: specPreviewItems.length,
                            separatorBuilder: (_, _) => Padding(
                              padding: const EdgeInsets.symmetric(horizontal: 6),
                              child: Text('·', style: TextStyle(fontSize: 11.5, color: muted)),
                            ),
                            itemBuilder: (context, index) {
                              return Text(
                                specPreviewItems[index],
                                style: TextStyle(fontSize: 11.5, color: muted),
                              );
                            },
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ],
            ),
          ),
        ),
        SliverPadding(
          padding: EdgeInsetsDirectional.fromSTEB(16, 16, 16, _loading ? 100 : 16),
          sliver: _loading
              ? const SliverToBoxAdapter(
                  child: ZyntroProductGridSkeleton(itemCount: 6),
                )
              : displayedItems.isEmpty
                  ? SliverToBoxAdapter(
                      child: Container(
                        padding: const EdgeInsetsDirectional.all(24),
                        decoration: BoxDecoration(
                          color: Theme.of(context).cardColor,
                          borderRadius: BorderRadius.circular(ZyntroRadii.card),
                        ),
                        child: Center(
                          child: Text(
                            isAr
                                ? 'لا توجد منتجات في هذا القسم حالياً'
                                : 'No items found in this department.',
                            style: TextStyle(fontSize: 13, color: muted),
                          ),
                        ),
                      ),
                    )
                  : SliverGrid(
                      gridDelegate:
                          const SliverGridDelegateWithFixedCrossAxisCount(
                        crossAxisCount: 2,
                        crossAxisSpacing: 12,
                        mainAxisSpacing: 12,
                        childAspectRatio: 0.58,
                      ),
                      delegate: SliverChildBuilderDelegate(
                        (context, index) {
                          final product = displayedItems[index];
                          return StaggeredFadeIn(
                            key: ValueKey('$_selectedSlug-$_page-${product.id}'),
                            index: index % 4,
                            child: ZyntroProductCard(
                              product: product,
                              isArabic: isAr,
                              inCompare: widget.appState.isInCompare(product.slug),
                              onCompareTap: product.slug == null
                                  ? null
                                  : () => handleCompareToggle(
                                        context,
                                        appState: widget.appState,
                                        item: CompareTrayItem(
                                          slug: product.slug!,
                                          name: isAr ? product.titleAr : product.titleEn,
                                          imageUrl: product.imageUrl,
                                          categorySlug: product.categorySlug ?? '',
                                          categoryName: product.categoryName ?? '',
                                          priceEgp: product.priceEgp,
                                        ),
                                      ),
                              onAddToCart: () {
                                widget.appState.addToCart();
                                ScaffoldMessenger.of(context).showSnackBar(
                                  SnackBar(
                                    content: Text(
                                      '${isAr ? 'تمت الإضافة:' : 'Added to cart:'} ${isAr ? product.titleAr : product.titleEn}',
                                    ),
                                    duration: const Duration(seconds: 1),
                                  ),
                                );
                              },
                              onTap: product.slug == null
                                  ? null
                                  : () => Navigator.of(context).push(
                                        MaterialPageRoute<void>(
                                          builder: (_) => ProductDetailScreen(
                                            slug: product.slug!,
                                            appState: widget.appState,
                                            apiClient: _api,
                                          ),
                                        ),
                                      ),
                            ),
                          );
                        },
                        childCount: displayedItems.length,
                      ),
                    ),
        ),
        if (!_loading)
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsetsDirectional.fromSTEB(16, 4, 16, 100),
              child: Container(
                padding:
                    const EdgeInsetsDirectional.symmetric(horizontal: 12, vertical: 10),
                decoration: BoxDecoration(
                  color: Theme.of(context).cardColor,
                  borderRadius: BorderRadius.circular(ZyntroRadii.card),
                ),
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    OutlinedButton(
                      onPressed: _page > 0 ? () => _goToPage(_page - 1) : null,
                      child: Text(isAr ? 'السابق' : 'Previous'),
                    ),
                    Text(
                      isAr
                          ? 'صفحة ${_page + 1} من $_totalPages'
                          : 'Page ${_page + 1} of $_totalPages',
                      style: TextStyle(
                        fontSize: 12,
                        color: muted,
                        fontFeatures: const [FontFeature.tabularFigures()],
                      ),
                    ),
                    OutlinedButton(
                      onPressed: _page + 1 < _totalPages
                          ? () => _goToPage(_page + 1)
                          : null,
                      child: Text(isAr ? 'التالي' : 'Next'),
                    ),
                  ],
                ),
              ),
            ),
          ),
      ],
    );
  }
}

class _FilterChipButton extends StatelessWidget {
  const _FilterChipButton({
    required this.label,
    required this.selected,
    required this.accent,
    required this.raised,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final Color accent;
  final Color raised;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.button),
      child: Container(
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 12, vertical: 7),
        decoration: BoxDecoration(
          color: selected ? accent : raised,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
            color: selected
                ? Colors.white
                : (isDark ? ZyntroColors.darkText : ZyntroColors.lightText),
          ),
        ),
      ),
    );
  }
}

class _SubChipButton extends StatelessWidget {
  const _SubChipButton({
    required this.label,
    required this.selected,
    required this.accent,
    required this.raised,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final Color accent;
  final Color raised;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.button),
      child: Container(
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 10, vertical: 6),
        decoration: BoxDecoration(
          color: selected ? accent.withValues(alpha: isDark ? 0.18 : 0.12) : raised,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 11.5,
            fontWeight: selected ? FontWeight.w600 : FontWeight.w400,
            color: selected
                ? accent
                : (isDark ? ZyntroColors.darkText : ZyntroColors.lightText),
          ),
        ),
      ),
    );
  }
}
