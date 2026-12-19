import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/staggered_fade_in.dart';
import '../../shared/widgets/zyntro_category_card.dart';
import '../../shared/widgets/zyntro_product_card.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../comparison/compare_toggle_helper.dart';
import '../products/product_detail_screen.dart';
import '../search/search_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({
    super.key,
    required this.appState,
    this.onToggleTheme,
    this.apiClient,
  });

  final AppState appState;
  final ValueChanged<Offset>? onToggleTheme;
  final ZyntroApiClient? apiClient;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsClient;
  late final TextEditingController _searchController;
  late final FocusNode _searchFocusNode;
  List<ProductModel>? _liveFeatured;
  List<CategoryModel>? _liveCategories;
  bool _loadingFeatured = true;
  int _requestSeq = 0;
  String? _lastLocale;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _searchController = TextEditingController(text: widget.appState.searchQuery);
    _searchFocusNode = FocusNode();
    _lastLocale = widget.appState.locale.languageCode;
    _loadHomeData();
  }

  @override
  void didUpdateWidget(covariant HomeScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    final currentLocale = widget.appState.locale.languageCode;
    if (currentLocale != _lastLocale) {
      _lastLocale = currentLocale;
      _loadHomeData();
    }
  }

  @override
  void dispose() {
    _searchController.dispose();
    _searchFocusNode.dispose();
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  void _openSearchScreen({String? initialQuery}) {
    _searchFocusNode.unfocus();
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => SearchScreen(
          appState: widget.appState,
          apiClient: _api,
          initialQuery: initialQuery ?? _searchController.text,
        ),
      ),
    );
  }

  Future<void> _loadHomeData() async {
    final locale = widget.appState.locale.languageCode;
    final seq = ++_requestSeq;
    if (mounted && !_loadingFeatured) {
      setState(() => _loadingFeatured = true);
    }

    final productsFuture = _api
        .fetchProducts(featured: true, locale: locale, page: 0, size: 8)
        .then<PagedProductsResult?>((v) => v)
        .catchError((_) => null);
    final menuFuture = _api
        .fetchMegaMenu(locale)
        .catchError((_) => const <MegaMenuNodeItem>[]);

    final resProducts = await productsFuture;
    final resMenu = await menuFuture;
    if (!mounted || seq != _requestSeq) return;
    setState(() {
      if (resProducts != null && resProducts.items.isNotEmpty) {
        _liveFeatured = resProducts.items;
      }
      if (resMenu.isNotEmpty) {
        _liveCategories = resMenu
            .map(
              (node) => CategoryModel(
                id: node.slug,
                nameEn: node.name,
                nameAr: node.name,
                count: node.itemCount,
                kind: hardwareKindFromIconKey(node.iconKey),
              ),
            )
            .toList();
      }
      _loadingFeatured = false;
    });
  }

  @override
  Widget build(BuildContext context) {
    final appState = widget.appState;
    final onToggleTheme = widget.onToggleTheme;
    final isAr = appState.isArabic;
    final isDark = appState.isDark;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;

    final sourceProducts = _liveFeatured ?? mockProducts;
    final query = appState.searchQuery.trim().toLowerCase();
    final filtered = query.isEmpty
        ? sourceProducts
        : sourceProducts.where((p) {
            return p.titleEn.toLowerCase().contains(query) ||
                p.titleAr.toLowerCase().contains(query) ||
                p.brand.toLowerCase().contains(query);
          }).toList();
    final visibleProducts = filtered.isEmpty ? sourceProducts : filtered;

    return CustomScrollView(
      slivers: [
        // Dark Utility Strip
        SliverToBoxAdapter(
          child: Container(
            color: isDark ? ZyntroColors.darkSurface : ZyntroColors.utilityDark,
            padding: const EdgeInsetsDirectional.symmetric(horizontal: 16, vertical: 9),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Expanded(
                  child: Text(
                    isAr
                        ? 'تقسيط 0% حتى 36 شهراً · توصيل في نفس اليوم'
                        : 'Same-day delivery Cairo & Giza · 0% installments 36 mo',
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      color: ZyntroColors.darkText,
                      fontSize: 12,
                      fontWeight: FontWeight.w500,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                InkWell(
                  onTap: () => appState.setNavIndex(3),
                  child: Text(
                    appState.session != null
                        ? appState.session!.fullName.split(' ').first
                        : (isAr ? 'تسجيل الدخول' : 'Sign in'),
                    style: const TextStyle(
                      color: ZyntroColors.primaryDark,
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),

        // Sticky Compact Header + Search
        SliverAppBar(
          pinned: true,
          floating: false,
          toolbarHeight: 112,
          automaticallyImplyLeading: false,
          backgroundColor: Theme.of(context).cardColor,
          surfaceTintColor: Colors.transparent,
          flexibleSpace: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 16, 10),
            child: Column(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Row(
                  children: [
                    Container(
                      width: 34,
                      height: 34,
                      decoration: BoxDecoration(
                        color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                        borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      ),
                      child: Icon(
                        Icons.bolt_rounded,
                        color: isDark ? ZyntroColors.darkCanvas : Colors.white,
                        size: 19,
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          const Text(
                            'Zyntro',
                            style: TextStyle(fontSize: 16, fontWeight: FontWeight.w600, height: 1.1),
                          ),
                          Text(
                            isAr ? 'إلكترونيات وأجهزة منزلية' : 'Electronics & appliances',
                            style: TextStyle(fontSize: 10.5, color: muted, fontWeight: FontWeight.w500),
                          ),
                        ],
                      ),
                    ),
                    _HeaderChipButton(
                      key: const Key('locale_toggle_btn'),
                      onTap: appState.toggleLocale,
                      child: Text(
                        isAr ? 'EN' : 'AR',
                        style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w600),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Builder(
                      builder: (btnContext) {
                        return _HeaderChipButton(
                          key: const Key('theme_toggle_btn'),
                          onTap: () {
                            final box = btnContext.findRenderObject() as RenderBox?;
                            if (box != null && box.hasSize && onToggleTheme != null) {
                              final origin = box.localToGlobal(box.size.center(Offset.zero));
                              onToggleTheme(origin);
                            } else {
                              appState.toggleTheme();
                            }
                          },
                          child: Icon(
                            isDark ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
                            size: 16,
                            color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                          ),
                        );
                      },
                    ),
                  ],
                ),
                SizedBox(
                  height: 42,
                  child: TextField(
                    key: const Key('home_search_field'),
                    controller: _searchController,
                    focusNode: _searchFocusNode,
                    textInputAction: TextInputAction.search,
                    onTap: () => _openSearchScreen(),
                    onChanged: appState.setSearchQuery,
                    onSubmitted: (value) => _openSearchScreen(initialQuery: value),
                    decoration: InputDecoration(
                      hintText: isAr
                          ? 'ابحث عن شاشات، موبايلات، لابتوب...'
                          : 'Search TVs, phones, laptops, PS5...',
                      hintStyle: TextStyle(fontSize: 12.5, color: muted),
                      prefixIcon: const Icon(Icons.search_rounded, size: 19),
                      contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 12),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),

        // Inset 16px Mobile Hero Panel
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 16, 16, 8),
            child: Container(
              padding: const EdgeInsetsDirectional.all(18),
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.hero),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    isAr ? 'مجموعة 2026' : '2026 collection',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w600,
                      color: accent,
                    ),
                  ),
                  const SizedBox(height: 10),
                  Text(
                    isAr ? 'تكنولوجيا أذكى.\nحياة أسهل.' : 'Smarter tech.\nElevated living.',
                    style: const TextStyle(
                      fontSize: 23,
                      fontWeight: FontWeight.w600,
                      height: 1.16,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    isAr
                        ? 'هواتف وشاشات 4K وأجهزة منزلية بتقسيط 0% وضمان رسمي.'
                        : 'Flagship phones, 4K OLED TVs and smart appliances with 0% installments.',
                    style: TextStyle(fontSize: 12.5, color: muted, height: 1.4),
                  ),
                  const SizedBox(height: 14),
                  Row(
                    children: [
                      ElevatedButton(
                        onPressed: () => appState.setNavIndex(1),
                        child: Text(isAr ? 'تسوق الآن' : 'Shop flagships'),
                      ),
                      const SizedBox(width: 10),
                      OutlinedButton(
                        onPressed: () => appState.setNavIndex(3),
                        child: Text(isAr ? 'حسابي' : 'OTP sign in'),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ),

        // Quiet Neutral Flash Deals Header Row + Tabular Countdown Keycaps
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 8, 16, 6),
            child: Container(
              padding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 12),
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.panel),
              ),
              child: Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          isAr ? 'عروض الفلاش' : 'Flash deals',
                          style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600),
                        ),
                        Text(
                          isAr ? 'خصومات حتى 19% لفترة محدودة' : 'Up to 19% off limited stock',
                          style: TextStyle(fontSize: 11.5, color: muted),
                        ),
                      ],
                    ),
                  ),
                  Text(
                    isAr ? 'لفترة محدودة' : 'Limited time',
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: accent,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),

        // Horizontal 14px Category Carousel
        SliverToBoxAdapter(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsetsDirectional.fromSTEB(16, 14, 16, 10),
                child: Text(
                  isAr ? 'تصفح حسب القسم' : 'Browse categories',
                  style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
                ),
              ),
              SizedBox(
                height: 146,
                child: ListView.separated(
                  padding: const EdgeInsetsDirectional.symmetric(horizontal: 16),
                  scrollDirection: Axis.horizontal,
                  itemCount: (_liveCategories ?? mockCategories).length,
                  separatorBuilder: (_, _) => const SizedBox(width: 10),
                  itemBuilder: (context, index) {
                    final cat = (_liveCategories ?? mockCategories)[index];
                    return ZyntroCategoryCard(
                      category: cat,
                      isArabic: isAr,
                      onTap: () => appState.openCategory(cat.id),
                    );
                  },
                ),
              ),
            ],
          ),
        ),

        // Trending Products Responsive Grid
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 10),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  isAr ? 'الأكثر مبيعاً الآن' : 'Trending products',
                  style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
                ),
                InkWell(
                  onTap: () => appState.setNavIndex(1),
                  child: Text(
                    isAr ? 'عرض الكل' : 'View all',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w500,
                      color: accent,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),

        SliverPadding(
          padding: const EdgeInsetsDirectional.fromSTEB(16, 0, 16, 100),
          sliver: SliverLayoutBuilder(
            builder: (context, constraints) {
              final width = constraints.crossAxisExtent;
              final crossAxisCount = width >= 900 ? 4 : (width >= 600 ? 3 : 2);
              if (_loadingFeatured) {
                return SliverToBoxAdapter(
                  child: ZyntroProductGridSkeleton(
                    itemCount: crossAxisCount * 2,
                    crossAxisCount: crossAxisCount,
                  ),
                );
              }
              return SliverGrid(
                gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: crossAxisCount,
                  mainAxisSpacing: 12,
                  crossAxisSpacing: 12,
                  childAspectRatio: 0.62,
                ),
                delegate: SliverChildBuilderDelegate(
                  (context, index) {
                    final product = visibleProducts[index];
                    return StaggeredFadeIn(
                      key: ValueKey('home-${product.id}'),
                      index: index % 4,
                      child: ZyntroProductCard(
                        product: product,
                        isArabic: isAr,
                        inCompare: appState.isInCompare(product.slug),
                        onCompareTap: product.slug == null
                            ? null
                            : () => handleCompareToggle(
                                  context,
                                  appState: appState,
                                  item: CompareTrayItem(
                                    slug: product.slug!,
                                    name: isAr ? product.titleAr : product.titleEn,
                                    imageUrl: product.imageUrl,
                                    categorySlug: product.categorySlug ?? '',
                                    categoryName: product.categoryName ?? '',
                                    priceEgp: product.priceEgp,
                                  ),
                                ),
                        onTap: product.slug == null
                            ? null
                            : () => Navigator.of(context).push(
                                  MaterialPageRoute<void>(
                                    builder: (_) => ProductDetailScreen(
                                      slug: product.slug!,
                                      appState: appState,
                                      apiClient: _api,
                                    ),
                                  ),
                                ),
                        onAddToCart: () {
                          appState.addToCart();
                          ScaffoldMessenger.of(context).showSnackBar(
                            SnackBar(
                              content: Text(
                                '${isAr ? 'تمت الإضافة:' : 'Added to cart:'} ${isAr ? product.titleAr : product.titleEn}',
                              ),
                              duration: const Duration(seconds: 1),
                            ),
                          );
                        },
                      ),
                    );
                  },
                  childCount: visibleProducts.length,
                ),
              );
            },
          ),
        ),
      ],
    );
  }
}

class _HeaderChipButton extends StatelessWidget {
  const _HeaderChipButton({super.key, required this.onTap, required this.child});

  final VoidCallback onTap;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.button),
      child: Container(
        height: 36,
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 10),
        decoration: BoxDecoration(
          color: isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
        ),
        alignment: Alignment.center,
        child: child,
      ),
    );
  }
}
