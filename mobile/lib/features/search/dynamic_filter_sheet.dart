import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/theme/zyntro_theme.dart';

Future<SearchFilterParams?> showDynamicFilterSheet({
  required BuildContext context,
  required SearchFilterParams initialParams,
  required SearchFacetsModel facets,
  required bool isArabic,
  bool showCategories = false,
}) {
  return showModalBottomSheet<SearchFilterParams>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (ctx) {
      return Padding(
        padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(ctx).bottom),
        child: DraggableScrollableSheet(
          initialChildSize: 0.78,
          minChildSize: 0.45,
          maxChildSize: 0.94,
          expand: false,
          builder: (_, scrollController) {
            return DynamicFilterSheet(
              scrollController: scrollController,
              initialParams: initialParams,
              facets: facets,
              isArabic: isArabic,
              showCategories: showCategories,
            );
          },
        ),
      );
    },
  );
}

class DynamicFilterSheet extends StatefulWidget {
  const DynamicFilterSheet({
    super.key,
    required this.initialParams,
    required this.facets,
    required this.isArabic,
    this.showCategories = false,
    this.scrollController,
  });

  final SearchFilterParams initialParams;
  final SearchFacetsModel facets;
  final bool isArabic;
  final bool showCategories;
  final ScrollController? scrollController;

  @override
  State<DynamicFilterSheet> createState() => _DynamicFilterSheetState();
}

class _DynamicFilterSheetState extends State<DynamicFilterSheet> {
  late SearchFilterParams _draft;
  late final TextEditingController _minPriceCtrl;
  late final TextEditingController _maxPriceCtrl;
  final Map<String, TextEditingController> _specMinCtrls = {};
  final Map<String, TextEditingController> _specMaxCtrls = {};
  ScrollController? _ownedScrollController;

  ScrollController get _scrollController {
    return widget.scrollController ?? (_ownedScrollController ??= ScrollController());
  }

  @override
  void initState() {
    super.initState();
    _draft = _cloneParams(widget.initialParams);
    _minPriceCtrl = TextEditingController(
      text: _draft.minPrice != null ? _formatNumber(_draft.minPrice!) : '',
    );
    _maxPriceCtrl = TextEditingController(
      text: _draft.maxPrice != null ? _formatNumber(_draft.maxPrice!) : '',
    );
    _syncSpecControllersFromDraft();
  }

  @override
  void dispose() {
    _minPriceCtrl.dispose();
    _maxPriceCtrl.dispose();
    for (final ctrl in _specMinCtrls.values) {
      ctrl.dispose();
    }
    for (final ctrl in _specMaxCtrls.values) {
      ctrl.dispose();
    }
    _ownedScrollController?.dispose();
    super.dispose();
  }

  SearchFilterParams _cloneParams(SearchFilterParams source) {
    return source.copyWith(
      brands: List<String>.from(source.brands),
      specValues: {
        for (final entry in source.specValues.entries)
          entry.key: List<String>.from(entry.value),
      },
      specMin: Map<String, double>.from(source.specMin),
      specMax: Map<String, double>.from(source.specMax),
    );
  }

  void _syncSpecControllersFromDraft() {
    final numericKeys = <String>{
      for (final spec in widget.facets.specs)
        if (spec.dataType.toUpperCase() == 'NUMBER') spec.key,
      ..._draft.specMin.keys,
      ..._draft.specMax.keys,
    };
    for (final key in numericKeys) {
      final minVal = _draft.specMin[key];
      final maxVal = _draft.specMax[key];
      final minCtrl = _specMinCtrls.putIfAbsent(key, TextEditingController.new);
      final maxCtrl = _specMaxCtrls.putIfAbsent(key, TextEditingController.new);
      minCtrl.text = minVal != null ? _formatNumber(minVal) : '';
      maxCtrl.text = maxVal != null ? _formatNumber(maxVal) : '';
    }
  }

