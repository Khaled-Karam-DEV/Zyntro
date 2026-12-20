import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/zyntro_hardware_icon.dart';
import '../../shared/widgets/zyntro_skeleton.dart';
import '../comparison/compare_toggle_helper.dart';
import '../delivery/delivery_options_section.dart';
import '../delivery/location_picker_bar.dart';
import '../payment/installment_calculator_sheet.dart';
import '../payment/seller_offers_section.dart';
import '../../core/network/zyntro_payment_api.dart';

class ProductDetailScreen extends StatefulWidget {
  const ProductDetailScreen({
    super.key,
    required this.slug,
    required this.appState,
    this.apiClient,
  });

  final String slug;
  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<ProductDetailScreen> createState() => _ProductDetailScreenState();
}

class _ProductDetailScreenState extends State<ProductDetailScreen> {
  static const double _anchorBarHeight = 54.0;

  late final ZyntroApiClient _api;
  late final bool _ownsClient;

  ProductDetailModel? _detail;
  ProductReviewsPageModel? _reviewsPage;
  InstallmentCalculationModel? _installmentCalc;
  String? _selectedVariantId;
  int _galleryIndex = 0;
  int _activeTabIndex = 0;
  int _reviewPage = 0;
  int _loadSeq = 0;
  int _reviewsSeq = 0;
  int _installmentSeq = 0;
  bool _loading = true;
  bool _reviewsLoading = false;
  bool _error = false;
  bool _verifiedOnly = false;
  bool _programmaticScroll = false;

  Map<String, List<String>> _cachedOptionGroups = const {};
  List<({String label, String value, bool technical})> _cachedSpecRows = const [];

  final PageController _galleryController = PageController();
  final ScrollController _scrollController = ScrollController();

