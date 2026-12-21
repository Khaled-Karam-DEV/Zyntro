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
    final tileBg = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final assetPath = _studioImageSlugs.contains(category.id)
        ? 'assets/images/categories/${category.id}.jpg'
        : null;

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.category),
      child: Container(
        width: 124,
        padding: const EdgeInsetsDirectional.all(12),
        decoration: BoxDecoration(
          color: tileBg,
          borderRadius: BorderRadius.circular(ZyntroRadii.category),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              isArabic ? category.nameAr : category.nameEn,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 12.5,
                fontWeight: FontWeight.w600,
                height: 1.2,
                color: textPrimary,
              ),
            ),
            const SizedBox(height: 8),
            Expanded(
              child: ClipRRect(
                borderRadius: BorderRadius.circular(8),
                child: SizedBox(
                  width: double.infinity,
                  child: assetPath != null
                      ? Image.asset(
                          assetPath,
                          cacheWidth: 320,
                          fit: BoxFit.contain,
                          errorBuilder: (_, _, _) => Center(
                            child: ZyntroHardwareIcon(
                              kind: category.kind,
                              size: 36,
                              accent: textPrimary,
                            ),
                          ),
                        )
                      : Center(
                          child: ZyntroHardwareIcon(
                            kind: category.kind,
                            size: 36,
                            accent: textPrimary,
                          ),
                        ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
