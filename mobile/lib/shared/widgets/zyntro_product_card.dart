import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import 'zyntro_hardware_icon.dart';
import 'zyntro_skeleton.dart';

class ZyntroProductCard extends StatefulWidget {
  const ZyntroProductCard({
    super.key,
    required this.product,
    required this.isArabic,
    required this.onAddToCart,
    this.onTap,
    this.inCompare = false,
    this.onCompareTap,
    this.isWishlisted = false,
    this.onWishlistTap,
  });

  final ProductModel product;
  final bool isArabic;
  final VoidCallback onAddToCart;
  final VoidCallback? onTap;
  final bool inCompare;
  final VoidCallback? onCompareTap;
  final bool isWishlisted;
  final VoidCallback? onWishlistTap;

  @override
  State<ZyntroProductCard> createState() => _ZyntroProductCardState();
}

class _ZyntroProductCardState extends State<ZyntroProductCard> {
  bool _liked = false;

  String? _computeSavingsLabel(ProductModel p, bool isArabic, String currency) {
    final badge = isArabic ? p.badgeAr : p.badgeEn;
    final pctMatch = badge != null ? RegExp(r'\d+').firstMatch(badge) : null;
    final pct = pctMatch != null ? (int.tryParse(pctMatch.group(0)!) ?? 0) : 0;

    int savedAmount = 0;
    if (p.oldPriceEgp != null && p.oldPriceEgp! > p.priceEgp) {
      final rawDiff = p.oldPriceEgp! - p.priceEgp;
      final rawPct = ((rawDiff / p.oldPriceEgp!) * 100).round();
      if (pct > 0 && p.hasVariants && rawPct > pct + 2) {
        savedAmount = ((p.oldPriceEgp! * pct) / 100).round();
      } else {
        savedAmount = rawDiff;
      }
    } else if (pct > 0 && pct < 100 && p.priceEgp > 0) {
      savedAmount = ((p.priceEgp * pct) / (100 - pct)).round();
    }

    if (savedAmount > 0) {
      final formatted = formatEgp(savedAmount);
      return isArabic ? 'وفّر $formatted $currency' : 'Save $formatted $currency';
    }
    return badge?.replaceFirst(RegExp(r'^-'), '');
  }