  String _formatNumber(double v) {
    if (v == v.roundToDouble()) return v.round().toString();
    return v.toString();
  }

  double? _parsePositiveDouble(String raw) {
    final trimmed = raw.trim();
    if (trimmed.isEmpty) return null;
    final parsed = double.tryParse(trimmed);
    if (parsed == null || parsed < 0) return null;
    return parsed;
  }

  SearchFilterParams _collectDraftWithTextInputs() {
    var minPrice = _parsePositiveDouble(_minPriceCtrl.text);
    var maxPrice = _parsePositiveDouble(_maxPriceCtrl.text);
    if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
      final tmp = minPrice;
      minPrice = maxPrice;
      maxPrice = tmp;
    }

    final nextSpecMin = <String, double>{};
    final nextSpecMax = <String, double>{};
    final numericKeys = <String>{..._specMinCtrls.keys, ..._specMaxCtrls.keys};
    for (final key in numericKeys) {
      var minSpec = _parsePositiveDouble(_specMinCtrls[key]?.text ?? '');
      var maxSpec = _parsePositiveDouble(_specMaxCtrls[key]?.text ?? '');
      if (minSpec != null && maxSpec != null && minSpec > maxSpec) {
        final tmp = minSpec;
        minSpec = maxSpec;
        maxSpec = tmp;
      }
      if (minSpec != null) nextSpecMin[key] = minSpec;
      if (maxSpec != null) nextSpecMax[key] = maxSpec;
    }

