import 'package:flutter/material.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import '../../shared/widgets/zyntro_category_card.dart';
import '../../shared/widgets/zyntro_product_card.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({
    super.key,
    required this.appState,
    this.onToggleTheme,
  });

  final AppState appState;
  final ValueChanged<Offset>? onToggleTheme;

  @override
  Widget build(BuildContext context) {
    final isAr = appState.isArabic;
    final isDark = appState.isDark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;

    final query = appState.searchQuery.trim().toLowerCase();
    final filtered = query.isEmpty
        ? mockProducts
        : mockProducts.where((p) {
            return p.titleEn.toLowerCase().contains(query) ||
                p.titleAr.toLowerCase().contains(query) ||
                p.brand.toLowerCase().contains(query);
          }).toList();
    final visibleProducts = filtered.isEmpty ? mockProducts : filtered;

    return CustomScrollView(
      slivers: [
        // Dark Utility Strip
        SliverToBoxAdapter(
          child: Container(
            decoration: BoxDecoration(
              color: isDark ? ZyntroColors.darkSurface : ZyntroColors.utilityDark,
              border: Border(bottom: BorderSide(color: borderColor)),
            ),
            padding: const EdgeInsetsDirectional.symmetric(horizontal: 16, vertical: 8),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  isAr ? 'تقسيط 0% حتى 36 شهراً' : '0% installments · Same-day Cairo',
                  style: const TextStyle(
                    color: ZyntroColors.darkText,
                    fontSize: 11,
                    fontWeight: FontWeight.w500,
                  ),
                ),
                InkWell(
                  onTap: () => appState.setNavIndex(3),
                  child: Text(
                    appState.session != null
                        ? appState.session!.fullName.split(' ').first
                        : (isAr ? 'تسجيل الدخول' : 'Sign in'),
                    style: const TextStyle(
                      color: ZyntroColors.primaryDark,
                      fontSize: 11,
                      fontWeight: FontWeight.w500,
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
          flexibleSpace: Container(
            decoration: BoxDecoration(
              border: Border(bottom: BorderSide(color: borderColor)),
            ),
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
                              onToggleTheme!(origin);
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
                    onChanged: appState.setSearchQuery,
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
                border: Border.all(color: borderColor),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Container(
                    padding: const EdgeInsetsDirectional.symmetric(horizontal: 9, vertical: 4),
                    decoration: BoxDecoration(
                      color: raised,
                      borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      border: Border.all(color: borderColor),
                    ),
                    child: Text(
                      isAr ? 'مجموعة 2026' : '2026 collection',
                      style: TextStyle(
                        fontSize: 10.5,
                        fontWeight: FontWeight.w500,
                        color: accent,
                      ),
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

        // Quiet Neutral Flash Deals Header Row + Tabular Mono Countdown Keycaps
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(16, 8, 16, 6),
            child: Container(
              padding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 12),
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.panel),
                border: Border.all(color: borderColor),
              ),
              child: Row(
                children: [
                  Container(
                    width: 8,
                    height: 8,
                    decoration: BoxDecoration(
                      color: accent,
                      shape: BoxShape.circle,
                    ),
                  ),
                  const SizedBox(width: 10),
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
                  Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      _CountdownKeycap(value: '05', bg: raised, borderColor: borderColor),
                      Padding(
                        padding: const EdgeInsetsDirectional.symmetric(horizontal: 3),
                        child: Text(':', style: TextStyle(color: muted, fontWeight: FontWeight.w600)),
                      ),
                      _CountdownKeycap(value: '42', bg: raised, borderColor: borderColor),
                      Padding(
                        padding: const EdgeInsetsDirectional.symmetric(horizontal: 3),
                        child: Text(':', style: TextStyle(color: muted, fontWeight: FontWeight.w600)),
                      ),
                      _CountdownKeycap(value: '18', bg: raised, borderColor: borderColor),
                    ],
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
                  itemCount: mockCategories.length,
                  separatorBuilder: (_, _) => const SizedBox(width: 10),
                  itemBuilder: (context, index) {
                    final cat = mockCategories[index];
                    return ZyntroCategoryCard(
                      category: cat,
                      isArabic: isAr,
                      onTap: () => appState.setSearchQuery(cat.nameEn.split(' ').first),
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
                  onTap: () => appState.setSearchQuery(''),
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
          padding: const EdgeInsetsDirectional.fromSTEB(16, 0, 16, 24),
          sliver: SliverLayoutBuilder(
            builder: (context, constraints) {
              final width = constraints.crossAxisExtent;
              final crossAxisCount = width >= 900 ? 4 : (width >= 600 ? 3 : 2);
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
                    return ZyntroProductCard(
                      product: product,
                      isArabic: isAr,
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

class _CountdownKeycap extends StatelessWidget {
  const _CountdownKeycap({
    required this.value,
    required this.bg,
    required this.borderColor,
  });

  final String value;
  final Color bg;
  final Color borderColor;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsetsDirectional.symmetric(horizontal: 7, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
        border: Border.all(color: borderColor),
      ),
      child: Text(
        value,
        style: const TextStyle(
          fontSize: 11.5,
          fontWeight: FontWeight.w600,
          fontFamily: 'monospace',
          fontFeatures: [FontFeature.tabularFigures()],
        ),
      ),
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
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
          border: Border.all(
            color: isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder,
          ),
        ),
        alignment: Alignment.center,
        child: child,
      ),
    );
  }
}
