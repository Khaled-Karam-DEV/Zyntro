import 'package:flutter/material.dart';
import '../../core/theme/zyntro_theme.dart';
import '../../data/mock_catalog.dart';
import 'zyntro_hardware_icon.dart';

class ZyntroCategoryCard extends StatelessWidget {
  const ZyntroCategoryCard({
    super.key,
    required this.category,
    required this.isArabic,
    required this.onTap,
  });

  final CategoryModel category;
  final bool isArabic;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final surface = Theme.of(context).cardColor;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.card),
      child: Container(
        width: 144,
        padding: const EdgeInsetsDirectional.all(12),
        decoration: BoxDecoration(
          color: surface,
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
          border: Border.all(color: borderColor),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Container(
              padding: const EdgeInsetsDirectional.symmetric(horizontal: 8, vertical: 3),
              decoration: BoxDecoration(
                color: raised,
                borderRadius: BorderRadius.circular(ZyntroRadii.badge),
              ),
              child: Text(
                '${category.count} ${isArabic ? 'منتج' : 'items'}',
                style: TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w500,
                  color: muted,
                ),
              ),
            ),
            Center(
              child: ZyntroHardwareIcon(
                kind: category.kind,
                size: 32,
              ),
            ),
            Row(
              children: [
                Expanded(
                  child: Text(
                    isArabic ? category.nameAr : category.nameEn,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                  ),
                ),
                const SizedBox(width: 6),
                Container(
                  width: 24,
                  height: 24,
                  decoration: BoxDecoration(
                    color: raised,
                    borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                    border: Border.all(color: borderColor),
                  ),
                  child: Icon(
                    isArabic ? Icons.arrow_back_rounded : Icons.arrow_forward_rounded,
                    size: 13,
                    color: muted,
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