  @override
  Widget build(BuildContext context) {
    final p = widget.product;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final mediaBg = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final currency = widget.isArabic ? 'ج.م' : 'EGP';
    final savingsLabel = _computeSavingsLabel(p, widget.isArabic, currency);

    return InkWell(
      onTap: widget.onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.card),
      child: Container(
        padding: const EdgeInsetsDirectional.all(10),
        decoration: BoxDecoration(
          color: Theme.of(context).cardColor,
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Borderless Media Stage
            SizedBox(
              height: 108,
              width: double.infinity,
              child: Stack(
                clipBehavior: Clip.none,
                children: [
                  Positioned.fill(
                    child: Container(
                      decoration: BoxDecoration(
                        color: mediaBg,
                        borderRadius: BorderRadius.circular(ZyntroRadii.media),
                      ),
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(ZyntroRadii.media),
                        child: (p.imageUrl != null && p.imageUrl!.isNotEmpty)
                            ? Padding(
                                padding: const EdgeInsets.all(4),
                                child: Image.network(
                                  p.imageUrl!,
                                  cacheWidth: 420,
                                  fit: BoxFit.contain,
                                  loadingBuilder: (context, child, loadingProgress) {
                                    if (loadingProgress == null) return child;
                                    return const ZyntroSkeletonBox(
                                      width: double.infinity,
                                      height: double.infinity,
                                      borderRadius: ZyntroRadii.media,
                                    );
                                  },
                                  errorBuilder: (_, _, _) => Center(
                                    child: ZyntroHardwareIcon(
                                      kind: p.kind,
                                      size: 38,
                                      accent: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                                    ),
                                  ),
                                ),
                              )
                            : Center(
                                child: ZyntroHardwareIcon(
                                  kind: p.kind,
                                  size: 38,
                                  accent: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                                ),
                              ),
                      ),
                    ),
                  ),
                  if (savingsLabel != null)
                    Positioned(
                      top: -4,
                      left: -4,
                      child: _DiscountCornerRibbon(
                        label: savingsLabel,
                        isArabic: widget.isArabic,
                      ),
                    ),
                  Positioned(
                    top: 6,
                    right: 6,
                    child: InkWell(
                      onTap: widget.onWishlistTap ?? () => setState(() => _liked = !_liked),
                      borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      child: Container(
                        width: 26,
                        height: 26,
                        decoration: BoxDecoration(
                          color: Theme.of(context).cardColor,
                          borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                        ),
                        child: Icon(
                          (widget.onWishlistTap != null ? widget.isWishlisted : _liked)
                              ? Icons.favorite_rounded
                              : Icons.favorite_border_rounded,
                          size: 14,
                          color: (widget.onWishlistTap != null ? widget.isWishlisted : _liked)
                              ? accent
                              : muted,
                        ),
                      ),
                    ),
                  ),
                  if (widget.onCompareTap != null)
                    Positioned(
                      top: 36,
                      right: 6,
                      child: InkWell(
                        onTap: widget.onCompareTap,
                        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                        child: Container(
                          width: 26,
                          height: 26,
                          decoration: BoxDecoration(
                            color: widget.inCompare ? accent : Theme.of(context).cardColor,
                            borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                          ),
                          child: Icon(
                            Icons.compare_arrows_rounded,
                            size: 14,
                            color: widget.inCompare ? Colors.white : muted,
                          ),
                        ),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(height: 8),

            // Brand & Rating
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  p.brand,
                  style: TextStyle(
                    fontSize: 10.5,
                    fontWeight: FontWeight.w500,
                    color: muted,
                  ),
                ),
                if (p.reviewCount > 0 || p.rating > 0)
                  Row(
                    children: [
                      Icon(Icons.star_rounded, size: 13, color: accent),
                      const SizedBox(width: 2),
                      Text(
                        p.rating.toStringAsFixed(1),
                        style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w500),
                      ),
                      if (p.reviewCount > 0) ...[
                        const SizedBox(width: 2),
                        Text(
                          '(${p.reviewCount})',
                          style: TextStyle(fontSize: 10, color: muted),
                        ),
                      ],
                    ],
                  )
                else
                  Text(
                    widget.isArabic ? 'جديد' : 'New',
                    style: TextStyle(fontSize: 10.5, fontWeight: FontWeight.w500, color: muted),
                  ),
              ],
            ),
            const SizedBox(height: 4),

            Text(
              widget.isArabic ? p.titleAr : p.titleEn,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(fontSize: 12.5, fontWeight: FontWeight.w600, height: 1.25),
            ),
            const SizedBox(height: 2),
            Text(
              p.specChip,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              textDirection: TextDirection.ltr,
              style: TextStyle(fontSize: 10.5, color: muted),
            ),

            const Spacer(),

            Text(
              '${formatEgp(p.priceEgp)} $currency',
              textDirection: TextDirection.ltr,
              style: TextStyle(
                fontSize: 14.5,
                fontWeight: FontWeight.w700,
                fontFeatures: const [FontFeature.tabularFigures()],
                color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
              ),
            ),
            Text(
              '${widget.isArabic ? 'من' : 'From'} ${formatEgp(p.monthlyInstallmentEgp)} $currency/${widget.isArabic ? 'شهر' : 'mo'}',
              style: TextStyle(fontSize: 10, fontWeight: FontWeight.w500, color: muted),
            ),
            const SizedBox(height: 8),

            // 8px Button
            SizedBox(
              width: double.infinity,
              height: 34,
              child: ElevatedButton.icon(
                onPressed: p.inStock ? widget.onAddToCart : null,
                icon: const Icon(Icons.add_shopping_cart_rounded, size: 14),
                label: Text(
                  p.inStock
                      ? (widget.isArabic ? 'أضف للسلة' : 'Add to cart')
                      : (widget.isArabic ? 'غير متوفر' : 'Out of stock'),
                  style: const TextStyle(fontSize: 11.5, fontWeight: FontWeight.w500),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _DiscountCornerRibbon extends StatelessWidget {
  const _DiscountCornerRibbon({
    required this.label,
    required this.isArabic,
  });

  final String label;
  final bool isArabic;

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: SizedBox(
        width: 78,
        height: 78,
        child: ClipRect(
          child: Stack(
            clipBehavior: Clip.none,
            children: [
              // 3D fold tabs tucked behind top and left edges
              Positioned.fill(
                child: CustomPaint(painter: _RibbonFoldPainter()),
              ),
              Positioned(
                top: 24.5,
                left: -25,
                child: Transform.rotate(
                  angle: -math.pi / 4,
                  child: Container(
                    width: 116,
                    height: 17,
                    padding: const EdgeInsets.symmetric(horizontal: 24),
                    alignment: Alignment.center,
                    decoration: BoxDecoration(
                      gradient: const LinearGradient(
                        begin: Alignment.topCenter,
                        end: Alignment.bottomCenter,
                        colors: [
                          Color(0xFFF87171),
                          Color(0xFFEF4444),
                          Color(0xFFDC2626),
                          Color(0xFFB91C1C),
                          Color(0xFF991B1B),
                        ],
                        stops: [0.0, 0.18, 0.55, 0.88, 1.0],
                      ),
                      border: Border.symmetric(
                        horizontal: BorderSide(
                          color: Colors.white.withValues(alpha: 0.38),
                          width: 0.6,
                        ),
                      ),
                      boxShadow: [
                        BoxShadow(
                          color: const Color(0xFF7F1D1D).withValues(alpha: 0.45),
                          blurRadius: 6,
                          offset: const Offset(0, 2),
                        ),
                      ],
                    ),
                    child: FittedBox(
                      fit: BoxFit.scaleDown,
                      child: Text(
                        label,
                        textDirection: isArabic ? TextDirection.rtl : TextDirection.ltr,
                        maxLines: 1,
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 8.5,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 0.1,
                          shadows: [
                            Shadow(
                              color: Color(0x88000000),
                              offset: Offset(0, 0.8),
                              blurRadius: 1.5,
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _RibbonFoldPainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()..color = const Color(0xFF7F1D1D);
    // Top-right behind-edge fold shadow
    final topFold = Path()
      ..moveTo(size.width, 0)
      ..lineTo(size.width, 4)
      ..lineTo(size.width - 4, 4)
      ..close();
    // Bottom-left behind-edge fold shadow
    final leftFold = Path()
      ..moveTo(0, size.height)
      ..lineTo(4, size.height - 4)
      ..lineTo(4, size.height)
      ..close();
    canvas.drawPath(topFold, paint);
    canvas.drawPath(leftFold, paint);
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}
