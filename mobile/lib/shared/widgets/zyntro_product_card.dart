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
    final hasPhoto = p.imageUrl != null && p.imageUrl!.isNotEmpty;
    // Product photos have light backgrounds, so their stage stays light in dark mode.
    final darkMedia = isDark && !hasPhoto;
    final mediaBg = darkMedia ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final mediaFg = darkMedia ? ZyntroColors.darkText : ZyntroColors.lightText;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightRaised;
    final chipBorder = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final currency = widget.isArabic ? 'ج.م' : 'EGP';
    final savingsLabel = _computeSavingsLabel(p, widget.isArabic, currency);
    final wishlisted = widget.onWishlistTap != null ? widget.isWishlisted : _liked;
    final addLabel = p.inStock
        ? (widget.isArabic ? 'أضف للسلة' : 'Add to cart')
        : (widget.isArabic ? 'غير متوفر' : 'Out of stock');

    return InkWell(
      onTap: widget.onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.card),
      child: Container(
        padding: const EdgeInsetsDirectional.all(10),
        decoration: BoxDecoration(
          color: Theme.of(context).cardColor,
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
          border: Border.all(color: borderColor),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Zyntro Warm-Stone Square-Feel Media Stage
            SizedBox(
              height: 118,
              width: double.infinity,
              child: Stack(
                children: [
                  Positioned.fill(
                    child: Container(
                      decoration: BoxDecoration(
                        color: mediaBg,
                        borderRadius: BorderRadius.circular(ZyntroRadii.media),
                      ),
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(ZyntroRadii.media),
                        child: hasPhoto
                            ? Padding(
                                padding: const EdgeInsets.all(10),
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
                                      accent: mediaFg,
                                    ),
                                  ),
                                ),
                              )
                            : Center(
                                child: ZyntroHardwareIcon(
                                  kind: p.kind,
                                  size: 38,
                                  accent: mediaFg,
                                ),
                              ),
                      ),
                    ),
                  ),
                  if (!p.inStock)
                    PositionedDirectional(
                      bottom: 8,
                      start: 8,
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                        decoration: BoxDecoration(
                          color: Theme.of(context).cardColor,
                          borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                        ),
                        child: Text(
                          widget.isArabic ? 'غير متوفر' : 'Out of stock',
                          style: const TextStyle(
                            fontSize: 9.5,
                            fontWeight: FontWeight.w600,
                            color: ZyntroColors.hotRed,
                          ),
                        ),
                      ),
                    ),
                  // Top-end ghost wishlist button
                  PositionedDirectional(
                    top: 6,
                    end: 6,
                    child: InkWell(
                      onTap: widget.onWishlistTap ?? () => setState(() => _liked = !_liked),
                      customBorder: const CircleBorder(),
                      child: SizedBox(
                        width: 28,
                        height: 28,
                        child: Icon(
                          wishlisted ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                          size: 18,
                          color: wishlisted ? accent : mediaFg,
                        ),
                      ),
                    ),
                  ),
                  // Top-start subtle compare toggle
                  if (widget.onCompareTap != null)
                    PositionedDirectional(
                      top: 6,
                      start: 6,
                      child: InkWell(
                        onTap: widget.onCompareTap,
                        customBorder: const CircleBorder(),
                        child: Container(
                          width: 26,
                          height: 26,
                          decoration: BoxDecoration(
                            color: widget.inCompare
                                ? accent
                                : Theme.of(context).cardColor.withValues(alpha: 0.9),
                            shape: BoxShape.circle,
                          ),
                          child: Icon(
                            Icons.compare_arrows_rounded,
                            size: 14,
                            color: widget.inCompare ? Colors.white : muted,
                          ),
                        ),
                      ),
                    ),
                  // Bottom-end signature Zyntro Orange Circular + Quick-Add
                  PositionedDirectional(
                    bottom: 8,
                    end: 8,
                    child: Semantics(
                      button: true,
                      enabled: p.inStock,
                      label: addLabel,
                      child: InkWell(
                        onTap: p.inStock ? widget.onAddToCart : null,
                        customBorder: const CircleBorder(),
                        child: Container(
                          width: 34,
                          height: 34,
                          decoration: BoxDecoration(
                            color: p.inStock ? accent : ZyntroColors.lightBorder,
                            shape: BoxShape.circle,
                          ),
                          child: Icon(
                            Icons.add_rounded,
                            size: 20,
                            color: p.inStock ? Colors.white : ZyntroColors.disabledIcon,
                          ),
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 10),

            // Bold Price + Optional Strikethrough
            Wrap(
              crossAxisAlignment: WrapCrossAlignment.center,
              spacing: 6,
              children: [
                Text(
                  '${formatEgp(p.priceEgp)} $currency',
                  textDirection: TextDirection.ltr,
                  style: TextStyle(
                    fontSize: 14.5,
                    fontWeight: FontWeight.w800,
                    letterSpacing: -0.3,
                    fontFeatures: const [FontFeature.tabularFigures()],
                    color: textPrimary,
                  ),
                ),
                if (p.oldPriceEgp != null && p.oldPriceEgp! > p.priceEgp)
                  Text(
                    formatEgp(p.oldPriceEgp!),
                    textDirection: TextDirection.ltr,
                    style: TextStyle(
                      fontSize: 10.5,
                      decoration: TextDecoration.lineThrough,
                      fontFeatures: const [FontFeature.tabularFigures()],
                      color: muted,
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 2),

            // Monthly installment line
            Text(
              '${widget.isArabic ? 'من' : 'From'} ${formatEgp(p.monthlyInstallmentEgp)} $currency/${widget.isArabic ? 'شهر' : 'mo'}',
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(fontSize: 10, fontWeight: FontWeight.w400, color: muted),
            ),

            // Inline Zyntro Orange Savings Promo Text
            if (savingsLabel != null) ...[
              const SizedBox(height: 2),
              Text(
                savingsLabel,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 10.5,
                  fontWeight: FontWeight.w600,
                  color: accent,
                ),
              ),
            ],

            const SizedBox(height: 6),

            // Brand + Rating
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Expanded(
                  child: Text(
                    p.brand,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: textPrimary,
                    ),
                  ),
                ),
                if (p.reviewCount > 0 || p.rating > 0)
                  Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(Icons.star_rounded, size: 12, color: accent),
                      const SizedBox(width: 2),
                      Text(
                        p.rating.toStringAsFixed(1),
                        style: const TextStyle(fontSize: 10.5, fontWeight: FontWeight.w500),
                      ),
                    ],
                  ),
              ],
            ),
            const SizedBox(height: 2),

            // 2-line product title
            Text(
              widget.isArabic ? p.titleAr : p.titleEn,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w400,
                height: 1.25,
                color: isDark ? ZyntroColors.darkMuted : ZyntroColors.lightSecondary,
              ),
            ),

            const Spacer(),

            // Pill spec chip
            if (p.specChip.isNotEmpty)
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                  border: Border.all(color: chipBorder),
                ),
                child: Text(
                  p.specChip,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  textDirection: TextDirection.ltr,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w500,
                    color: textPrimary,
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
