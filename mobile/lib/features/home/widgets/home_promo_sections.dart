import 'package:flutter/material.dart';
import '../../../core/theme/zyntro_theme.dart';

const Set<String> bundledBrandAssetSlugs = {
  'samsung',
  'apple',
  'lg',
  'sony',
  'asus',
  'xiaomi',
  'tornado',
  'sonos',
  'bosch',
  'hp',
};

const List<({String slug, String name})> defaultBrandShopItems = [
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

class HomeBrandShopStrip extends StatelessWidget {
  const HomeBrandShopStrip({
    super.key,
    required this.brands,
    required this.isArabic,
    required this.borderColor,
    required this.textPrimary,
    required this.onSelectBrand,
  });

  final List<({String slug, String name})> brands;
  final bool isArabic;
  final Color borderColor;
  final Color textPrimary;
  final ValueChanged<String> onSelectBrand;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(16, 18, 16, 10),
          child: Text(
            isArabic ? 'تسوق حسب الماركة' : 'BRAND SHOP',
            style: TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w800,
              letterSpacing: isArabic ? 0 : 0.2,
              color: textPrimary,
            ),
          ),
        ),
        SizedBox(
          height: 82,
          child: ListView.separated(
            padding: const EdgeInsetsDirectional.symmetric(horizontal: 16),
            scrollDirection: Axis.horizontal,
            itemCount: brands.length,
            separatorBuilder: (_, _) => const SizedBox(width: 12),
            itemBuilder: (context, index) {
              final brand = brands[index];
              final slugKey = brand.slug.toLowerCase();
              final hasBundledAsset = bundledBrandAssetSlugs.contains(slugKey);
              return Semantics(
                button: true,
                label: brand.name,
                child: InkWell(
                  onTap: () => onSelectBrand(brand.name),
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
                    child: hasBundledAsset
                        ? Image.asset(
                            'assets/images/brands/$slugKey.png',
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
                          )
                        : Center(
                            child: Text(
                              brand.name,
                              maxLines: 2,
                              textAlign: TextAlign.center,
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
              );
            },
          ),
        ),
      ],
    );
  }
}

class HomeCarePromoBanner extends StatelessWidget {
  const HomeCarePromoBanner({
    super.key,
    required this.isArabic,
    required this.onExplore,
  });

  final bool isArabic;
  final VoidCallback onExplore;

  @override
  Widget build(BuildContext context) {
    return Padding(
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
                        isArabic ? 'زينترو كير' : 'ZYNTRO CARE',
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
                    isArabic ? 'حماية وضمان لأجهزتك' : 'Device protection & care',
                    style: const TextStyle(
                      fontSize: 17,
                      fontWeight: FontWeight.w800,
                      color: Colors.white,
                    ),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    isArabic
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
              onPressed: onExplore,
              child: Text(isArabic ? 'استكشف' : 'Explore'),
            ),
          ],
        ),
      ),
    );
  }
}
