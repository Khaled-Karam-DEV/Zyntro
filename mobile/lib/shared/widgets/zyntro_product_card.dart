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
  });

  final ProductModel product;
  final bool isArabic;
  final VoidCallback onAddToCart;
  final VoidCallback? onTap;

  @override
  State<ZyntroProductCard> createState() => _ZyntroProductCardState();
}

class _ZyntroProductCardState extends State<ZyntroProductCard> {
  bool _liked = false;

  @override
  Widget build(BuildContext context) {
    final p = widget.product;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final mediaBg = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final currency = widget.isArabic ? 'ج.م' : 'EGP';
    final badge = widget.isArabic ? p.badgeAr : p.badgeEn;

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
            Container(
              height: 108,
              width: double.infinity,
              decoration: BoxDecoration(
                color: mediaBg,
                borderRadius: BorderRadius.circular(ZyntroRadii.media),
              ),
              child: Stack(
                children: [
                  Positioned.fill(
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
                  if (badge != null)
                    PositionedDirectional(
                      top: 8,
                      start: 8,
                      child: Text(
                        badge,
                        textDirection: TextDirection.ltr,
                        style: TextStyle(
                          color: accent,
                          fontSize: 10.5,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  PositionedDirectional(
                    top: 6,
                    end: 6,
                    child: InkWell(
                      onTap: () => setState(() => _liked = !_liked),
                      borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      child: Container(
                        width: 26,
                        height: 26,
                        decoration: BoxDecoration(
                          color: Theme.of(context).cardColor,
                          borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                        ),
                        child: Icon(
                          _liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                          size: 14,
                          color: _liked ? accent : muted,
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
