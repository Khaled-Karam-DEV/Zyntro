import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/staggered_fade_in.dart';
import '../../shared/widgets/zyntro_category_card.dart';
import '../../shared/widgets/zyntro_product_card.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../cart/cart_action_helper.dart';
import '../comparison/compare_toggle_helper.dart';
import '../delivery/location_picker_bar.dart';
import '../products/product_detail_screen.dart';
import '../search/search_screen.dart';

const List<({String slug, String name})> _brandShopItems = [
  (slug: 'samsung', name: 'Samsung'),
  (slug: 'apple', name: 'Apple'),
  (slug: 'lg', name: 'LG'),
  (slug: 'sony', name: 'Sony'),
  (slug: 'asus', name: 'ASUS'),
  (slug: 'xiaomi', name: 'Xiaomi'),
  (slug: 'tornado', name: 'Tornado'),
  (slug: 'sonos', name: 'Sonos'),
  (slug: 'bosch', name: 'Bosch'),
  (slug: 'hp', name: 'HP'),
];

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
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final accentSoft = isDark ? ZyntroColors.accentSoftDark : ZyntroColors.accentSoftLight;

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
        // B.TECH Sticky Header with Nano Banana Logo + Pill Search + Delivery Bar
        SliverAppBar(
          pinned: true,
          floating: false,
          toolbarHeight: 152,
          automaticallyImplyLeading: false,
          backgroundColor: Theme.of(context).cardColor,
          surfaceTintColor: Colors.transparent,
          bottom: PreferredSize(
            preferredSize: const Size.fromHeight(1),
            child: Container(height: 1, color: borderColor),
          ),
          flexibleSpace: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 16, 10),
            child: Column(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Row(
                  children: [
                    Image.asset(
                      isDark
                          ? 'assets/images/brand/zyntro-logo-dark.png'
                          : 'assets/images/brand/zyntro-logo-light.png',
                      key: const Key('home_brand_logo'),
                      height: 26,
                      fit: BoxFit.contain,
                      semanticLabel: 'Zyntro',
                    ),
                    const Spacer(),
                    InkWell(
                      key: const Key('locale_toggle_btn'),
                      onTap: appState.toggleLocale,
                      borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                        child: Text(
                          isAr ? 'EN' : 'عربي',
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w600,
                            color: textPrimary,
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 4),
                    Builder(
                      builder: (btnContext) {
                        return InkWell(
                          key: const Key('theme_toggle_btn'),
                          customBorder: const CircleBorder(),
                          onTap: () {
                            final box = btnContext.findRenderObject() as RenderBox?;
                            if (box != null && box.hasSize && onToggleTheme != null) {
                              final origin = box.localToGlobal(box.size.center(Offset.zero));
                              onToggleTheme(origin);
                            } else {
                              appState.toggleTheme();
                            }
                          },
                          child: Container(
                            width: 36,
                            height: 36,
                            decoration: BoxDecoration(
                              color: isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised,
                              shape: BoxShape.circle,
                            ),
                            child: Icon(
                              isDark ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
                              size: 18,
                              color: textPrimary,
                            ),
                          ),
                        );
                      },
                    ),
                  ],
                ),
                SizedBox(
                  height: 44,
                  child: TextField(
                    key: const Key('home_search_field'),
                    controller: _searchController,
                    focusNode: _searchFocusNode,
                    textInputAction: TextInputAction.search,
                    onTap: () => _openSearchScreen(),
                    onChanged: appState.setSearchQuery,
                    onSubmitted: (value) => _openSearchScreen(initialQuery: value),
                    cursorColor: accent,
                    decoration: InputDecoration(
                      hintText: isAr
                          ? 'بتدور على إيه؟'
                          : 'What are you looking for?',
                      hintStyle: TextStyle(fontSize: 13, color: muted),
                      prefixIcon: Icon(Icons.search_rounded, size: 20, color: textPrimary),
                      contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 14),
                    ),
                  ),
                ),
                const SizedBox(height: 6),
                DeliveryBar(
                  appState: appState,
                  apiClient: _api,
                  compact: true,
                ),
              ],
            ),
          ),
        ),

        // B.TECH Rounded 24px Espresso Hero Banner
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 14, 16, 6),
            child: Container(
              padding: const EdgeInsetsDirectional.all(22),
              decoration: BoxDecoration(
                color: ZyntroColors.utilityDark,
                borderRadius: BorderRadius.circular(ZyntroRadii.hero),
                gradient: const LinearGradient(
                  begin: AlignmentDirectional.topStart,
                  end: AlignmentDirectional.bottomEnd,
                  colors: [
                    Color(0xFF100400),
                    Color(0xFF281108),
                    Color(0xFF3E180A),
                  ],
                ),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    isAr ? 'مجموعة 2026' : '2026 collection',
                    style: const TextStyle(
                      fontSize: 11.5,
                      fontWeight: FontWeight.w700,
                      letterSpacing: 0.4,
                      color: ZyntroColors.primary,
                    ),
                  ),
                  const SizedBox(height: 10),
                  Text(
                    isAr ? 'تكنولوجيا أذكى.\nحياة أسهل.' : 'Smarter tech.\nElevated living.',
                    style: const TextStyle(
                      fontSize: 25,
                      fontWeight: FontWeight.w800,
                      height: 1.12,
                      letterSpacing: -0.4,
                      color: Colors.white,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    isAr
                        ? 'هواتف وشاشات 4K وأجهزة منزلية بتقسيط 0% وضمان رسمي.'
                        : 'Flagship phones, 4K OLED TVs and smart appliances with 0% installments.',
                    style: const TextStyle(fontSize: 12.5, color: Color(0xFFD6CEC9), height: 1.4),
                  ),
                  const SizedBox(height: 16),
                  Wrap(
                    spacing: 10,
                    runSpacing: 8,
                    children: [
                      ElevatedButton(
                        style: ElevatedButton.styleFrom(
                          backgroundColor: Colors.white,
                          foregroundColor: ZyntroColors.utilityDark,
                          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 10),
                        ),
                        onPressed: () => appState.setNavIndex(1),
                        child: Text(isAr ? 'تسوق الآن' : 'Shop flagships'),
                      ),
                      OutlinedButton(
                        style: OutlinedButton.styleFrom(
                          backgroundColor: Colors.transparent,
                          foregroundColor: Colors.white,
                          side: const BorderSide(color: Color(0x55FFFFFF)),
                          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
                        ),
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

        // Brand Shop Horizontal Circular Medallions (10 Real Logos)
        SliverToBoxAdapter(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 10),
                child: Text(
                  isAr ? 'تسوق حسب الماركة' : 'BRAND SHOP',
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w800,
                    letterSpacing: isAr ? 0 : 0.2,
                    color: textPrimary,
                  ),
                ),
              ),
              SizedBox(
                height: 82,
                child: ListView.separated(
                  padding: const EdgeInsetsDirectional.symmetric(horizontal: 16),
                  scrollDirection: Axis.horizontal,
                  itemCount: _brandShopItems.length,
                  separatorBuilder: (_, _) => const SizedBox(width: 12),
                  itemBuilder: (context, index) {
                    final brand = _brandShopItems[index];
                    return Semantics(
                      button: true,
                      label: brand.name,
                      child: InkWell(
                        onTap: () => _openSearchScreen(initialQuery: brand.name),
                        customBorder: const CircleBorder(),
                        child: Container(
                          width: 74,
                          height: 74,
                          padding: const EdgeInsets.all(10),
                          decoration: BoxDecoration(
                            color: Colors.white,
                            shape: BoxShape.circle,
                            border: Border.all(color: borderColor),
                          ),
                          child: Image.asset(
                            'assets/images/brands/${brand.slug}.png',
                            cacheWidth: 180,
                            fit: BoxFit.contain,
                            errorBuilder: (_, _, _) => Center(
                              child: Text(
                                brand.name,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 10,
                                  fontWeight: FontWeight.w800,
                                  color: ZyntroColors.lightText,
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    );
                  },
                ),
              ),
            ],
          ),
        ),

        // Flash Deals Header Row + Orange Pill
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 8),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        isAr ? 'عروض الفلاش' : 'Flash deals',
                        style: TextStyle(
                          fontSize: 16,
                          fontWeight: FontWeight.w800,
                          color: textPrimary,
                        ),
                      ),
                      Text(
                        isAr ? 'خصومات حتى 19% لفترة محدودة' : 'Up to 19% off limited stock',
                        style: TextStyle(fontSize: 11.5, color: muted),
                      ),
                    ],
                  ),
                ),
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                  decoration: BoxDecoration(
                    color: accentSoft,
                    borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                  ),
                  child: Text(
                    isAr ? 'لفترة محدودة' : 'Limited time',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: accent,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),

        // B.TECH Orange ZYNTRO CARE Promo Banner
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 8, 16, 6),
            child: Container(
              padding: const EdgeInsetsDirectional.all(18),
              decoration: BoxDecoration(
                color: ZyntroColors.primary,
                borderRadius: BorderRadius.circular(20),
              ),
              child: Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            const Icon(Icons.verified_user_outlined, size: 16, color: Colors.white),
                            const SizedBox(width: 6),
                            Text(
                              isAr ? 'زينترو كير' : 'ZYNTRO CARE',
                              style: const TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w800,
                                letterSpacing: 0.5,
                                color: Colors.white,
                              ),
                            ),
                          ],
                        ),
                        const SizedBox(height: 6),
                        Text(
                          isAr ? 'حماية وضمان لأجهزتك' : 'Device protection & care',
                          style: const TextStyle(
                            fontSize: 17,
                            fontWeight: FontWeight.w800,
                            color: Colors.white,
                          ),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          isAr
                              ? 'ضمان ممتد · توصيل سريع · تقسيط 0%'
                              : 'Official warranty · Fast delivery · 0% plans',
                          style: const TextStyle(fontSize: 11.5, color: Color(0xEEFFFFFF)),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(width: 10),
                  ElevatedButton(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.white,
                      foregroundColor: ZyntroColors.utilityDark,
                      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
                    ),
                    onPressed: () => appState.setNavIndex(1),
                    child: Text(isAr ? 'استكشف' : 'Explore'),
                  ),
                ],
              ),
            ),
          ),
        ),

        // Portrait B.TECH Category Carousel
        SliverToBoxAdapter(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 10),
                child: Text(
                  isAr ? 'تصفح حسب القسم' : 'Browse categories',
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w800,
                    color: textPrimary,
                  ),
                ),
              ),
              SizedBox(
                height: 164,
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

        // Trending Products Grid
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 20, 16, 10),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  isAr ? 'الأكثر مبيعاً الآن' : 'Trending products',
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w800,
                    color: textPrimary,
                  ),
                ),
                InkWell(
                  onTap: () => appState.setNavIndex(1),
                  borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                    decoration: BoxDecoration(
                      color: isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised,
                      borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                    ),
                    child: Text(
                      isAr ? 'عرض الكل' : 'View all',
                      style: TextStyle(
                        fontSize: 11.5,
                        fontWeight: FontWeight.w600,
                        color: textPrimary,
                      ),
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
                  childAspectRatio: 0.60,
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
                            : () => handleProductCompareToggle(
                                  context,
                                  appState: appState,
                                  product: product,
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
                        isWishlisted: appState.isWishlisted(product.id),
                        onWishlistTap: () => handleToggleProductWishlist(
                          context,
                          appState: appState,
                          api: _api,
                          product: product,
                        ),
                        onAddToCart: () => handleAddProductToCart(
                          context,
                          appState: appState,
                          api: _api,
                          product: product,
                        ),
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
