import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/theme/zyntro_theme.dart';

class ActiveFilterChips extends StatelessWidget {
  const ActiveFilterChips({
    super.key,
    required this.params,
    required this.facets,
    required this.isArabic,
    required this.onChanged,
    this.showCategoryChip = false,
  });

  final SearchFilterParams params;
  final SearchFacetsModel facets;
  final bool isArabic;
  final ValueChanged<SearchFilterParams> onChanged;
  final bool showCategoryChip;

  String _formatBound(double value) {
    if (value == value.roundToDouble()) {
      return value.round().toString();
    }
    return value.toString();
  }

  String _brandLabel(String slug) {
    for (final b in facets.brands) {
      if (b.value == slug) return b.label;
    }
    return slug;
  }

  String _categoryLabel(String slug) {
    for (final c in facets.categories) {
      if (c.value == slug) return c.label;
    }
    return slug;
  }

  SpecFacetModel? _findSpec(String key) {
    for (final s in facets.specs) {
      if (s.key == key) return s;
    }
    return null;
  }

  String _specOptionLabel(SpecFacetModel? spec, String value) {
    if (spec != null) {
      for (final opt in spec.options) {
        if (opt.value == value) return opt.label;
      }
    }
    return value;
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final chipBg = accent.withValues(alpha: isDark ? 0.16 : 0.10);
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final currency = isArabic ? 'ج.م' : 'EGP';

    final chips = <Widget>[];

    if (showCategoryChip &&
        params.category != null &&
        params.category!.trim().isNotEmpty &&
        params.category != 'all') {
      final catSlug = params.category!.trim();
      chips.add(
        _RemovableFilterChip(
          label: '${isArabic ? 'القسم' : 'Category'}: ${_categoryLabel(catSlug)}',
          background: chipBg,
          foreground: accent,
          onRemove: () => onChanged(params.copyWith(clearCategory: true, page: 0)),
        ),
      );
    }

    for (final brandSlug in params.brands) {
      chips.add(
        _RemovableFilterChip(
          label: _brandLabel(brandSlug),
          background: chipBg,
          foreground: accent,
          onRemove: () {
            final nextBrands = params.brands.where((b) => b != brandSlug).toList();
            onChanged(params.copyWith(brands: nextBrands, page: 0));
          },
        ),
      );
    }

    if (params.minPrice != null || params.maxPrice != null) {
      final String priceLabel;
      if (params.minPrice != null && params.maxPrice != null) {
        priceLabel =
            '${formatEgp(params.minPrice!)} – ${formatEgp(params.maxPrice!)} $currency';
      } else if (params.minPrice != null) {
        priceLabel = '${isArabic ? 'من' : 'Min'} ${formatEgp(params.minPrice!)} $currency';
      } else {
        priceLabel = '${isArabic ? 'حتى' : 'Max'} ${formatEgp(params.maxPrice!)} $currency';
      }
      chips.add(
        _RemovableFilterChip(
          label: priceLabel,
          background: chipBg,
          foreground: accent,
          onRemove: () => onChanged(
            params.copyWith(clearMinPrice: true, clearMaxPrice: true, page: 0),
          ),
        ),
      );
    }

    if (params.inStock) {
      chips.add(
        _RemovableFilterChip(
          label: isArabic ? 'المتوفر فقط' : 'In stock',
          background: chipBg,
          foreground: accent,
          onRemove: () => onChanged(params.copyWith(inStock: false, page: 0)),
        ),
      );
    }

    if (params.discounted) {
      chips.add(
        _RemovableFilterChip(
          label: isArabic ? 'عروض وخصومات' : 'On sale',
          background: chipBg,
          foreground: accent,
          onRemove: () => onChanged(params.copyWith(discounted: false, page: 0)),
        ),
      );
    }

    if (params.minRating != null && params.minRating! > 0) {
      chips.add(
        _RemovableFilterChip(
          label: '${_formatBound(params.minRating!)}★+',
          background: chipBg,
          foreground: accent,
          onRemove: () => onChanged(params.copyWith(clearMinRating: true, page: 0)),
        ),
      );
    }

    for (final entry in params.specValues.entries) {
      final spec = _findSpec(entry.key);
      final specName = spec?.label ?? entry.key;
      final unitSuffix =
          (spec?.unit != null && spec!.unit!.isNotEmpty) ? ' ${spec.unit}' : '';
      final isBool = spec?.dataType.toUpperCase() == 'BOOLEAN';

      for (final val in entry.value) {
        final displayVal = isBool
            ? (val.toLowerCase() == 'true'
                ? (isArabic ? 'نعم' : 'Yes')
                : (isArabic ? 'لا' : 'No'))
            : '${_specOptionLabel(spec, val)}$unitSuffix';
        chips.add(
          _RemovableFilterChip(
            label: '$specName: $displayVal',
            background: chipBg,
            foreground: accent,
            onRemove: () {
              final nextMap = <String, List<String>>{
                for (final e in params.specValues.entries)
                  e.key: List<String>.from(e.value),
              };
              final updatedList =
                  (nextMap[entry.key] ?? []).where((v) => v != val).toList();
              if (updatedList.isEmpty) {
                nextMap.remove(entry.key);
              } else {
                nextMap[entry.key] = updatedList;
              }
              onChanged(params.copyWith(specValues: nextMap, page: 0));
            },
          ),
        );
      }
    }

    final rangeKeys = <String>{...params.specMin.keys, ...params.specMax.keys};
    for (final key in rangeKeys) {
      final spec = _findSpec(key);
      final specName = spec?.label ?? key;
      final unitSuffix =
          (spec?.unit != null && spec!.unit!.isNotEmpty) ? ' ${spec.unit}' : '';
      final minVal = params.specMin[key];
      final maxVal = params.specMax[key];
      final String rangeText;
      if (minVal != null && maxVal != null) {
        rangeText = '${_formatBound(minVal)}–${_formatBound(maxVal)}$unitSuffix';
      } else if (minVal != null) {
        rangeText = '≥ ${_formatBound(minVal)}$unitSuffix';
      } else {
        rangeText = '≤ ${_formatBound(maxVal!)}$unitSuffix';
      }
      chips.add(
        _RemovableFilterChip(
          label: '$specName: $rangeText',
          background: chipBg,
          foreground: accent,
          onRemove: () {
            final nextMin = Map<String, double>.from(params.specMin)..remove(key);
            final nextMax = Map<String, double>.from(params.specMax)..remove(key);
            onChanged(
              params.copyWith(specMin: nextMin, specMax: nextMax, page: 0),
            );
          },
        ),
      );
    }

    if (chips.isEmpty) {
      return const SizedBox.shrink();
    }

    return SizedBox(
      height: 34,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: chips.length + 1,
        separatorBuilder: (_, _) => const SizedBox(width: 8),
        itemBuilder: (context, index) {
          if (index == chips.length) {
            return InkWell(
              key: const Key('clear_all_filters_chip'),
              onTap: () => onChanged(
                params.clearFilters(
                  keepQuery: true,
                  keepCategory: !showCategoryChip,
                  keepSort: true,
                ),
              ),
              borderRadius: BorderRadius.circular(ZyntroRadii.button),
              child: Container(
                padding: const EdgeInsetsDirectional.symmetric(horizontal: 10, vertical: 6),
                alignment: Alignment.center,
                child: Text(
                  isArabic ? 'مسح الكل' : 'Clear all',
                  style: TextStyle(
                    fontSize: 11.5,
                    fontWeight: FontWeight.w600,
                    color: muted,
                  ),
                ),
              ),
            );
          }
          return chips[index];
        },
      ),
    );
  }
}

class _RemovableFilterChip extends StatelessWidget {
  const _RemovableFilterChip({
    required this.label,
    required this.background,
    required this.foreground,
    required this.onRemove,
  });

  final String label;
  final Color background;
  final Color foreground;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onRemove,
      borderRadius: BorderRadius.circular(ZyntroRadii.button),
      child: Container(
        padding: const EdgeInsetsDirectional.fromSTEB(10, 6, 8, 6),
        decoration: BoxDecoration(
          color: background,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              label,
              style: TextStyle(
                fontSize: 11.5,
                fontWeight: FontWeight.w600,
                color: foreground,
              ),
            ),
            const SizedBox(width: 5),
            Icon(Icons.close_rounded, size: 14, color: foreground),
          ],
        ),
      ),
    );
  }
}