  final GlobalKey _overviewKey = GlobalKey();
  final GlobalKey _specsKey = GlobalKey();
  final GlobalKey _keyFeaturesKey = GlobalKey();
  final GlobalKey _deliveryKey = GlobalKey();
  final GlobalKey _reviewsKey = GlobalKey();

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _scrollController.addListener(_onScroll);
    _loadAll();
  }

  @override
  void dispose() {
    _scrollController.removeListener(_onScroll);
    _scrollController.dispose();
    _galleryController.dispose();
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  void _onScroll() {
    if (_programmaticScroll || !_scrollController.hasClients) return;

    final position = _scrollController.position;
    if (position.pixels <= 8) {
      if (_activeTabIndex != 0 && mounted) {
        setState(() => _activeTabIndex = 0);
      }
      return;
    }

    if (position.maxScrollExtent > 40 &&
        position.pixels >= position.maxScrollExtent - 24 &&
        _reviewsKey.currentContext != null) {
      if (_activeTabIndex != 4 && mounted) {
        setState(() => _activeTabIndex = 4);
      }
      return;
    }

    final viewportBox = context.findRenderObject() as RenderBox?;
    if (viewportBox == null) return;

    final keys = [_overviewKey, _specsKey, _keyFeaturesKey, _deliveryKey, _reviewsKey];
    const threshold = 180.0;
    var nextIndex = 0;
    for (var i = 0; i < keys.length; i++) {
      final ctx = keys[i].currentContext;
      if (ctx == null) continue;
      final box = ctx.findRenderObject() as RenderBox?;
      if (box == null || !box.hasSize) continue;
      final dy = box.localToGlobal(Offset.zero, ancestor: viewportBox).dy;
      if (dy <= threshold) {
        nextIndex = i;
      }
    }

    if (nextIndex != _activeTabIndex && mounted) {
      setState(() => _activeTabIndex = nextIndex);
    }
  }

  void _scrollToSection(int index, GlobalKey key) {
    setState(() {
      _activeTabIndex = index;
      _programmaticScroll = true;
    });

    final ctx = key.currentContext;
    if (ctx == null) {
      _programmaticScroll = false;
      return;
    }

    final viewportDim = _scrollController.hasClients && _scrollController.position.hasViewportDimension
        ? _scrollController.position.viewportDimension
        : MediaQuery.sizeOf(context).height;
    final alignment = ((_anchorBarHeight + 10) / viewportDim).clamp(0.05, 0.25);

    Scrollable.ensureVisible(
      ctx,
      duration: const Duration(milliseconds: 280),
      curve: Curves.easeOutCubic,
      alignment: alignment,
    ).whenComplete(() {
      if (mounted) {
        _programmaticScroll = false;
      }
    });
  }

  Future<void> _loadAll({bool silentDetail = false}) async {
    final locale = widget.appState.locale.languageCode;
    final token = widget.appState.session?.accessToken;
    final seq = ++_loadSeq;
    final reviewsSeq = ++_reviewsSeq;
    if (!silentDetail) {
      setState(() {
        _loading = true;
        _error = false;
      });
    }
    try {
      final detailFuture = _api.fetchProductDetail(slug: widget.slug, locale: locale);
      final reviewsFuture = _api
          .fetchProductReviews(
            slug: widget.slug,
            verifiedOnly: _verifiedOnly,
            locale: locale,
            page: _reviewPage,
            token: token,
          )
          .then<ProductReviewsPageModel?>((value) => value)
          .catchError((_) => null);

      final detail = await detailFuture;
      final reviews = await reviewsFuture;
      if (!mounted || seq != _loadSeq) return;
      _rebuildDerivedDetail(detail, widget.appState.isArabic);
      setState(() {
        _detail = detail;
        if (reviewsSeq == _reviewsSeq && reviews != null) {
          _reviewsPage = reviews;
        }
        _selectedVariantId ??=
            detail.defaultSelectedVariantId ?? (detail.variants.isNotEmpty ? detail.variants.first.id : null);
        _loading = false;
      });
      _loadInstallments(detail.canonicalSlug, _selectedVariant?.sku);
    } catch (_) {
      if (!mounted || seq != _loadSeq || silentDetail) return;
      setState(() {
        _error = true;
        _loading = false;
      });
    }
  }

  void _rebuildDerivedDetail(ProductDetailModel d, bool isAr) {
    final optionGroups = <String, List<String>>{};
    for (final v in d.variants) {
      for (final opt in v.options) {
        final list = optionGroups.putIfAbsent(opt.name, () => <String>[]);
        if (!list.contains(opt.value)) list.add(opt.value);
      }
    }

    final specRows = <({String label, String value, bool technical})>[];
    if (d.brandName.isNotEmpty) {
      specRows.add((
        label: isAr ? 'الماركة' : 'Brand',
        value: d.brandName,
        technical: false,
      ));
    }
    if (d.modelNumber != null && d.modelNumber!.trim().isNotEmpty) {
      specRows.add((
        label: isAr ? 'اسم الموديل' : 'Model Name',
        value: d.modelNumber!,
        technical: true,
      ));
    }
    for (final group in d.specGroups) {
      for (final item in group.items) {
        specRows.add((
          label: item.label,
          value: item.displayValue,
          technical: true,
        ));
      }
    }

    _cachedOptionGroups = optionGroups;
    _cachedSpecRows = specRows;
  }

  Future<void> _reloadReviews() async {
    final locale = widget.appState.locale.languageCode;
    final token = widget.appState.session?.accessToken;
    final seq = ++_reviewsSeq;
    setState(() => _reviewsLoading = true);
    try {
      final page = await _api.fetchProductReviews(
        slug: _detail?.canonicalSlug ?? widget.slug,
        verifiedOnly: _verifiedOnly,
        locale: locale,
        page: _reviewPage,
        token: token,
      );
      if (!mounted || seq != _reviewsSeq) return;
      setState(() {
        _reviewsPage = page;
        _reviewsLoading = false;
      });
    } catch (_) {
      // Preserve current reviews list on transient failure.
      if (!mounted || seq != _reviewsSeq) return;
      setState(() => _reviewsLoading = false);
    }
  }

  ProductVariantModel? get _selectedVariant {
    final d = _detail;
    if (d == null || d.variants.isEmpty) return null;
    for (final v in d.variants) {
      if (v.id == _selectedVariantId) return v;
    }
    return d.variants.first;
  }

  ProductVariantModel? _findVariantForOption(String optionName, String optionValue) {
    final d = _detail;
    if (d == null || d.variants.isEmpty) return null;
    final current = _selectedVariant;
    final desired = <String, String>{};
    if (current != null) {
      for (final o in current.options) {
        desired[o.name] = o.value;
      }
    }
    desired[optionName] = optionValue;

    for (final v in d.variants) {
      final matchesAll = desired.entries.every(
        (entry) => v.options.any((o) => o.name == entry.key && o.value == entry.value),
      );
      if (matchesAll && v.inStock) return v;
    }
    for (final v in d.variants) {
      final matchesAll = desired.entries.every(
        (entry) => v.options.any((o) => o.name == entry.key && o.value == entry.value),
      );
      if (matchesAll) return v;
    }
    for (final v in d.variants) {
      if (v.inStock && v.options.any((o) => o.name == optionName && o.value == optionValue)) {
        return v;
      }
    }
    for (final v in d.variants) {
      if (v.options.any((o) => o.name == optionName && o.value == optionValue)) {
        return v;
      }
    }
    return null;
  }

  void _selectOption(String optionName, String optionValue) {
    final d = _detail;
    if (d == null || d.variants.isEmpty) return;
    final match = _findVariantForOption(optionName, optionValue) ?? d.variants.first;

    setState(() {
      _selectedVariantId = match.id;
      if (match.imageKeys.isNotEmpty) {
        final idx = d.gallery.indexWhere((g) => g.objectKey == match.imageKeys.first);
        if (idx >= 0) {
          _galleryIndex = idx;
          if (_galleryController.hasClients) {
            _galleryController.animateToPage(
              idx,
              duration: const Duration(milliseconds: 220),
              curve: Curves.easeOut,
            );
          }
        }
      }
    });
    _loadInstallments(d.canonicalSlug, match.sku);
  }

  Future<void> _loadInstallments(String canonicalSlug, String? sku) async {
    final seq = ++_installmentSeq;
    try {
      final calc = await _api.getProductInstallments(
        productSlug: canonicalSlug,
        sku: sku,
        locale: widget.appState.locale.languageCode,
      );
      if (!mounted || seq != _installmentSeq) return;
      setState(() => _installmentCalc = calc);
    } catch (_) {
      if (!mounted || seq != _installmentSeq) return;
      setState(() => _installmentCalc = null);
    }
  }

  void _selectGalleryIndex(int idx) {
    setState(() => _galleryIndex = idx);
    if (_galleryController.hasClients) {
      _galleryController.animateToPage(
        idx,
        duration: const Duration(milliseconds: 220),
        curve: Curves.easeOut,
      );
    }
  }

  Future<void> _openZoomDialog(ProductDetailModel d, int initialIndex) async {
    if (d.gallery.isEmpty) return;
    final media = d.gallery[initialIndex.clamp(0, d.gallery.length - 1)];
    final isDark = Theme.of(context).brightness == Brightness.dark;
    await showDialog<void>(
      context: context,
      builder: (ctx) {
        return Dialog(
          backgroundColor: isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface,
          insetPadding: const EdgeInsets.all(16),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(18),
            child: Stack(
              children: [
                AspectRatio(
                  aspectRatio: 1,
                  child: InteractiveViewer(
                    minScale: 1.0,
                    maxScale: 4.0,
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Image.network(
                        media.url,
                        cacheWidth: 1200,
                        fit: BoxFit.contain,
                        loadingBuilder: (_, child, progress) {
                          if (progress == null) return child;
                          return const Center(child: CircularProgressIndicator.adaptive());
                        },
                        errorBuilder: (_, _, _) => Center(
                          child: ZyntroHardwareIcon(
                            kind: hardwareKindFromCategorySlug(d.categorySlug),
                            size: 84,
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
                PositionedDirectional(
                  top: 8,
                  end: 8,
                  child: IconButton.filledTonal(
                    onPressed: () => Navigator.of(ctx).pop(),
                    icon: const Icon(Icons.close_rounded, size: 20),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  Future<void> _openReviewSheet() async {
    final session = widget.appState.session;
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    if (session == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            isAr ? 'سجّل الدخول من تبويب الحساب لإضافة تقييم.' : 'Sign in from Account tab to write a review.',
          ),
        ),
      );
      return;
    }

    final existing = _reviewsPage?.myReview;
    final slug = _detail?.canonicalSlug ?? widget.slug;
    final submitted = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _ReviewSheetContent(
        initialRating: existing?.rating ?? 5,
        initialTitle: existing?.title ?? '',
        initialComment: existing?.comment ?? '',
        hasExisting: existing != null,
        isArabic: isAr,
        accent: accent,
        onDelete: existing == null
            ? null
            : () => _api.runWithRefresh(
                  widget.appState,
                  (freshToken) => _api.deleteOwnProductReview(
                    slug: slug,
                    token: freshToken,
                  ),
                ),
        onSubmit: (rating, title, comment) => _api.runWithRefresh(
          widget.appState,
          (freshToken) => existing != null
              ? _api.updateOwnProductReview(
                  slug: slug,
                  token: freshToken,
                  rating: rating,
                  title: title,
                  comment: comment,
                )
              : _api.createProductReview(
                  slug: slug,
                  token: freshToken,
                  rating: rating,
                  title: title,
                  comment: comment,
                ),
        ),
      ),
    );
    if (submitted == true && mounted) {
      await _loadAll(silentDetail: true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final currency = isAr ? 'ج.م' : 'EGP';

    final d = _detail;
    final variant = _selectedVariant;
    final summary = _reviewsPage?.summary ?? d?.ratingSummary;
    final optionGroups = _cachedOptionGroups;
    final specRows = _cachedSpecRows;

    final sectionTabs = [
      (label: isAr ? 'نظرة عامة' : 'Overview', key: _overviewKey),
      (label: isAr ? 'المواصفات' : 'Specifications', key: _specsKey),
      (label: isAr ? 'أبرز المميزات' : 'Key features', key: _keyFeaturesKey),
      (label: isAr ? 'التوصيل' : 'Delivery', key: _deliveryKey),
      (label: isAr ? 'التقييمات' : 'Reviews', key: _reviewsKey),
    ];

    return Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: Scaffold(
        extendBody: true,
        appBar: AppBar(
          title: Text(
            d?.name ?? (isAr ? 'تفاصيل المنتج' : 'Product details'),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600),
          ),
        ),
        bottomNavigationBar: (!_loading && !_error && d != null && variant != null)
            ? SafeArea(
                top: false,
                child: Padding(
                  padding: const EdgeInsetsDirectional.fromSTEB(16, 0, 16, 12),
                  child: Container(
                    padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 12, 10),
                    decoration: BoxDecoration(
                      color: isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface,
                      borderRadius: BorderRadius.circular(28),
                      boxShadow: [
                        BoxShadow(
                          color: Colors.black.withValues(alpha: isDark ? 0.38 : 0.12),
                          blurRadius: 20,
                          offset: const Offset(0, 6),
                        ),
                      ],
                    ),
                    child: Row(
                      children: [
                        Column(
                          mainAxisSize: MainAxisSize.min,
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              '${formatEgp(variant.price)} $currency',
                              textDirection: TextDirection.ltr,
                              style: TextStyle(
                                fontSize: 17,
                                fontWeight: FontWeight.w800,
                                fontFeatures: const [FontFeature.tabularFigures()],
                                color: textPrimary,
                              ),
                            ),
                            if (variant.compareAtPrice != null &&
                                variant.compareAtPrice! > variant.price)
                              Text(
                                '${formatEgp(variant.compareAtPrice!)} $currency',
                                textDirection: TextDirection.ltr,
                                style: TextStyle(
                                  fontSize: 11,
                                  color: muted,
                                  decoration: TextDecoration.lineThrough,
                                  fontFeatures: const [FontFeature.tabularFigures()],
                                ),
                              ),
                          ],
                        ),
                        const SizedBox(width: 10),
                        SizedBox(
                          width: 44,
                          height: 44,
                          child: ListenableBuilder(
                            listenable: widget.appState,
                            builder: (context, _) {
                              final current = _detail;
                              if (current == null) return const SizedBox.shrink();
                              final slug = current.canonicalSlug;
                              final active = widget.appState.isInCompare(slug);
                              return IconButton(
                                tooltip: active
                                    ? (isAr ? 'في المقارنة' : 'In compare')
                                    : (isAr ? 'مقارنة' : 'Compare'),
                                style: IconButton.styleFrom(
                                  backgroundColor: active ? accent : raised,
                                  foregroundColor: active ? Colors.white : textPrimary,
                                  shape: const CircleBorder(),
                                ),
                                onPressed: () => handleCompareToggle(
                                  context,
                                  appState: widget.appState,
                                  item: CompareTrayItem(
                                    slug: slug,
                                    name: current.name,
                                    imageUrl: current.gallery.isNotEmpty
                                        ? current.gallery.first.url
                                        : null,
                                    categorySlug: current.categorySlug,
                                    categoryName: current.categorySlug,
                                    priceEgp: variant.price.round(),
                                  ),
                                ),
                                icon: const Icon(Icons.compare_arrows_rounded, size: 20),
                              );
                            },
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: SizedBox(
                            height: 44,
                            child: ElevatedButton.icon(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: accent,
                                foregroundColor: Colors.white,
                                disabledBackgroundColor: raised,
                                disabledForegroundColor: muted,
                                elevation: 0,
                                shape: const StadiumBorder(),
                              ),
                              onPressed: variant.inStock
                                  ? () async {
                                      try {
                                        await _api.addCartItem(widget.appState, variant.sku);
                                        if (!context.mounted) return;
                                        ScaffoldMessenger.of(context).showSnackBar(
                                          SnackBar(
                                            content: Text(
                                              isAr ? 'تمت الإضافة إلى السلة' : 'Added to cart',
                                            ),
                                            duration: const Duration(seconds: 1),
                                          ),
                                        );
                                      } on ApiException catch (e) {
                                        if (!context.mounted) return;
                                        ScaffoldMessenger.of(context).showSnackBar(
                                          SnackBar(content: Text(e.message)),
                                        );
                                      }
                                    }
                                  : null,
                              icon: const Icon(Icons.add_shopping_cart_rounded, size: 18),
                              label: Text(
                                variant.inStock
                                    ? (isAr ? 'أضف للسلة' : 'Add to cart')
                                    : (isAr ? 'غير متوفر' : 'Out of stock'),
                                style: const TextStyle(fontSize: 13.5, fontWeight: FontWeight.w700),
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              )
            : null,
        body: _loading
            ? const ZyntroProductDetailSkeleton()
            : (_error || d == null)
                ? Center(
                    child: Padding(
                      padding: const EdgeInsetsDirectional.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Text(
                            isAr ? 'تعذر تحميل تفاصيل المنتج.' : 'Could not load product details.',
                            style: TextStyle(color: muted),
                          ),
                          const SizedBox(height: 12),
                          ElevatedButton(
                            onPressed: _loadAll,
                            child: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                          ),
                        ],
                      ),
                    ),
                  )
                : CustomScrollView(
                    controller: _scrollController,
                    slivers: [
                      SliverPersistentHeader(
                        pinned: true,
                        delegate: _StickyAnchorBarDelegate(
                          height: _anchorBarHeight,
                          surfaceColor: isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface,
                          raisedColor: raised,
                          accentColor: accent,
                          textColor: textPrimary,
                          tabs: [for (final t in sectionTabs) t.label],
                          activeIndex: _activeTabIndex,
                          onTap: (idx) => _scrollToSection(idx, sectionTabs[idx].key),
                        ),
                      ),
                      SliverPadding(
                        padding: const EdgeInsetsDirectional.fromSTEB(16, 12, 16, 100),
                        sliver: SliverToBoxAdapter(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              // OVERVIEW SECTION
                              KeyedSubtree(
                                key: _overviewKey,
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    // Borderless Square Gallery Stage
                                    GestureDetector(
                                      onTap: d.gallery.isNotEmpty
                                          ? () => _openZoomDialog(d, _galleryIndex)
                                          : null,
                                      child: Container(
                                        height: 280,
                                        width: double.infinity,
                                        decoration: BoxDecoration(
                                          color: raised,
                                          borderRadius: BorderRadius.circular(14),
                                        ),
                                        child: Stack(
                                          children: [
                                            if (d.gallery.isNotEmpty)
                                              PageView.builder(
                                                controller: _galleryController,
                                                itemCount: d.gallery.length,
                                                onPageChanged: (idx) => setState(() => _galleryIndex = idx),
                                                itemBuilder: (context, idx) {
                                                  final media = d.gallery[idx];
                                                  return Padding(
                                                    padding: const EdgeInsets.all(16),
                                                    child: Image.network(
                                                      media.url,
                                                      cacheWidth: 960,
                                                      fit: BoxFit.contain,
                                                      loadingBuilder: (context, child, loadingProgress) {
                                                        if (loadingProgress == null) return child;
                                                        return const ZyntroSkeletonBox(
                                                          width: double.infinity,
                                                          height: double.infinity,
                                                          borderRadius: 12,
                                                        );
                                                      },
                                                      errorBuilder: (_, _, _) => Center(
                                                        child: ZyntroHardwareIcon(
                                                          kind: hardwareKindFromCategorySlug(d.categorySlug),
                                                          size: 72,
                                                          accent: textPrimary,
                                                        ),
                                                      ),
                                                    ),
                                                  );
                                                },
                                              )
                                            else
                                              Center(
                                                child: ZyntroHardwareIcon(
                                                  kind: hardwareKindFromCategorySlug(d.categorySlug),
                                                  size: 72,
                                                  accent: textPrimary,
                                                ),
                                              ),
                                            if (variant?.discountPercent != null &&
                                                variant!.discountPercent! > 0)
                                              PositionedDirectional(
                                                top: 12,
                                                start: 12,
                                                child: Text(
                                                  '-${variant.discountPercent}%',
                                                  textDirection: TextDirection.ltr,
                                                  style: TextStyle(
                                                    color: accent,
                                                    fontSize: 12.5,
                                                    fontWeight: FontWeight.w700,
                                                    fontFeatures: const [FontFeature.tabularFigures()],
                                                  ),
                                                ),
                                              ),
                                            if (d.gallery.isNotEmpty)
                                              PositionedDirectional(
                                                bottom: 10,
                                                end: 10,
                                                child: Container(
                                                  padding: const EdgeInsets.all(6),
                                                  decoration: BoxDecoration(
                                                    color: Theme.of(context).cardColor.withValues(alpha: 0.85),
                                                    borderRadius: BorderRadius.circular(20),
                                                  ),
                                                  child: Icon(Icons.zoom_in_rounded, size: 18, color: muted),
                                                ),
                                              ),
                                          ],
                                        ),
                                      ),
                                    ),

                                    if (d.gallery.isNotEmpty) ...[
                                      const SizedBox(height: 10),
                                      SizedBox(
                                        height: 56,
                                        child: ListView.separated(
                                          scrollDirection: Axis.horizontal,
                                          itemCount: d.gallery.length,
                                          separatorBuilder: (_, _) => const SizedBox(width: 8),
                                          itemBuilder: (context, i) {
                                            final media = d.gallery[i];
                                            final isSelected = i == _galleryIndex;
                                            return InkWell(
                                              onTap: () => _selectGalleryIndex(i),
                                              borderRadius: BorderRadius.circular(10),
                                              child: Container(
                                                width: 56,
                                                height: 56,
                                                padding: const EdgeInsets.all(4),
                                                decoration: BoxDecoration(
                                                  color: raised,
                                                  borderRadius: BorderRadius.circular(10),
                                                  border: isSelected
                                                      ? Border.all(color: accent, width: 2)
                                                      : null,
                                                ),
                                                child: ClipRRect(
                                                  borderRadius: BorderRadius.circular(6),
                                                  child: Image.network(
                                                    media.url,
                                                    cacheWidth: 160,
                                                    fit: BoxFit.contain,
                                                    errorBuilder: (_, _, _) => Icon(
                                                      Icons.image_outlined,
                                                      size: 20,
                                                      color: muted,
                                                    ),
                                                  ),
                                                ),
                                              ),
                                            );
                                          },
                                        ),
                                      ),
                                    ],

                                    const SizedBox(height: 16),

                                    // Clean H1 Title
                                    Text(
                                      d.name,
                                      style: const TextStyle(
                                        fontSize: 21,
                                        fontWeight: FontWeight.w700,
                                        height: 1.25,
                                      ),
                                    ),
                                    if (d.shortDescription != null) ...[
                                      const SizedBox(height: 6),
                                      Text(
                                        d.shortDescription!,
                                        style: TextStyle(fontSize: 13, color: muted, height: 1.4),
                                      ),
                                    ],
                                    const SizedBox(height: 12),

                                    // Bold Proportional Price + Strikethrough Compare-At
                                    if (variant != null) ...[
                                      Row(
                                        crossAxisAlignment: CrossAxisAlignment.baseline,
                                        textBaseline: TextBaseline.alphabetic,
                                        children: [
                                          Text(
                                            '${formatEgp(variant.price)} $currency',
                                            textDirection: TextDirection.ltr,
                                            style: const TextStyle(
                                              fontSize: 24,
                                              fontWeight: FontWeight.w800,
                                              fontFeatures: [FontFeature.tabularFigures()],
                                            ),
                                          ),
                                          if (variant.compareAtPrice != null &&
                                              variant.compareAtPrice! > variant.price) ...[
                                            const SizedBox(width: 10),
                                            Text(
                                              '${formatEgp(variant.compareAtPrice!)} $currency',
                                              textDirection: TextDirection.ltr,
                                              style: TextStyle(
                                                fontSize: 14,
                                                color: muted,
                                                decoration: TextDecoration.lineThrough,
                                                fontFeatures: const [FontFeature.tabularFigures()],
                                              ),
                                            ),
                                          ],
                                        ],
                                      ),
                                      const SizedBox(height: 8),
                                      if (_installmentCalc != null) ...[
                                        ProductInstallmentStrip(
                                          appState: widget.appState,
                                          calculation: _installmentCalc!,
                                          onTap: () => showInstallmentCalculatorSheet(
                                            context,
                                            appState: widget.appState,
                                            calculation: _installmentCalc!,
                                          ),
                                        ),
                                        const SizedBox(height: 8),
                                      ],
                                    ],

                                    // Star Rating Row
                                    if (summary != null)
                                      Row(
                                        children: [
                                          Icon(Icons.star_rounded, size: 17, color: accent),
                                          const SizedBox(width: 4),
                                          Text(
                                            summary.averageRating.toStringAsFixed(1),
                                            textDirection: TextDirection.ltr,
                                            style: const TextStyle(
                                              fontSize: 13.5,
                                              fontWeight: FontWeight.w700,
                                              fontFeatures: [FontFeature.tabularFigures()],
                                            ),
                                          ),
                                          const SizedBox(width: 6),
                                          Text(
                                            isAr
                                                ? '(${summary.reviewCount} تقييم)'
                                                : '(${summary.reviewCount} reviews)',
                                            textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                                            style: TextStyle(fontSize: 12.5, color: muted),
                                          ),
                                        ],
                                      ),

                                    Divider(height: 24, thickness: 1, color: borderColor),

                                    // Horizontal Variant Selector Rows (no hex swatches)
                                    if (optionGroups.isNotEmpty) ...[
                                      for (final entry in optionGroups.entries) ...[
                                        Padding(
                                          padding: const EdgeInsets.only(bottom: 12),
                                          child: Row(
                                            crossAxisAlignment: CrossAxisAlignment.start,
                                            children: [
                                              SizedBox(
                                                width: 96,
                                                child: Padding(
                                                  padding: const EdgeInsetsDirectional.only(top: 8, end: 8),
                                                  child: Text(
                                                    entry.key,
                                                    style: TextStyle(
                                                      fontSize: 12.5,
                                                      fontWeight: FontWeight.w600,
                                                      color: muted,
                                                    ),
                                                  ),
                                                ),
                                              ),
                                              Expanded(
                                                child: Wrap(
                                                  spacing: 8,
                                                  runSpacing: 8,
                                                  children: [
                                                    for (final val in entry.value)
                                                      _VariantPill(
                                                        label: val,
                                                        selected: variant?.options.any(
                                                              (o) =>
                                                                  o.name == entry.key &&
                                                                  o.value == val,
                                                            ) ??
                                                            false,
                                                        available: _findVariantForOption(
                                                                  entry.key,
                                                                  val,
                                                                )?.inStock ??
                                                            true,
                                                        accent: accent,
                                                        raised: raised,
                                                        borderColor: borderColor,
                                                        textColor: textPrimary,
                                                        onTap: () => _selectOption(entry.key, val),
                                                      ),
                                                  ],
                                                ),
                                              ),
                                            ],
                                          ),
                                        ),
                                      ],
                                      const SizedBox(height: 4),
                                    ],

                                    // Borderless Neutral Info Summary Container
                                    Container(
                                      decoration: BoxDecoration(
                                        color: raised,
                                        borderRadius: BorderRadius.circular(12),
                                      ),
                                      child: Column(
                                        children: [
                                          if (d.warranty != null) ...[
                                            Padding(
                                              padding: const EdgeInsetsDirectional.symmetric(
                                                horizontal: 14,
                                                vertical: 12,
                                              ),
                                              child: Row(
                                                crossAxisAlignment: CrossAxisAlignment.start,
                                                children: [
                                                  Icon(
                                                    Icons.verified_user_outlined,
                                                    size: 18,
                                                    color: Colors.green.shade600,
                                                  ),
                                                  const SizedBox(width: 10),
                                                  Expanded(
                                                    child: Column(
                                                      crossAxisAlignment: CrossAxisAlignment.start,
                                                      children: [
                                                        Row(
                                                          mainAxisAlignment:
                                                              MainAxisAlignment.spaceBetween,
                                                          children: [
                                                            Text(
                                                              isAr ? 'الضمان' : 'Warranty',
                                                              style: const TextStyle(
                                                                fontSize: 13,
                                                                fontWeight: FontWeight.w600,
                                                              ),
                                                            ),
                                                            Text(
                                                              isAr
                                                                  ? '${d.warranty!.durationMonths} شهراً'
                                                                  : '${d.warranty!.durationMonths} months',
                                                              textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                                                              style: TextStyle(
                                                                fontSize: 12.5,
                                                                fontWeight: FontWeight.w700,
                                                                color: accent,
                                                              ),
                                                            ),
                                                          ],
                                                        ),
                                                        if (d.warranty!.provider.isNotEmpty) ...[
                                                          const SizedBox(height: 3),
                                                          Text(
                                                            d.warranty!.provider,
                                                            style: TextStyle(
                                                              fontSize: 12,
                                                              color: textPrimary,
                                                              fontWeight: FontWeight.w500,
                                                            ),
                                                          ),
                                                        ],
                                                        if (d.warranty!.notes != null &&
                                                            d.warranty!.notes!.isNotEmpty) ...[
                                                          const SizedBox(height: 2),
                                                          Text(
                                                            d.warranty!.notes!,
                                                            style: TextStyle(fontSize: 11.5, color: muted),
                                                          ),
                                                        ],
                                                      ],
                                                    ),
                                                  ),
                                                ],
                                              ),
                                            ),
                                            Divider(height: 1, thickness: 1, color: borderColor),
                                          ],
                                          Padding(
                                            padding: const EdgeInsetsDirectional.symmetric(
                                              horizontal: 14,
                                              vertical: 12,
                                            ),
                                            child: Row(
                                              children: [
                                                Icon(Icons.sell_outlined, size: 18, color: muted),
                                                const SizedBox(width: 10),
                                                Expanded(
                                                  child: Text(
                                                    isAr ? 'الماركة والموديل' : 'Brand & Model',
                                                    style: TextStyle(fontSize: 12.5, color: muted),
                                                  ),
                                                ),
                                                const SizedBox(width: 8),
                                                Flexible(
                                                  child: Text(
                                                    (d.modelNumber != null &&
                                                            d.modelNumber!.trim().isNotEmpty)
                                                        ? '${d.brandName} · ${d.modelNumber}'
                                                        : d.brandName,
                                                    textDirection: TextDirection.ltr,
                                                    textAlign: TextAlign.end,
                                                    style: const TextStyle(
                                                      fontSize: 12.5,
                                                      fontWeight: FontWeight.w600,
                                                    ),
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                          if (variant != null) ...[
                                            Divider(height: 1, thickness: 1, color: borderColor),
                                            Padding(
                                              padding: const EdgeInsetsDirectional.symmetric(
                                                horizontal: 14,
                                                vertical: 12,
                                              ),
                                              child: Row(
                                                children: [
                                                  Icon(
                                                    variant.inStock
                                                        ? Icons.check_circle_outline_rounded
                                                        : Icons.error_outline_rounded,
                                                    size: 18,
                                                    color: variant.inStock
                                                        ? Colors.green.shade600
                                                        : Colors.redAccent,
                                                  ),
                                                  const SizedBox(width: 10),
                                                  Expanded(
                                                    child: Text(
                                                      variant.inStock
                                                          ? (isAr
                                                              ? 'متوفر (${variant.stockQuantity} متبقي)'
                                                              : 'In stock (${variant.stockQuantity} left)')
                                                          : (isAr
                                                              ? 'غير متوفر حالياً'
                                                              : 'Out of stock'),
                                                      style: TextStyle(
                                                        fontSize: 12.5,
                                                        fontWeight: FontWeight.w600,
                                                        color: variant.inStock
                                                            ? Colors.green.shade600
                                                            : Colors.redAccent,
                                                      ),
                                                    ),
                                                  ),
                                                  Text(
                                                    'SKU: ${variant.sku}',
                                                    textDirection: TextDirection.ltr,
                                                    style: TextStyle(fontSize: 11.5, color: muted),
                                                  ),
                                                ],
                                              ),
                                            ),
                                          ],
                                        ],
                                      ),
                                    ),
                                    const SizedBox(height: 12),
                                    DeliveryBar(
                                      appState: widget.appState,
                                      apiClient: _api,
                                    ),
                                  ],
                                ),
                              ),

                              // SPECIFICATIONS SECTION
                              const SizedBox(height: 24),
                              KeyedSubtree(
                                key: _specsKey,
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      isAr ? 'المواصفات' : 'SPECIFICATIONS',
                                      style: const TextStyle(
                                        fontSize: 13,
                                        fontWeight: FontWeight.w800,
                                        letterSpacing: 0.6,
                                      ),
                                    ),
                                    const SizedBox(height: 10),
                                    Container(
                                      decoration: BoxDecoration(
                                        color: Theme.of(context).cardColor,
                                        borderRadius: BorderRadius.circular(14),
                                      ),
                                      child: Column(
                                        children: [
                                          for (var i = 0; i < specRows.length; i++)
                                            Container(
                                              padding: const EdgeInsetsDirectional.symmetric(
                                                horizontal: 14,
                                                vertical: 11,
                                              ),
                                              decoration: BoxDecoration(
                                                border: i < specRows.length - 1
                                                    ? Border(bottom: BorderSide(color: borderColor))
                                                    : null,
                                              ),
                                              child: Row(
                                                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                                children: [
                                                  Expanded(
                                                    child: Text(
                                                      specRows[i].label,
                                                      style: TextStyle(fontSize: 12.5, color: muted),
                                                    ),
                                                  ),
                                                  const SizedBox(width: 12),
                                                  Flexible(
                                                    child: Text(
                                                      specRows[i].value,
                                                      textDirection: specRows[i].technical
                                                          ? TextDirection.ltr
                                                          : null,
                                                      textAlign: TextAlign.end,
                                                      style: const TextStyle(
                                                        fontSize: 12.5,
                                                        fontWeight: FontWeight.w600,
                                                      ),
                                                    ),
                                                  ),
                                                ],
                                              ),
                                            ),
                                        ],
                                      ),
                                    ),
                                  ],
                                ),
                              ),

                              // KEY FEATURES SECTION (open editorial, no box border)
                              const SizedBox(height: 24),
                              KeyedSubtree(
                                key: _keyFeaturesKey,
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      isAr ? 'أبرز المميزات' : 'KEY FEATURES',
                                      style: const TextStyle(
                                        fontSize: 13,
                                        fontWeight: FontWeight.w800,
                                        letterSpacing: 0.6,
                                      ),
                                    ),
                                    const SizedBox(height: 10),
                                    if (d.keyFeatures.isNotEmpty)
                                      for (var gIdx = 0; gIdx < d.keyFeatures.length; gIdx++) ...[
                                        if (d.keyFeatures[gIdx].title.isNotEmpty) ...[
                                          Text(
                                            d.keyFeatures[gIdx].title,
                                            style: const TextStyle(
                                              fontSize: 15,
                                              fontWeight: FontWeight.w700,
                                              height: 1.35,
                                            ),
                                          ),
                                          const SizedBox(height: 6),
                                        ],
                                        for (final bullet in d.keyFeatures[gIdx].bullets)
                                          Padding(
                                            padding: const EdgeInsets.only(bottom: 6),
                                            child: Row(
                                              crossAxisAlignment: CrossAxisAlignment.start,
                                              children: [
                                                Container(
                                                  margin: const EdgeInsets.only(top: 7),
                                                  width: 5,
                                                  height: 5,
                                                  decoration: BoxDecoration(
                                                    color: accent,
                                                    shape: BoxShape.circle,
                                                  ),
                                                ),
                                                const SizedBox(width: 10),
                                                Expanded(
                                                  child: Text(
                                                    bullet,
                                                    style: TextStyle(
                                                      fontSize: 13.5,
                                                      color: textPrimary,
                                                      height: 1.5,
                                                    ),
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                        if (gIdx < d.keyFeatures.length - 1)
                                          const SizedBox(height: 10),
                                      ]
                                    else if (d.description != null &&
                                        d.description!.trim().isNotEmpty)
                                      Text(
                                        d.description!,
                                        style: TextStyle(fontSize: 13.5, color: muted, height: 1.55),
                                      )
                                    else if (d.shortDescription != null &&
                                        d.shortDescription!.trim().isNotEmpty)
                                      Text(
                                        d.shortDescription!,
                                        style: TextStyle(fontSize: 13.5, color: muted, height: 1.55),
                                      ),
                                  ],
                                ),
                              ),

                                // DELIVERY OPTIONS SECTION (M-DELIVERY-PDP)
                                const SizedBox(height: 24),
                                KeyedSubtree(
                                  key: _deliveryKey,
                                  child: DeliveryOptionsSection(
                                    appState: widget.appState,
                                    productSlug: d.canonicalSlug,
                                    sku: variant?.sku,
                                    apiClient: _api,
                                  ),
                                ),

                                // OTHER SELLERS SECTION (M-INSTALLMENTS-PDP)
                                const SizedBox(height: 20),
                                SellerOffersSection(
                                  appState: widget.appState,
                                  productSlug: d.canonicalSlug,
                                  sku: variant?.sku,
                                  apiClient: _api,
                                ),

                                // CUSTOMER REVIEWS SECTION
                              const SizedBox(height: 24),
                              KeyedSubtree(
                                key: _reviewsKey,
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Row(
                                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                      children: [
                                        Text(
                                          isAr ? 'تقييمات العملاء' : 'CUSTOMER REVIEWS',
                                          style: const TextStyle(
                                            fontSize: 13,
                                            fontWeight: FontWeight.w800,
                                            letterSpacing: 0.6,
                                          ),
                                        ),
                                        TextButton.icon(
                                          onPressed: _openReviewSheet,
                                          icon: const Icon(Icons.rate_review_outlined, size: 16),
                                          label: Text(
                                            _reviewsPage?.myReview != null
                                                ? (isAr ? 'تعديل تقييمك' : 'Edit review')
                                                : (isAr ? 'أضف تقييمك' : 'Write review'),
                                          ),
                                        ),
                                      ],
                                    ),
                                    const SizedBox(height: 4),
                                    InkWell(
                                      onTap: () {
                                        setState(() {
                                          _verifiedOnly = !_verifiedOnly;
                                          _reviewPage = 0;
                                        });
                                        _reloadReviews();
                                      },
                                      borderRadius: BorderRadius.circular(20),
                                      child: Container(
                                        padding: const EdgeInsetsDirectional.symmetric(
                                          horizontal: 12,
                                          vertical: 7,
                                        ),
                                        decoration: BoxDecoration(
                                          color: _verifiedOnly ? accent : raised,
                                          borderRadius: BorderRadius.circular(20),
                                        ),
                                        child: Row(
                                          mainAxisSize: MainAxisSize.min,
                                          children: [
                                            if (_verifiedOnly) ...[
                                              const Icon(
                                                Icons.check_rounded,
                                                size: 14,
                                                color: Colors.white,
                                              ),
                                              const SizedBox(width: 5),
                                            ],
                                            Text(
                                              isAr ? 'شراء موثق فقط' : 'Verified only',
                                              style: TextStyle(
                                                fontSize: 12,
                                                fontWeight: FontWeight.w600,
                                                color: _verifiedOnly ? Colors.white : textPrimary,
                                              ),
                                            ),
                                          ],
                                        ),
                                      ),
                                    ),
                                    const SizedBox(height: 12),
                                    if (_reviewsLoading)
                                      const ZyntroReviewsSkeleton(itemCount: 3)
                                    else if (_reviewsPage == null || _reviewsPage!.items.isEmpty)
                                      Container(
                                        width: double.infinity,
                                        padding: const EdgeInsetsDirectional.all(16),
                                        decoration: BoxDecoration(
                                          color: Theme.of(context).cardColor,
                                          borderRadius: BorderRadius.circular(14),
                                        ),
                                        child: Text(
                                          isAr
                                              ? 'لا توجد تقييمات مطابقة حالياً.'
                                              : 'No reviews match this filter yet.',
                                          style: TextStyle(fontSize: 12.5, color: muted),
                                        ),
                                      )
                                    else
                                      for (final rev in _reviewsPage!.items)
                                        Container(
                                          width: double.infinity,
                                          margin: const EdgeInsets.only(bottom: 10),
                                          padding: const EdgeInsetsDirectional.all(14),
                                          decoration: BoxDecoration(
                                            color: Theme.of(context).cardColor,
                                            borderRadius: BorderRadius.circular(14),
                                          ),
                                          child: Column(
                                            crossAxisAlignment: CrossAxisAlignment.start,
                                            children: [
                                              Row(
                                                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                                children: [
                                                  Text(
                                                    rev.authorName,
                                                    style: const TextStyle(
                                                      fontSize: 13,
                                                      fontWeight: FontWeight.w600,
                                                    ),
                                                  ),
                                                  if (rev.verifiedPurchase)
                                                    Text(
                                                      isAr ? 'شراء موثق' : 'Verified Purchase',
                                                      style: TextStyle(
                                                        fontSize: 11,
                                                        color: isDark
                                                            ? Colors.green.shade400
                                                            : Colors.green.shade700,
                                                        fontWeight: FontWeight.w600,
                                                      ),
                                                    ),
                                                ],
                                              ),
                                              const SizedBox(height: 4),
                                              Row(
                                                children: [
                                                  for (var s = 1; s <= 5; s++)
                                                    Icon(
                                                      s <= rev.rating
                                                          ? Icons.star_rounded
                                                          : Icons.star_border_rounded,
                                                      size: 14,
                                                      color: accent,
                                                    ),
                                                ],
                                              ),
                                              const SizedBox(height: 5),
                                              Text(
                                                rev.title,
                                                style: const TextStyle(
                                                  fontSize: 13,
                                                  fontWeight: FontWeight.w600,
                                                ),
                                              ),
                                              const SizedBox(height: 3),
                                              Text(
                                                rev.comment,
                                                style: TextStyle(
                                                  fontSize: 12.5,
                                                  color: muted,
                                                  height: 1.4,
                                                ),
                                              ),
                                            ],
                                          ),
                                        ),
                                      if (!_reviewsLoading &&
                                          _reviewsPage != null &&
                                          _reviewsPage!.totalPages > 1)
                                        Padding(
                                          padding: const EdgeInsets.only(top: 6),
                                          child: Row(
                                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                            children: [
                                              OutlinedButton(
                                                onPressed: _reviewPage > 0
                                                    ? () {
                                                        setState(() => _reviewPage -= 1);
                                                        _reloadReviews();
                                                      }
                                                    : null,
                                                child: Text(isAr ? 'السابق' : 'Previous'),
                                              ),
                                              Text(
                                                '${_reviewPage + 1} / ${_reviewsPage!.totalPages}',
                                                textDirection: TextDirection.ltr,
                                                style: TextStyle(
                                                  fontSize: 12,
                                                  color: muted,
                                                  fontFeatures: const [FontFeature.tabularFigures()],
                                                ),
                                              ),
                                              OutlinedButton(
                                                onPressed: _reviewPage + 1 < _reviewsPage!.totalPages
                                                    ? () {
                                                        setState(() => _reviewPage += 1);
                                                        _reloadReviews();
                                                      }
                                                    : null,
                                                child: Text(isAr ? 'التالي' : 'Next'),
                                              ),
                                            ],
                                          ),
                                        ),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ),
      ),
    );
  }
}

class _StickyAnchorBarDelegate extends SliverPersistentHeaderDelegate {
  _StickyAnchorBarDelegate({
    required this.height,
    required this.surfaceColor,
    required this.raisedColor,
    required this.accentColor,
    required this.textColor,
    required this.tabs,
    required this.activeIndex,
    required this.onTap,
  });

  final double height;
  final Color surfaceColor;
  final Color raisedColor;
  final Color accentColor;
  final Color textColor;
  final List<String> tabs;
  final int activeIndex;
  final ValueChanged<int> onTap;

  @override
  double get minExtent => height;

  @override
  double get maxExtent => height;

  @override
  Widget build(BuildContext context, double shrinkOffset, bool overlapsContent) {
    return Container(
      height: height,
      color: surfaceColor,
      alignment: Alignment.center,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 16, vertical: 8),
        itemCount: tabs.length,
        separatorBuilder: (_, _) => const SizedBox(width: 8),
        itemBuilder: (context, idx) {
          final selected = idx == activeIndex;
          return InkWell(
            onTap: () => onTap(idx),
            borderRadius: BorderRadius.circular(20),
            child: Container(
              padding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 7),
              decoration: BoxDecoration(
                color: selected ? accentColor : raisedColor,
                borderRadius: BorderRadius.circular(20),
              ),
              alignment: Alignment.center,
              child: Text(
                tabs[idx],
                style: TextStyle(
                  fontSize: 12.5,
                  fontWeight: FontWeight.w600,
                  color: selected ? Colors.white : textColor,
                ),
              ),
            ),
          );
        },
      ),
    );
  }

  @override
  bool shouldRebuild(covariant _StickyAnchorBarDelegate oldDelegate) {
    return height != oldDelegate.height ||
        surfaceColor != oldDelegate.surfaceColor ||
        raisedColor != oldDelegate.raisedColor ||
        accentColor != oldDelegate.accentColor ||
        textColor != oldDelegate.textColor ||
        activeIndex != oldDelegate.activeIndex ||
        !listEquals(tabs, oldDelegate.tabs);
  }
}

class _VariantPill extends StatelessWidget {
  const _VariantPill({
    required this.label,
    required this.selected,
    required this.available,
    required this.accent,
    required this.raised,
    required this.borderColor,
    required this.textColor,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final bool available;
  final Color accent;
  final Color raised;
  final Color borderColor;
  final Color textColor;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final pill = InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: Container(
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 8),
        decoration: BoxDecoration(
          color: selected ? accent : (available ? raised : Colors.transparent),
          borderRadius: BorderRadius.circular(20),
        ),
        child: Text(
          label,
          textDirection: TextDirection.ltr,
          style: TextStyle(
            fontSize: 12.5,
            fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
            color: selected ? Colors.white : textColor,
          ),
        ),
      ),
    );

    if (!selected && !available) {
      return Opacity(
        opacity: 0.55,
        child: CustomPaint(
          painter: _DashedPillPainter(
            color: borderColor.withValues(alpha: 0.28),
            radius: 20,
          ),
          child: pill,
        ),
      );
    }

    return pill;
  }
}

class _DashedPillPainter extends CustomPainter {
  _DashedPillPainter({required this.color, required this.radius});

  final Color color;
  final double radius;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.2;

    final rrect = RRect.fromRectAndRadius(
      Offset.zero & size,
      Radius.circular(radius),
    );
    final path = Path()..addRRect(rrect);

    const dashWidth = 4.0;
    const dashSpace = 3.0;
    for (final metric in path.computeMetrics()) {
      var distance = 0.0;
      while (distance < metric.length) {
        final next = (distance + dashWidth).clamp(0.0, metric.length);
        canvas.drawPath(metric.extractPath(distance, next), paint);
        distance += dashWidth + dashSpace;
      }
    }
  }

  @override
  bool shouldRepaint(covariant _DashedPillPainter oldDelegate) {
    return oldDelegate.color != color || oldDelegate.radius != radius;
  }
}

class _ReviewSheetContent extends StatefulWidget {
  const _ReviewSheetContent({
    required this.initialRating,
    required this.initialTitle,
    required this.initialComment,
    required this.hasExisting,
    required this.isArabic,
    required this.accent,
    required this.onDelete,
    required this.onSubmit,
  });

  final int initialRating;
  final String initialTitle;
  final String initialComment;
  final bool hasExisting;
  final bool isArabic;
  final Color accent;
  final Future<void> Function()? onDelete;
  final Future<void> Function(int rating, String title, String comment) onSubmit;

  @override
  State<_ReviewSheetContent> createState() => _ReviewSheetContentState();
}

class _ReviewSheetContentState extends State<_ReviewSheetContent> {
  late int _rating;
  late final TextEditingController _titleController;
  late final TextEditingController _commentController;
  bool _submitting = false;
  String? _errText;

  @override
  void initState() {
    super.initState();
    _rating = widget.initialRating;
    _titleController = TextEditingController(text: widget.initialTitle);
    _commentController = TextEditingController(text: widget.initialComment);
  }

  @override
  void dispose() {
    _titleController.dispose();
    _commentController.dispose();
    super.dispose();
  }

  Future<void> _handleDelete() async {
    final onDelete = widget.onDelete;
    if (onDelete == null) return;
    setState(() {
      _submitting = true;
      _errText = null;
    });
    try {
      await onDelete();
      if (!mounted) return;
      Navigator.pop(context, true);
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _errText = e.toString();
      });
    }
  }

  Future<void> _handleSubmit() async {
    final title = _titleController.text.trim();
    final comment = _commentController.text.trim();
    if (title.isEmpty || comment.isEmpty) {
      setState(
        () => _errText = widget.isArabic ? 'أكمل العنوان والتعليق' : 'Title and comment required',
      );
      return;
    }
    setState(() {
      _submitting = true;
      _errText = null;
    });
    try {
      await widget.onSubmit(_rating, title, comment);
      if (!mounted) return;
      Navigator.pop(context, true);
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _errText = e.toString();
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.isArabic;
    return Padding(
      padding: EdgeInsetsDirectional.fromSTEB(
        16,
        16,
        16,
        MediaQuery.of(context).viewInsets.bottom + 20,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                widget.hasExisting
                    ? (isAr ? 'تعديل تقييمك' : 'Update your review')
                    : (isAr ? 'أضف تقييمك' : 'Write a review'),
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
              ),
              if (widget.hasExisting)
                TextButton(
                  onPressed: _submitting ? null : _handleDelete,
                  child: Text(
                    isAr ? 'حذف' : 'Delete',
                    style: const TextStyle(color: Colors.redAccent),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              for (var s = 1; s <= 5; s++)
                IconButton(
                  onPressed: () => setState(() => _rating = s),
                  icon: Icon(
                    s <= _rating ? Icons.star_rounded : Icons.star_border_rounded,
                    color: widget.accent,
                  ),
                ),
            ],
          ),
          TextField(
            controller: _titleController,
            maxLength: 140,
            decoration: InputDecoration(
              labelText: isAr ? 'عنوان التقييم' : 'Headline',
            ),
          ),
          const SizedBox(height: 8),
          TextField(
            controller: _commentController,
            maxLines: 3,
            maxLength: 2000,
            decoration: InputDecoration(
              labelText: isAr ? 'تفاصيل تجربتك' : 'Your review',
            ),
          ),
          if (_errText != null)
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Text(
                _errText!,
                style: const TextStyle(color: Colors.redAccent, fontSize: 12),
              ),
            ),
          const SizedBox(height: 12),
          SizedBox(
            width: double.infinity,
            child: ElevatedButton(
              onPressed: _submitting ? null : _handleSubmit,
              child: Text(isAr ? 'حفظ التقييم' : 'Submit review'),
            ),
          ),
        ],
      ),
    );
  }
}
