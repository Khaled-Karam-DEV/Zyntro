import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/staggered_fade_in.dart';
import '../../shared/widgets/zyntro_hardware_icon.dart';
import '../../shared/widgets/zyntro_product_card.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../comparison/compare_toggle_helper.dart';
import '../products/product_detail_screen.dart';
import 'active_filter_chips.dart';
import 'dynamic_filter_sheet.dart';
import 'search_fallback.dart';

class SearchScreen extends StatefulWidget {
  const SearchScreen({
    super.key,
    required this.appState,
    this.apiClient,
    this.initialQuery = '',
    this.initialCategorySlug,
    this.initialBrandSlug,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;
  final String initialQuery;
  final String? initialCategorySlug;
  final String? initialBrandSlug;

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  static const int _pageSize = 12;

  late final ZyntroApiClient _api;
  late final bool _ownsClient;
  late final TextEditingController _controller;
  late final FocusNode _focusNode;

  Timer? _debounceTimer;
  int _suggestSeq = 0;
  int _searchSeq = 0;

  late SearchFilterParams _filters;
  SearchSuggestResultModel? _suggestions;
  SearchResultModel? _result;

  bool _showSuggestions = true;
  bool _loadingSuggest = false;
  bool _loadingResults = false;
  bool _usingOfflineFallback = false;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _controller = TextEditingController(text: widget.initialQuery);
    _focusNode = FocusNode();

    final trimmedInit = widget.initialQuery.trim();
    final hasInitCat = widget.initialCategorySlug != null &&
        widget.initialCategorySlug!.trim().isNotEmpty &&
        widget.initialCategorySlug != 'all';
    final hasInitBrand =
        widget.initialBrandSlug != null && widget.initialBrandSlug!.trim().isNotEmpty;

    _filters = SearchFilterParams(
      query: trimmedInit.isEmpty ? null : trimmedInit,
      category: hasInitCat ? widget.initialCategorySlug!.trim() : null,
      brands: hasInitBrand ? [widget.initialBrandSlug!.trim()] : const [],
      locale: widget.appState.locale.languageCode,
      size: _pageSize,
    );

    if (trimmedInit.isNotEmpty) {
      widget.appState.addRecentSearch(trimmedInit);
    }

    if (trimmedInit.isNotEmpty || hasInitCat || hasInitBrand) {
      _showSuggestions = false;
      _performSearch();
    }
  }

  @override
  void dispose() {
    _debounceTimer?.cancel();
    _controller.dispose();
    _focusNode.dispose();
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  void _onQueryChanged(String value) {
    _debounceTimer?.cancel();
    final trimmed = value.trim();
    setState(() {
      _showSuggestions = true;
      if (trimmed.isEmpty) {
        _suggestSeq++;
        _suggestions = null;
        _loadingSuggest = false;
      } else {
        _loadingSuggest = true;
      }
    });

    if (trimmed.isEmpty) return;

    _debounceTimer = Timer(const Duration(milliseconds: 250), () {
      _fetchSuggestions(trimmed);
    });
  }

  Future<void> _fetchSuggestions(String query) async {
    final seq = ++_suggestSeq;
    final locale = widget.appState.locale.languageCode;
    final isAr = widget.appState.isArabic;

    SearchSuggestResultModel next;
    try {
      next = await _api.fetchSearchSuggestions(
        query: query,
        locale: locale,
        limit: 6,
      );
    } catch (_) {
      next = suggestFromMockCatalog(
        query,
        isArabic: isAr,
        limit: 6,
      );
    }

    if (!mounted || seq != _suggestSeq) return;
    setState(() {
      _suggestions = next;
      _loadingSuggest = false;
    });
  }

  void _clearSearchInput() {
    _debounceTimer?.cancel();
    _suggestSeq++;
    _controller.clear();
    setState(() {
      _suggestions = null;
      _loadingSuggest = false;
      _showSuggestions = true;
      _filters = _filters.copyWith(clearQuery: true, clearSort: true, page: 0);
    });
    _focusNode.requestFocus();
  }

  void _submitQuery(String raw) {
    _debounceTimer?.cancel();
    _suggestSeq++;
    final q = raw.trim();
    if (_controller.text != q) {
      _controller.text = q;
      _controller.selection = TextSelection.collapsed(offset: q.length);
    }
    if (q.isNotEmpty) {
      widget.appState.addRecentSearch(q);
    }
    _focusNode.unfocus();
    setState(() {
      _showSuggestions = false;
      _filters = _filters.copyWith(
        query: q,
        clearQuery: q.isEmpty,
        clearSort: true,
        page: 0,
      );
    });
    _performSearch();
  }

  void _applyCategorySuggestion(String slug) {
    _debounceTimer?.cancel();
    _suggestSeq++;
    _focusNode.unfocus();
    setState(() {
      _showSuggestions = false;
      _filters = _filters.withCategory(slug).copyWith(
        clearQuery: _controller.text.trim().isEmpty,
      );
    });
    _performSearch();
  }

  void _applyBrandSuggestion(String slug) {
    _debounceTimer?.cancel();
    _suggestSeq++;
    _focusNode.unfocus();
    final nextBrands = List<String>.from(_filters.brands);
    if (!nextBrands.contains(slug)) {
      nextBrands.add(slug);
    }
    setState(() {
      _showSuggestions = false;
      _filters = _filters.copyWith(
        brands: nextBrands,
        clearQuery: _controller.text.trim().isEmpty,
        page: 0,
      );
    });
    _performSearch();
  }

  Future<void> _performSearch() async {
    final seq = ++_searchSeq;
    final params = _filters.copyWith(locale: widget.appState.locale.languageCode);
    setState(() => _loadingResults = true);

    try {
      final result = await _api.searchProducts(params);
      if (!mounted || seq != _searchSeq) return;
      setState(() {
        _result = result;
        _usingOfflineFallback = false;
        _loadingResults = false;
      });
    } catch (_) {
      if (!mounted || seq != _searchSeq) return;
      final fallback = filterMockCatalog(
        params,
        isArabic: widget.appState.isArabic,
      );
      setState(() {
        _result = fallback;
        _usingOfflineFallback = true;
        _loadingResults = false;
      });
    }
  }

  Future<void> _openFilterSheet() async {
    final currentFacets = _result?.facets ??
        filterMockCatalog(
          _filters,
          isArabic: widget.appState.isArabic,
        ).facets;

    final updated = await showDynamicFilterSheet(
      context: context,
      initialParams: _filters,
      facets: currentFacets,
      isArabic: widget.appState.isArabic,
      showCategories: true,
    );
    if (!mounted || updated == null) return;
    setState(() {
      _showSuggestions = false;
      _filters = updated.copyWith(page: 0);
    });
    _performSearch();
  }

  void _updateFilters(SearchFilterParams next) {
    setState(() {
      _showSuggestions = false;
      _filters = next;
    });
    _performSearch();
  }

  String _sortLabel(String sort, bool isAr) {
    switch (sort) {
      case 'relevance':
        return isAr ? 'الأكثر صلة' : 'Relevance';
      case 'featured':
        return isAr ? 'المميزة' : 'Featured';
      case 'price_asc':
        return isAr ? 'السعر: الأقل' : 'Price: Low to High';
      case 'price_desc':
        return isAr ? 'السعر: الأعلى' : 'Price: High to Low';
      case 'rating_desc':
        return isAr ? 'الأعلى تقييماً' : 'Top Rated';
      case 'newest':
        return isAr ? 'الأحدث' : 'Newest';
      default:
        return isAr ? 'المميزة' : 'Featured';
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;

    return Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: Scaffold(
        body: SafeArea(
          bottom: false,
          child: Column(
            children: [
              // Sticky search app bar
              Container(
                color: Theme.of(context).cardColor,
                padding: const EdgeInsetsDirectional.fromSTEB(8, 10, 12, 10),
                child: Row(
                  children: [
                    IconButton(
                      key: const Key('search_back_btn'),
                      onPressed: () => Navigator.of(context).pop(),
                      icon: const Icon(Icons.arrow_back_rounded),
                    ),
                    Expanded(
                      child: SizedBox(
                        height: 44,
                        child: TextField(
                          key: const Key('search_screen_input'),
                          controller: _controller,
                          focusNode: _focusNode,
                          autofocus: _showSuggestions,
                          textInputAction: TextInputAction.search,
                          onChanged: _onQueryChanged,
                          onSubmitted: _submitQuery,
                          onTap: () {
                            if (!_showSuggestions) {
                              setState(() => _showSuggestions = true);
                              final trimmed = _controller.text.trim();
                              if (trimmed.isNotEmpty && _suggestions == null) {
                                _fetchSuggestions(trimmed);
                              }
                            }
                          },
                          decoration: InputDecoration(
                            hintText: isAr
                                ? 'ابحث عن منتجات، ماركات، أقسام...'
                                : 'Search products, brands, categories...',
                            hintStyle: TextStyle(fontSize: 13, color: muted),
                            prefixIcon: const Icon(Icons.search_rounded, size: 20),
                            suffixIcon: _controller.text.isNotEmpty
                                ? IconButton(
                                    key: const Key('search_clear_btn'),
                                    onPressed: _clearSearchInput,
                                    icon: const Icon(Icons.close_rounded, size: 18),
                                  )
                                : null,
                            contentPadding:
                                const EdgeInsetsDirectional.symmetric(horizontal: 12),
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              Expanded(
                child: _showSuggestions
                    ? _buildSuggestionsView(isAr, isDark, muted, accent, raised)
                    : _buildResultsView(isAr, isDark, muted, accent, raised),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildSuggestionsView(
    bool isAr,
    bool isDark,
    Color muted,
    Color accent,
    Color raised,
  ) {
    final trimmed = _controller.text.trim();
    final currency = isAr ? 'ج.م' : 'EGP';

    if (trimmed.isEmpty) {
      final recents = widget.appState.recentSearches;
      return ListView(
        padding: const EdgeInsetsDirectional.fromSTEB(16, 16, 16, 32),
        children: [
          if (recents.isNotEmpty) ...[
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  isAr ? 'عمليات البحث الأخيرة' : 'Recent searches',
                  style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700),
                ),
                TextButton(
                  onPressed: () => setState(widget.appState.clearRecentSearches),
                  child: Text(isAr ? 'مسح الكل' : 'Clear'),
                ),
              ],
            ),
            const SizedBox(height: 6),
            for (final q in recents)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: Icon(Icons.history_rounded, size: 20, color: muted),
                title: Text(q, style: const TextStyle(fontSize: 14)),
                trailing: IconButton(
                  onPressed: () => setState(() => widget.appState.removeRecentSearch(q)),
                  icon: Icon(Icons.close_rounded, size: 18, color: muted),
                ),
                onTap: () => _submitQuery(q),
              ),
            const SizedBox(height: 16),
          ],
          Text(
            isAr ? 'تصفح سريع' : 'Quick categories',
            style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final cat in mockCategories)
                ActionChip(
                  backgroundColor: raised,
                  side: BorderSide.none,
                  label: Text(isAr ? cat.nameAr : cat.nameEn),
                  onPressed: () => _applyCategorySuggestion(cat.id),
                ),
            ],
          ),
        ],
      );
    }

    final suggest = _suggestions;
    return ListView(
      padding: const EdgeInsetsDirectional.fromSTEB(16, 12, 16, 32),
      children: [
        InkWell(
          key: const Key('search_submit_query_row'),
          onTap: () => _submitQuery(trimmed),
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
          child: Container(
            padding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 12),
            decoration: BoxDecoration(
              color: Theme.of(context).cardColor,
              borderRadius: BorderRadius.circular(ZyntroRadii.card),
            ),
            child: Row(
              children: [
                Icon(Icons.search_rounded, size: 18, color: accent),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    isAr ? 'البحث عن "$trimmed"' : 'Search for "$trimmed"',
                    style: TextStyle(
                      fontSize: 13.5,
                      fontWeight: FontWeight.w600,
                      color: accent,
                    ),
                  ),
                ),
                Icon(
                  isAr ? Icons.arrow_back_rounded : Icons.arrow_forward_rounded,
                  size: 16,
                  color: accent,
                ),
              ],
            ),
          ),
        ),
        if (_loadingSuggest)
          const Padding(
            padding: EdgeInsets.symmetric(vertical: 16),
            child: Column(
              children: [
                ZyntroSkeletonBox(height: 44, width: double.infinity, borderRadius: 12),
                SizedBox(height: 10),
                ZyntroSkeletonBox(height: 44, width: double.infinity, borderRadius: 12),
              ],
            ),
          ),
        if (!_loadingSuggest && suggest != null) ...[
          if (suggest.categories.isNotEmpty) ...[
            const SizedBox(height: 16),
            Text(
              isAr ? 'الأقسام' : 'Categories',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: muted),
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final cat in suggest.categories)
                  ActionChip(
                    backgroundColor: raised,
                    side: BorderSide.none,
                    avatar: Icon(Icons.grid_view_rounded, size: 15, color: accent),
                    label: Text(cat.name),
                    onPressed: () => _applyCategorySuggestion(cat.slug),
                  ),
              ],
            ),
          ],
          if (suggest.brands.isNotEmpty) ...[
            const SizedBox(height: 16),
            Text(
              isAr ? 'الماركات' : 'Brands',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: muted),
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final brand in suggest.brands)
                  ActionChip(
                    backgroundColor: raised,
                    side: BorderSide.none,
                    avatar: Icon(Icons.verified_outlined, size: 15, color: accent),
                    label: Text('${brand.name} (${brand.productCount})'),
                    onPressed: () => _applyBrandSuggestion(brand.slug),
                  ),
              ],
            ),
          ],
          if (suggest.products.isNotEmpty) ...[
            const SizedBox(height: 16),
            Text(
              isAr ? 'المنتجات' : 'Products',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: muted),
            ),
            const SizedBox(height: 8),
            for (final item in suggest.products)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: InkWell(
                  onTap: () {
                    Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => ProductDetailScreen(
                          slug: item.slug,
                          appState: widget.appState,
                          apiClient: _api,
                        ),
                      ),
                    );
                  },
                  borderRadius: BorderRadius.circular(ZyntroRadii.card),
                  child: Container(
                    padding: const EdgeInsetsDirectional.all(10),
                    decoration: BoxDecoration(
                      color: Theme.of(context).cardColor,
                      borderRadius: BorderRadius.circular(ZyntroRadii.card),
                    ),
                    child: Row(
                      children: [
                        Container(
                          width: 48,
                          height: 48,
                          decoration: BoxDecoration(
                            color: raised,
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: ClipRRect(
                            borderRadius: BorderRadius.circular(10),
                            child: item.primaryImageUrl != null &&
                                    item.primaryImageUrl!.isNotEmpty
                                ? Image.network(
                                    item.primaryImageUrl!,
                                    fit: BoxFit.contain,
                                    errorBuilder: (_, _, _) => const Center(
                                      child: ZyntroHardwareIcon(
                                        kind: HardwareKind.smartphone,
                                        size: 22,
                                      ),
                                    ),
                                  )
                                : const Center(
                                    child: ZyntroHardwareIcon(
                                      kind: HardwareKind.smartphone,
                                      size: 22,
                                    ),
                                  ),
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                item.name,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 13,
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                              const SizedBox(height: 2),
                              Text(
                                item.categoryName.isNotEmpty
                                    ? '${item.brandName} · ${item.categoryName}'
                                    : item.brandName,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: TextStyle(fontSize: 11.5, color: muted),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(width: 8),
                        Column(
                          crossAxisAlignment: CrossAxisAlignment.end,
                          children: [
                            Text(
                              '${formatEgp(item.minPrice)} $currency',
                              textDirection: TextDirection.ltr,
                              style: const TextStyle(
                                fontSize: 12.5,
                                fontWeight: FontWeight.w700,
                                fontFeatures: [FontFeature.tabularFigures()],
                              ),
                            ),
                            if (item.discountPercent != null && item.discountPercent! > 0)
                              Text(
                                '-${item.discountPercent}%',
                                textDirection: TextDirection.ltr,
                                style: TextStyle(
                                  fontSize: 10.5,
                                  fontWeight: FontWeight.w700,
                                  color: accent,
                                ),
                              ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ],
          if (suggest.products.isEmpty &&
              suggest.categories.isEmpty &&
              suggest.brands.isEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 24),
              child: Center(
                child: Text(
                  isAr ? 'لا توجد اقتراحات مطابقة' : 'No instant suggestions found',
                  style: TextStyle(fontSize: 13, color: muted),
                ),
              ),
            ),
        ],
      ],
    );
  }

  Widget _buildResultsView(
    bool isAr,
    bool isDark,
    Color muted,
    Color accent,
    Color raised,
  ) {
    final result = _result;
    final facets = result?.facets ?? const SearchFacetsModel();
    final activeFilterCount = _filters.countActiveFilters(includeCategory: true);
    final items = result?.items ?? const <ProductModel>[];
    final currentPage = result?.page ?? _filters.page;
    final totalPages = (result?.totalPages ?? 1) < 1 ? 1 : (result?.totalPages ?? 1);
    final totalItems = result?.totalItems ?? 0;

    return CustomScrollView(
      slivers: [
        SliverToBoxAdapter(
          child: Container(
            color: Theme.of(context).cardColor,
            padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 16, 12),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (_usingOfflineFallback)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 8),
                    child: Container(
                      width: double.infinity,
                      padding: const EdgeInsetsDirectional.symmetric(
                        horizontal: 10,
                        vertical: 6,
                      ),
                      decoration: BoxDecoration(
                        color: raised,
                        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      ),
                      child: Text(
                        isAr
                            ? 'وضع عدم الاتصال — عرض نتائج محلية'
                            : 'Offline mode — showing local catalog matches',
                        style: TextStyle(fontSize: 11.5, color: muted),
                      ),
                    ),
                  ),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        isAr ? '$totalItems نتيجة' : '$totalItems results',
                        style: TextStyle(
                          fontSize: 12.5,
                          fontWeight: FontWeight.w600,
                          color: muted,
                          fontFeatures: const [FontFeature.tabularFigures()],
                        ),
                      ),
                    ),
                    PopupMenuButton<String>(
                      key: const Key('search_sort_btn'),
                      initialValue: _filters.effectiveSort,
                      onSelected: (value) {
                        _updateFilters(_filters.copyWith(sort: value, page: 0));
                      },
                      itemBuilder: (context) => [
                        for (final opt in const [
                          'relevance',
                          'featured',
                          'price_asc',
                          'price_desc',
                          'rating_desc',
                          'newest',
                        ])
                          PopupMenuItem<String>(
                            value: opt,
                            child: Text(_sortLabel(opt, isAr)),
                          ),
                      ],
                      child: Container(
                        padding: const EdgeInsetsDirectional.symmetric(
                          horizontal: 10,
                          vertical: 7,
                        ),
                        decoration: BoxDecoration(
                          color: raised,
                          borderRadius: BorderRadius.circular(ZyntroRadii.button),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            const Icon(Icons.swap_vert_rounded, size: 15),
                            const SizedBox(width: 4),
                            Text(
                              _sortLabel(_filters.effectiveSort, isAr),
                              style: const TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    InkWell(
                      key: const Key('search_filter_btn'),
                      onTap: _openFilterSheet,
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      child: Container(
                        padding: const EdgeInsetsDirectional.symmetric(
                          horizontal: 12,
                          vertical: 7,
                        ),
                        decoration: BoxDecoration(
                          color: activeFilterCount > 0 ? accent : raised,
                          borderRadius: BorderRadius.circular(ZyntroRadii.button),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Icon(
                              Icons.tune_rounded,
                              size: 15,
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
                if (activeFilterCount > 0) ...[
                  const SizedBox(height: 10),
                  ActiveFilterChips(
                    params: _filters,
                    facets: facets,
                    isArabic: isAr,
                    showCategoryChip: true,
                    onChanged: _updateFilters,
                  ),
                ],
              ],
            ),
          ),
        ),
        SliverPadding(
          padding: EdgeInsetsDirectional.fromSTEB(
            16,
            16,
            16,
            _loadingResults ? 48 : 16,
          ),
          sliver: SliverLayoutBuilder(
            builder: (context, constraints) {
              final width = constraints.crossAxisExtent;
              final crossAxisCount = width >= 900 ? 4 : (width >= 600 ? 3 : 2);
              if (_loadingResults) {
                return SliverToBoxAdapter(
                  child: ZyntroProductGridSkeleton(
                    itemCount: crossAxisCount * 2,
                    crossAxisCount: crossAxisCount,
                  ),
                );
              }
              if (items.isEmpty) {
                return SliverToBoxAdapter(
                  child: Container(
                    padding: const EdgeInsetsDirectional.all(24),
                    decoration: BoxDecoration(
                      color: Theme.of(context).cardColor,
                      borderRadius: BorderRadius.circular(ZyntroRadii.card),
                    ),
                    child: Column(
                      children: [
                        Icon(Icons.search_off_rounded, size: 42, color: muted),
                        const SizedBox(height: 10),
                        Text(
                          isAr
                              ? 'لا توجد منتجات تطابق بحثك'
                              : 'No products match your search.',
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        const SizedBox(height: 12),
                        OutlinedButton(
                          onPressed: () {
                            _controller.clear();
                            _updateFilters(
                              _filters.clearFilters(
                                keepQuery: false,
                                keepCategory: false,
                              ),
                            );
                          },
                          child: Text(isAr ? 'إعادة ضبط البحث' : 'Reset search'),
                        ),
                      ],
                    ),
                  ),
                );
              }
              return SliverGrid(
                gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: crossAxisCount,
                  crossAxisSpacing: 12,
                  mainAxisSpacing: 12,
                  childAspectRatio: 0.58,
                ),
                delegate: SliverChildBuilderDelegate(
                  (context, index) {
                    final product = items[index];
                    return StaggeredFadeIn(
                      key: ValueKey('search-$currentPage-${product.id}'),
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
                  childCount: items.length,
                ),
              );
            },
          ),
        ),
        if (!_loadingResults && items.isNotEmpty)
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsetsDirectional.fromSTEB(16, 4, 16, 32),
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
                      onPressed: currentPage > 0
                          ? () => _updateFilters(
                                _filters.copyWith(page: currentPage - 1),
                              )
                          : null,
                      child: Text(isAr ? 'السابق' : 'Previous'),
                    ),
                    Text(
                      isAr
                          ? 'صفحة ${currentPage + 1} من $totalPages'
                          : 'Page ${currentPage + 1} of $totalPages',
                      style: TextStyle(
                        fontSize: 12,
                        color: muted,
                        fontFeatures: const [FontFeature.tabularFigures()],
                      ),
                    ),
                    OutlinedButton(
                      onPressed: currentPage + 1 < totalPages
                          ? () => _updateFilters(
                                _filters.copyWith(page: currentPage + 1),
                              )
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
