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

  static const Set<String> _studioImageSlugs = {
    'phones',
    'smartwatches',
    'laptops',
    'tvs',
    'appliances',
    'audio',
    'gaming',
  };

  final CategoryModel category;
  final bool isArabic;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final surface = Theme.of(context).cardColor;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final assetPath = _studioImageSlugs.contains(category.id)
        ? 'assets/images/categories/${category.id}.jpg'
        : null;

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.card),
      child: Container(
        width: 144,
        padding: const EdgeInsetsDirectional.all(10),
        decoration: BoxDecoration(
          color: surface,
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Expanded(
              child: ClipRRect(
                borderRadius: BorderRadius.circular(10),
                child: Container(
                  width: double.infinity,
                  color: const Color(0xFFF1F4F8),
                  child: assetPath != null
                      ? Image.asset(
                          assetPath,
                          fit: BoxFit.cover,
                          errorBuilder: (_, _, _) => Center(
                            child: ZyntroHardwareIcon(
                              kind: category.kind,
                              size: 36,
                            ),
                          ),
                        )
                      : Center(
                          child: ZyntroHardwareIcon(
                            kind: category.kind,
                            size: 36,
                          ),
                        ),
                ),
              ),
            ),
            const SizedBox(height: 8),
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
                Icon(
                  isArabic ? Icons.arrow_back_rounded : Icons.arrow_forward_rounded,
                  size: 14,
                  color: muted,
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