    return _draft.copyWith(
      minPrice: minPrice,
      clearMinPrice: minPrice == null,
      maxPrice: maxPrice,
      clearMaxPrice: maxPrice == null,
      specMin: nextSpecMin,
      specMax: nextSpecMax,
      page: 0,
    );
  }

  void _clearSpecTextControllers() {
    for (final ctrl in _specMinCtrls.values) {
      ctrl.clear();
    }
    for (final ctrl in _specMaxCtrls.values) {
      ctrl.clear();
    }
  }

  void _selectCategory(String? nextCategory) {
    setState(() {
      final updated = _draft.withCategory(nextCategory, resetPage: false);
      final clearedSpecs = updated.category != _draft.category;
      _draft = updated;
      if (clearedSpecs) {
        _clearSpecTextControllers();
      }
    });
  }

  void _resetAll() {
    setState(() {
      _draft = _draft.clearFilters(
        keepQuery: true,
        keepCategory: !widget.showCategories,
        keepSort: true,
      );
      _minPriceCtrl.clear();
      _maxPriceCtrl.clear();
      _clearSpecTextControllers();
    });
  }

  void _apply() {
    final result = _collectDraftWithTextInputs();
    Navigator.of(context).pop(result);
  }

  void _toggleBrand(String slug) {
    setState(() {
      final next = List<String>.from(_draft.brands);
      if (next.contains(slug)) {
        next.remove(slug);
      } else {
        next.add(slug);
      }
      _draft = _draft.copyWith(brands: next);
    });
  }

  void _toggleSpecValue(String key, String value) {
    setState(() {
      final nextMap = <String, List<String>>{
        for (final entry in _draft.specValues.entries)
          entry.key: List<String>.from(entry.value),
      };
      final list = nextMap.putIfAbsent(key, () => <String>[]);
      if (list.contains(value)) {
        list.remove(value);
      } else {
        list.add(value);
      }
      if (list.isEmpty) {
        nextMap.remove(key);
      }
      _draft = _draft.copyWith(specValues: nextMap);
    });
  }

  void _setBooleanSpec(String key, bool enabled) {
    setState(() {
      final nextMap = <String, List<String>>{
        for (final entry in _draft.specValues.entries)
          entry.key: List<String>.from(entry.value),
      };
      if (enabled) {
        nextMap[key] = ['true'];
      } else {
        nextMap.remove(key);
      }
      _draft = _draft.copyWith(specValues: nextMap);
    });
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final surface = Theme.of(context).cardColor;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final border = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final activeCount = _collectDraftWithTextInputs().countActiveFilters(
      includeCategory: widget.showCategories,
    );

    final brandOptions = <FacetOptionModel>[
      ...widget.facets.brands,
      for (final selected in _draft.brands)
        if (!widget.facets.brands.any((b) => b.value == selected))
          FacetOptionModel(value: selected, label: selected, count: 0, selected: true),
    ];

    final priceRange = widget.facets.priceRange;
    final currency = isAr ? 'ج.م' : 'EGP';

    return Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: Container(
        decoration: BoxDecoration(
          color: surface,
          borderRadius: const BorderRadius.vertical(top: Radius.circular(20)),
        ),
        child: Column(
          children: [
            const SizedBox(height: 10),
            Container(
              width: 36,
              height: 4,
              decoration: BoxDecoration(
                color: muted.withValues(alpha: 0.35),
                borderRadius: BorderRadius.circular(2),
              ),
            ),
            Padding(
              padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 8, 8),
              child: Row(
                children: [
                  Text(
                    isAr ? 'الفلاتر' : 'Filters',
                    style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
                  ),
                  if (activeCount > 0) ...[
                    const SizedBox(width: 8),
                    Container(
                      padding: const EdgeInsetsDirectional.symmetric(
                        horizontal: 8,
                        vertical: 2,
                      ),
                      decoration: BoxDecoration(
                        color: accent,
                        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
                      ),
                      child: Text(
                        '$activeCount',
                        style: const TextStyle(
                          fontSize: 11.5,
                          fontWeight: FontWeight.w700,
                          color: Colors.white,
                          fontFeatures: [FontFeature.tabularFigures()],
                        ),
                      ),
                    ),
                  ],
                  const Spacer(),
                  IconButton(
                    key: const Key('filter_close_btn'),
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.close_rounded),
                  ),
                ],
              ),
            ),
            Divider(height: 1, thickness: 1, color: border),
            Expanded(
              child: ListView(
                controller: _scrollController,
                padding: const EdgeInsetsDirectional.fromSTEB(16, 16, 16, 24),
                children: [
                  if (widget.showCategories && widget.facets.categories.isNotEmpty) ...[
                    _SectionHeading(title: isAr ? 'الأقسام' : 'Categories'),
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        _SheetChoiceChip(
                          label: isAr ? 'الكل' : 'All',
                          selected: _draft.category == null ||
                              _draft.category!.isEmpty ||
                              _draft.category == 'all',
                          accent: accent,
                          raised: raised,
                          onTap: () => _selectCategory(null),
                        ),
                        for (final cat in widget.facets.categories)
                          _SheetChoiceChip(
                            label: '${cat.label} (${cat.count})',
                            selected: _draft.category == cat.value,
                            accent: accent,
                            raised: raised,
                            onTap: () => _selectCategory(
                              _draft.category == cat.value ? null : cat.value,
                            ),
                          ),
                      ],
                    ),
                    const SizedBox(height: 20),
                  ],

                  if (brandOptions.isNotEmpty) ...[
                    _SectionHeading(title: isAr ? 'الماركات' : 'Brands'),
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        for (final brand in brandOptions)
                          _SheetChoiceChip(
                            label: brand.count > 0
                                ? '${brand.label} (${brand.count})'
                                : brand.label,
                            selected: _draft.brands.contains(brand.value),
                            accent: accent,
                            raised: raised,
                            onTap: () => _toggleBrand(brand.value),
                          ),
                      ],
                    ),
                    const SizedBox(height: 20),
                  ],

                  _SectionHeading(
                    title: isAr ? 'نطاق السعر ($currency)' : 'Price range ($currency)',
                  ),
                  if (priceRange.min != null || priceRange.max != null) ...[
                    const SizedBox(height: 4),
                    Text(
                      isAr
                          ? 'المتاح: ${priceRange.min != null ? formatEgp(priceRange.min!) : '0'} – ${priceRange.max != null ? formatEgp(priceRange.max!) : '∞'} $currency'
                          : 'Bounds: ${priceRange.min != null ? formatEgp(priceRange.min!) : '0'} – ${priceRange.max != null ? formatEgp(priceRange.max!) : '∞'} $currency',
                      style: TextStyle(
                        fontSize: 11.5,
                        color: muted,
                        fontFeatures: const [FontFeature.tabularFigures()],
                      ),
                    ),
                  ],
                  const SizedBox(height: 10),
                  Row(
                    children: [
                      Expanded(
                        child: TextField(
                          key: const Key('filter_min_price_input'),
                          controller: _minPriceCtrl,
                          textDirection: TextDirection.ltr,
                          keyboardType:
                              const TextInputType.numberWithOptions(decimal: true),
                          inputFormatters: [
                            FilteringTextInputFormatter.allow(RegExp(r'[0-9.]')),
                          ],
                          onChanged: (_) => setState(() {}),
                          decoration: InputDecoration(
                            labelText: isAr ? 'الحد الأدنى ($currency)' : 'Min ($currency)',
                            hintText: priceRange.min != null
                                ? _formatNumber(priceRange.min!)
                                : '0',
                          ),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: TextField(
                          key: const Key('filter_max_price_input'),
                          controller: _maxPriceCtrl,
                          textDirection: TextDirection.ltr,
                          keyboardType:
                              const TextInputType.numberWithOptions(decimal: true),
                          inputFormatters: [
                            FilteringTextInputFormatter.allow(RegExp(r'[0-9.]')),
                          ],
                          onChanged: (_) => setState(() {}),
                          decoration: InputDecoration(
                            labelText: isAr ? 'الحد الأقصى ($currency)' : 'Max ($currency)',
                            hintText: priceRange.max != null
                                ? _formatNumber(priceRange.max!)
                                : '',
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 20),

                  _SectionHeading(
                    title: isAr ? 'التوفر والعروض' : 'Availability & deals',
                  ),
                  const SizedBox(height: 6),
                  _SwitchFacetRow(
                    switchKey: const Key('filter_in_stock_switch'),
                    label: isAr ? 'المتوفر فقط' : 'In stock only',
                    count: widget.facets.inStockCount,
                    value: _draft.inStock,
                    accent: accent,
                    muted: muted,
                    onChanged: (val) =>
                        setState(() => _draft = _draft.copyWith(inStock: val)),
                  ),
                  _SwitchFacetRow(
                    switchKey: const Key('filter_discounted_switch'),
                    label: isAr ? 'عروض وخصومات' : 'On sale',
                    count: widget.facets.discountedCount,
                    value: _draft.discounted,
                    accent: accent,
                    muted: muted,
                    onChanged: (val) =>
                        setState(() => _draft = _draft.copyWith(discounted: val)),
                  ),
                  const SizedBox(height: 16),

                  _SectionHeading(title: isAr ? 'أقل تقييم' : 'Minimum rating'),
                  const SizedBox(height: 10),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      for (final rating in const [4.0, 3.0])
                        _SheetChoiceChip(
                          label: '${rating.toInt()}★+',
                          selected: _draft.minRating == rating,
                          accent: accent,
                          raised: raised,
                          onTap: () => setState(() {
                            final already = _draft.minRating == rating;
                            _draft = already
                                ? _draft.copyWith(clearMinRating: true)
                                : _draft.copyWith(minRating: rating);
                          }),
                        ),
                    ],
                  ),

                  if (widget.facets.specs.isNotEmpty) ...[
                    const SizedBox(height: 22),
                    _SectionHeading(
                      title: isAr ? 'المواصفات الفنية' : 'Specifications',
                    ),
                    const SizedBox(height: 12),
                    for (final spec in widget.facets.specs)
                      _buildSpecFacetSection(
                        spec: spec,
                        isAr: isAr,
                        accent: accent,
                        raised: raised,
                        muted: muted,
                      ),
                  ],
                ],
              ),
            ),
            Container(
              decoration: BoxDecoration(
                color: surface,
                border: Border(top: BorderSide(color: border)),
              ),
              child: SafeArea(
                top: false,
                child: Padding(
                  padding: const EdgeInsetsDirectional.fromSTEB(16, 12, 16, 12),
                  child: Row(
                    children: [
                      OutlinedButton(
                        key: const Key('filter_reset_btn'),
                        onPressed: _resetAll,
                        child: Text(isAr ? 'إعادة ضبط' : 'Reset'),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: ElevatedButton(
                          key: const Key('filter_apply_btn'),
                          onPressed: _apply,
                          child: Text(
                            activeCount > 0
                                ? '${isAr ? 'تطبيق الفلاتر' : 'Apply Filters'} ($activeCount)'
                                : (isAr ? 'تطبيق الفلاتر' : 'Apply Filters'),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildSpecFacetSection({
    required SpecFacetModel spec,
    required bool isAr,
    required Color accent,
    required Color raised,
    required Color muted,
  }) {
    final type = spec.dataType.toUpperCase();
    final hasUnit = spec.unit != null && spec.unit!.trim().isNotEmpty;
    final title = hasUnit ? '${spec.label} (${spec.unit})' : spec.label;

    if (type == 'BOOLEAN') {
      final selected = (_draft.specValues[spec.key] ?? const [])
          .any((v) => v.toLowerCase() == 'true');
      var trueCount = 0;
      for (final opt in spec.options) {
        if (opt.value.toLowerCase() == 'true') {
          trueCount = opt.count;
          break;
        }
      }
      return Padding(
        padding: const EdgeInsets.only(bottom: 12),
        child: _SwitchFacetRow(
          switchKey: Key('filter_spec_bool_${spec.key}'),
          label: title,
          count: trueCount,
          value: selected,
          accent: accent,
          muted: muted,
          onChanged: (val) => _setBooleanSpec(spec.key, val),
        ),
      );
    }

    if (type == 'NUMBER') {
      final minCtrl =
          _specMinCtrls.putIfAbsent(spec.key, TextEditingController.new);
      final maxCtrl =
          _specMaxCtrls.putIfAbsent(spec.key, TextEditingController.new);
      final selectedValues = _draft.specValues[spec.key] ?? const <String>[];
      final unitSuffix = hasUnit ? ' (${spec.unit})' : '';

      return Padding(
        padding: const EdgeInsets.only(bottom: 16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              title,
              style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
            ),
            if (spec.minValue != null || spec.maxValue != null) ...[
              const SizedBox(height: 2),
              Text(
                '${spec.minValue != null ? _formatNumber(spec.minValue!) : '0'} – ${spec.maxValue != null ? _formatNumber(spec.maxValue!) : '∞'}${hasUnit ? ' ${spec.unit}' : ''}',
                textDirection: TextDirection.ltr,
                style: TextStyle(
                  fontSize: 11,
                  color: muted,
                  fontFeatures: const [FontFeature.tabularFigures()],
                ),
              ),
            ],
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    key: Key('filter_spec_min_${spec.key}'),
                    controller: minCtrl,
                    textDirection: TextDirection.ltr,
                    keyboardType:
                        const TextInputType.numberWithOptions(decimal: true),
                    inputFormatters: [
                      FilteringTextInputFormatter.allow(RegExp(r'[0-9.]')),
                    ],
                    onChanged: (_) => setState(() {}),
                    decoration: InputDecoration(
                      labelText: '${isAr ? 'من' : 'Min'}$unitSuffix',
                      hintText: spec.minValue != null
                          ? _formatNumber(spec.minValue!)
                          : '',
                    ),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: TextField(
                    key: Key('filter_spec_max_${spec.key}'),
                    controller: maxCtrl,
                    textDirection: TextDirection.ltr,
                    keyboardType:
                        const TextInputType.numberWithOptions(decimal: true),
                    inputFormatters: [
                      FilteringTextInputFormatter.allow(RegExp(r'[0-9.]')),
                    ],
                    onChanged: (_) => setState(() {}),
                    decoration: InputDecoration(
                      labelText: '${isAr ? 'إلى' : 'Max'}$unitSuffix',
                      hintText: spec.maxValue != null
                          ? _formatNumber(spec.maxValue!)
                          : '',
                    ),
                  ),
                ),
              ],
            ),
            if (spec.options.isNotEmpty) ...[
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final opt in spec.options)
                    _SheetChoiceChip(
                      label: opt.count > 0
                          ? '${opt.label}${hasUnit ? ' ${spec.unit}' : ''} (${opt.count})'
                          : '${opt.label}${hasUnit ? ' ${spec.unit}' : ''}',
                      selected: selectedValues.contains(opt.value),
                      accent: accent,
                      raised: raised,
                      onTap: () => _toggleSpecValue(spec.key, opt.value),
                    ),
                ],
              ),
            ],
          ],
        ),
      );
    }

    // ENUM / MULTI_ENUM (or fallback with options)
    final selectedValues = _draft.specValues[spec.key] ?? const <String>[];
    final options = <FacetOptionModel>[
      ...spec.options,
      for (final val in selectedValues)
        if (!spec.options.any((o) => o.value == val))
          FacetOptionModel(value: val, label: val, count: 0, selected: true),
    ];
    if (options.isEmpty) {
      return const SizedBox.shrink();
    }

    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: 8),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final opt in options)
                _SheetChoiceChip(
                  label: opt.count > 0
                      ? '${opt.label} (${opt.count})'
                      : opt.label,
                  selected: selectedValues.contains(opt.value),
                  accent: accent,
                  raised: raised,
                  onTap: () => _toggleSpecValue(spec.key, opt.value),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

class _SectionHeading extends StatelessWidget {
  const _SectionHeading({required this.title});

  final String title;

  @override
  Widget build(BuildContext context) {
    return Text(
      title,
      style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700),
    );
  }
}

