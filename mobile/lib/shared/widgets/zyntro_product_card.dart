import 'package:flutter/material.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import 'zyntro_hardware_icon.dart';

class ZyntroProductCard extends StatefulWidget {
  const ZyntroProductCard({
    super.key,
    required this.product,
    required this.isArabic,
    required this.onAddToCart,
  });

  final ProductModel product;
  final bool isArabic;
  final VoidCallback onAddToCart;

  @override
  State<ZyntroProductCard> createState() => _ZyntroProductCardState();
}

class _ZyntroProductCardState extends State<ZyntroProductCard> {
  bool _liked = false;

  @override
  Widget build(BuildContext context) {
    final p = widget.product;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final mediaBg = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final currency = widget.isArabic ? 'ج.م' : 'EGP';
    final badge = widget.isArabic ? p.badgeAr : p.badgeEn;

    return Container(
      padding: const EdgeInsetsDirectional.all(10),
      decoration: BoxDecoration(
        color: Theme.of(context).cardColor,
        borderRadius: BorderRadius.circular(ZyntroRadii.card),
        border: Border.all(color: borderColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // 8px Media Stage
          Container(
            height: 108,
            width: double.infinity,
            decoration: BoxDecoration(
              color: mediaBg,
              borderRadius: BorderRadius.circular(ZyntroRadii.media),
              border: Border.all(color: borderColor),
            ),
            child: Stack(
              children: [
                Center(
                  child: ZyntroHardwareIcon(
                    kind: p.kind,
                    size: 38,
                    accent: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                  ),
                ),
                if (badge != null)
                  PositionedDirectional(
                    top: 8,
                    start: 8,
                    child: Container(
                      padding: const EdgeInsetsDirectional.symmetric(horizontal: 7, vertical: 3),
                      decoration: BoxDecoration(
                        color: Theme.of(context).cardColor,
                        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                        border: Border.all(color: borderColor),
                      ),
                      child: Text(
                        badge,
                        style: TextStyle(
                          color: accent,
                          fontSize: 9.5,
                          fontWeight: FontWeight.w600,
                        ),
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
                        border: Border.all(color: borderColor),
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
              Row(
                children: [
                  Icon(Icons.star_rounded, size: 13, color: muted),
                  const SizedBox(width: 2),
                  Text(
                    p.rating.toStringAsFixed(1),
                    style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w500),
                  ),
                ],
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
            style: TextStyle(fontSize: 10.5, color: muted),
          ),

          const Spacer(),

          Text(
            '${p.priceEgp} $currency',
            style: TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w600,
              color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
            ),
          ),
          Text(
            '${widget.isArabic ? 'من' : 'From'} ${p.monthlyInstallmentEgp} $currency/${widget.isArabic ? 'شهر' : 'mo'}',
            style: TextStyle(fontSize: 10, fontWeight: FontWeight.w500, color: muted),
          ),
          const SizedBox(height: 8),

          // 8px Button
          SizedBox(
            width: double.infinity,
            height: 34,
            child: ElevatedButton.icon(
              onPressed: widget.onAddToCart,
              icon: const Icon(Icons.add_shopping_cart_rounded, size: 14),
              label: Text(
                widget.isArabic ? 'أضف للسلة' : 'Add to cart',
                style: const TextStyle(fontSize: 11.5, fontWeight: FontWeight.w500),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
