import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/staggered_fade_in.dart';
import '../../shared/widgets/zyntro_product_card.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../products/product_detail_screen.dart';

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
  String? _selectedBrandSlug;
  String _selectedSlug = 'all';
  String _sort = 'featured';
  int _page = 0;
  int _totalPages = 1;
  int _totalItems = 0;
  int _requestSeq = 0;
  bool _loading = true;
  bool _usingFallback = false;
  String? _lastLocale;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _lastLocale = widget.appState.locale.languageCode;
    _selectedSlug = widget.appState.selectedCategorySlug;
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
      _selectedBrandSlug = null;
      _page = 0;
      _loadMenuAndItems();
    } else if (incomingSlug != _selectedSlug) {
      _selectedSlug = incomingSlug;
      _selectedBrandSlug = null;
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

  PagedProductsResult _buildFallbackItems(String slug, int page) {
    final kindBySlug = <String, List<HardwareKind>>{
      'phones': [HardwareKind.smartphone, HardwareKind.smartwatch],
      'laptops': [HardwareKind.laptop],
      'tvs': [HardwareKind.tv],
      'appliances': [HardwareKind.appliance],
      'audio': [HardwareKind.audio, HardwareKind.speaker],
      'gaming': [HardwareKind.gaming],
    };
    final activeDept = _findParentDepartment(slug);
    final allowed =
        slug == 'all' ? null : (kindBySlug[activeDept?.slug ?? slug]);
    final filtered = allowed == null
        ? mockProducts
        : mockProducts.where((p) => allowed.contains(p.kind)).toList();
    final totalPages =
        filtered.isEmpty ? 1 : ((filtered.length - 1) ~/ _pageSize) + 1;
    final safePage = page.clamp(0, totalPages - 1);
    final start = safePage * _pageSize;
    final end = (start + _pageSize).clamp(0, filtered.length);
    return PagedProductsResult(
      items: filtered.sublist(start, end),
      page: safePage,
      size: _pageSize,
      totalItems: filtered.length,
      totalPages: totalPages,
      hasNext: safePage + 1 < totalPages,
      hasPrevious: safePage > 0,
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

    setState(() => _loading = true);

    // Fetch live MongoDB brands & resolved spec template alongside items without blocking offline fallback.
    unawaited(_loadCatalogMetadata(slug, locale, seq));

    try {
      PagedProductsResult result;
      try {
        result = await _api.fetchProducts(
          categorySlug: slug == 'all' ? null : slug,
          brandSlug: _selectedBrandSlug,
          sort: _sort,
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
        _items = result.items;
        _usingFallback = false;
        _totalPages = result.totalPages < 1 ? 1 : result.totalPages;
        _totalItems = result.totalItems;
        _loading = false;
      });
    } catch (_) {
      if (!mounted || seq != _requestSeq) return;
      final fallback = _buildFallbackItems(slug, _page);
      setState(() {
        _items = fallback.items;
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

  void _selectSlug(String slug) {
    if (_selectedSlug == slug && _page == 0 && _selectedBrandSlug == null) return;
    widget.appState.setSelectedCategorySlug(slug);
    setState(() {
      _selectedSlug = slug;
      _selectedBrandSlug = null;
      _page = 0;
    });
    _loadItems();
  }

  void _goToPage(int nextPage) {
    if (nextPage < 0 || nextPage >= _totalPages) return;
    setState(() => _page = nextPage);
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
    final selectedBrand = _brands
        .where((b) => b.slug == _selectedBrandSlug)
        .cast<CatalogBrandItem?>()
        .firstWhere((_) => true, orElse: () => null);
    final displayedItems = (_usingFallback && selectedBrand != null)
        ? _items.where((p) {
            final brandLower = p.brand.toLowerCase();
            return brandLower == selectedBrand.slug.toLowerCase() ||
                brandLower == selectedBrand.name.toLowerCase();
          }).toList()
        : _items;
    final specTemplate = _categoryDetail?.resolvedSpecTemplate;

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
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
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
                if (_brands.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  SizedBox(
                    height: 30,
                    child: ListView(
                      scrollDirection: Axis.horizontal,
                      children: [
                        _SubChipButton(
                          label: isAr ? 'كل الماركات' : 'All brands',
                          selected: _selectedBrandSlug == null,
                          accent: accent,
                          raised: raised,
                          onTap: () {
                            setState(() {
                              _selectedBrandSlug = null;
                              _page = 0;
                            });
                            _loadItems();
                          },
                        ),
                        const SizedBox(width: 8),
                        for (final brand in _brands) ...[
                          _SubChipButton(
                            label: brand.name,
                            selected: _selectedBrandSlug == brand.slug,
                            accent: accent,
                            raised: raised,
                            onTap: () {
                              setState(() {
                                _selectedBrandSlug =
                                    _selectedBrandSlug == brand.slug ? null : brand.slug;
                                _page = 0;
                              });
                              _loadItems();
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
                      ]) ...[
                        _SubChipButton(
                          label: opt.$2,
                          selected: _sort == opt.$1,
                          accent: accent,
                          raised: raised,
                          onTap: () {
                            setState(() {
                              _sort = opt.$1;
                              _page = 0;
                            });
                            _loadItems();
                          },
                        ),
                        const SizedBox(width: 8),
                      ],
                    ],
                  ),
                ),
                if (specTemplate != null && specTemplate.fields.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  Text(
                    isAr
                        ? 'قالب المواصفات: ${specTemplate.name}'
                        : 'Spec template: ${specTemplate.name}',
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
                      itemCount: specTemplate.fields.take(6).length,
                      separatorBuilder: (_, _) => Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 6),
                        child: Text('·', style: TextStyle(fontSize: 11.5, color: muted)),
                      ),
                      itemBuilder: (context, index) {
                        final field = specTemplate.fields[index];
                        return Text(
                          field.unit == null
                              ? field.label
                              : '${field.label} (${field.unit})',
                          style: TextStyle(fontSize: 11.5, color: muted),
                        );
                      },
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