class _SwitchFacetRow extends StatelessWidget {
  const _SwitchFacetRow({
    required this.switchKey,
    required this.label,
    required this.count,
    required this.value,
    required this.accent,
    required this.muted,
    required this.onChanged,
  });

  final Key switchKey;
  final String label;
  final int count;
  final bool value;
  final Color accent;
  final Color muted;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Expanded(
          child: Row(
            children: [
              Flexible(
                child: Text(
                  label,
                  style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500),
                ),
              ),
              if (count > 0) ...[
                const SizedBox(width: 6),
                Text(
                  '($count)',
                  style: TextStyle(
                    fontSize: 12,
                    color: muted,
                    fontFeatures: const [FontFeature.tabularFigures()],
                  ),
                ),
              ],
            ],
          ),
        ),
        Switch.adaptive(
          key: switchKey,
          value: value,
          activeTrackColor: accent,
          onChanged: onChanged,
        ),
      ],
    );
  }
}

class _SheetChoiceChip extends StatelessWidget {
  const _SheetChoiceChip({
    required this.label,
    required this.selected,
    required this.accent,
    required this.raised,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final Color accent;
  final Color raised;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(ZyntroRadii.button),
      child: Container(
        padding: const EdgeInsetsDirectional.symmetric(horizontal: 12, vertical: 8),
        decoration: BoxDecoration(
          color: selected ? accent : raised,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
            color: selected
                ? Colors.white
                : (isDark ? ZyntroColors.darkText : ZyntroColors.lightText),
          ),
        ),
      ),
    );
  }
}
