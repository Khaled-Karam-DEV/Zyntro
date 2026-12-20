import 'package:flutter/material.dart';
import '../../../core/network/zyntro_api_client.dart';
import '../../../core/state/app_state.dart';
import '../../../core/theme/zyntro_theme.dart';
import '../../products/product_detail_screen.dart';

class ComparisonScreen extends StatefulWidget {
  const ComparisonScreen({
    super.key,
    required this.appState,
    this.apiClient,
    this.initialSlugs,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;
  final List<String>? initialSlugs;

  @override
  State<ComparisonScreen> createState() => _ComparisonScreenState();
}

class _ComparisonScreenState extends State<ComparisonScreen> {
  static const double _labelColWidth = 116;
  static const double _productColWidth = 156;

  late final ZyntroApiClient _api;
  late final bool _ownsClient;

  final ScrollController _headerHScroll = ScrollController();
  final ScrollController _bodyHScroll = ScrollController();
  bool _syncingScroll = false;

  List<String>? _overrideSlugs;
  late String _lastLocale;
  ProductComparisonModel? _data;
  bool _loading = false;
  String? _error;
  bool _onlyDifferences = false;
  int _requestSeq = 0;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _overrideSlugs = widget.initialSlugs == null ? null : List<String>.from(widget.initialSlugs!);
    _lastLocale = widget.appState.locale.languageCode;
    widget.appState.addListener(_onAppStateChanged);
    _headerHScroll.addListener(() => _syncScroll(_headerHScroll, _bodyHScroll));
    _bodyHScroll.addListener(() => _syncScroll(_bodyHScroll, _headerHScroll));
    _loadComparison();
  }

  void _onAppStateChanged() {
    final currentLocale = widget.appState.locale.languageCode;
    if (currentLocale != _lastLocale) {
      _lastLocale = currentLocale;
      _loadComparison();
    }
  }

  @override
  void dispose() {
    widget.appState.removeListener(_onAppStateChanged);
    _headerHScroll.dispose();
    _bodyHScroll.dispose();
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  void _syncScroll(ScrollController source, ScrollController target) {
    if (_syncingScroll || !target.hasClients) return;
    _syncingScroll = true;
    try {
      final offset = source.offset.clamp(
        target.position.minScrollExtent,
        target.position.maxScrollExtent,
      );
      if ((target.offset - offset).abs() > 0.5) {
        target.jumpTo(offset);
      }
    } finally {
      _syncingScroll = false;
    }
  }

  List<String> get _activeSlugs {
    if (_overrideSlugs != null) {
      return _overrideSlugs!;
    }
    return widget.appState.compareSlugs;
  }

  Future<void> _loadComparison() async {
    final slugs = _activeSlugs;
    if (slugs.isEmpty) {
      if (mounted) {
        setState(() {
          _data = null;
          _loading = false;
          _error = null;
        });
      }
      return;
    }
    final seq = ++_requestSeq;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final result = await _api.fetchProductComparison(
        slugs,
        widget.appState.isArabic ? 'ar' : 'en',
      );
      if (!mounted || seq != _requestSeq) return;
      setState(() {
        _data = result;
        _loading = false;
      });
    } catch (err) {
      if (!mounted || seq != _requestSeq) return;
      setState(() {
        _error = err.toString();
        _loading = false;
      });
    }
  }

  void _removeProduct(String slug) {
    widget.appState.removeCompareSlug(slug);
    if (_overrideSlugs != null) {
      _overrideSlugs!.removeWhere((s) => s.toLowerCase() == slug.toLowerCase());
    }
    _loadComparison();
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final surface = isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final border = isDark ? Colors.white12 : Colors.black12;

    return Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: Scaffold(
        appBar: AppBar(
          title: Text(isAr ? 'مقارنة المنتجات' : 'Compare Products'),
          actions: [
            if ((_data?.products.isNotEmpty ?? false))
              TextButton(
                onPressed: () {
                  widget.appState.clearCompare();
                  if (_overrideSlugs != null) {
                    _overrideSlugs!.clear();
                  }
                  setState(() => _data = null);
                },
                child: Text(
                  isAr ? 'مسح الكل' : 'Clear all',
                  style: TextStyle(color: muted, fontSize: 12.5),
                ),
              ),
          ],
        ),
        body: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? Center(
                    child: SingleChildScrollView(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(Icons.error_outline_rounded, size: 42, color: muted),
                          const SizedBox(height: 12),
                          Text(_error!, textAlign: TextAlign.center),
                          const SizedBox(height: 12),
                          ElevatedButton(
                            onPressed: _loadComparison,
                            child: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                          ),
                        ],
                      ),
                    ),
                  )
                : (_data == null || _data!.products.isEmpty)
                    ? Center(
                        child: Padding(
                          padding: const EdgeInsets.all(24),
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.compare_arrows_rounded, size: 52, color: accent),
                              const SizedBox(height: 12),
                              Text(
                                isAr ? 'لا توجد منتجات للمقارنة' : 'No products to compare',
                                style: TextStyle(
                                  fontSize: 17,
                                  fontWeight: FontWeight.w700,
                                  color: textPrimary,
                                ),
                              ),
                              const SizedBox(height: 6),
                              Text(
                                isAr
                                    ? 'أضف من 2 إلى 4 منتجات من الكتالوج لمقارنة المواصفات.'
                                    : 'Add 2 to 4 products from the catalog to compare specs.',
                                textAlign: TextAlign.center,
                                style: TextStyle(fontSize: 13, color: muted),
                              ),
                            ],
                          ),
                        ),
                      )
                    : _buildComparisonBody(
                        context,
                        data: _data!,
                        isAr: isAr,
                        surface: surface,
                        raised: raised,
                        textPrimary: textPrimary,
                        muted: muted,
                        accent: accent,
                        border: border,
                      ),
      ),
    );
  }

  Widget _buildComparisonBody(
    BuildContext context, {
    required ProductComparisonModel data,
    required bool isAr,
    required Color surface,
    required Color raised,
    required Color textPrimary,
    required Color muted,
    required Color accent,
    required Color border,
  }) {
    final products = data.products;
    final filteredGroups = _onlyDifferences
        ? data.specGroups
            .map((g) => ComparisonSpecGroupModel(
                  groupLabel: g.groupLabel,
                  rows: g.rows.where((r) => r.hasDifference).toList(),
                ))
            .where((g) => g.rows.isNotEmpty)
            .toList()
        : data.specGroups;

    final totalDataWidth = products.length * _productColWidth;

    return Column(
      children: [
        // Filter chip bar + notices
        if (data.droppedSlugs.isNotEmpty || data.categoryMismatchWarning || products.length >= 2)
          Container(
            width: double.infinity,
            padding: const EdgeInsetsDirectional.fromSTEB(14, 8, 14, 8),
            color: surface,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (data.droppedSlugs.isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 6),
                    child: Wrap(
                      spacing: 4,
                      runSpacing: 2,
                      children: [
                        Text(
                          isAr
                              ? 'تم تخطي منتجات غير متاحة:'
                              : 'Skipped unavailable products:',
                          style: const TextStyle(fontSize: 11.5, color: Colors.amber),
                        ),
                        Directionality(
                          textDirection: TextDirection.ltr,
                          child: Text(
                            data.droppedSlugs.join(', '),
                            style: const TextStyle(fontSize: 11.5, color: Colors.amber),
                          ),
                        ),
                      ],
                    ),
                  ),
                if (data.categoryMismatchWarning)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 6),
                    child: Text(
                      isAr
                          ? 'المنتجات من أقسام مختلفة — المواصفات الناقصة تظهر كـ —.'
                          : 'Different categories — missing specs appear as —.',
                      style: TextStyle(fontSize: 11.5, color: accent),
                    ),
                  ),
                if (products.length >= 2)
                  FilterChip(
                    selected: _onlyDifferences,
                    label: Text(
                      isAr ? 'الاختلافات فقط' : 'Differences only',
                      style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                    ),
                    onSelected: (v) => setState(() => _onlyDifferences = v),
                  ),
              ],
            ),
          ),

        // Sticky top product cards row synchronized with body scroll
        Container(
          decoration: BoxDecoration(
            color: surface,
            border: Border(bottom: BorderSide(color: border)),
          ),
          child: Row(
            children: [
              SizedBox(
                width: _labelColWidth,
                child: Padding(
                  padding: const EdgeInsetsDirectional.fromSTEB(12, 12, 8, 12),
                  child: Text(
                    isAr ? 'المنتج' : 'Product',
                    style: TextStyle(
                      fontSize: 11.5,
                      fontWeight: FontWeight.w700,
                      color: muted,
                    ),
                  ),
                ),
              ),
              Expanded(
                child: SingleChildScrollView(
                  controller: _headerHScroll,
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: products.map((p) {
                      return SizedBox(
                        width: _productColWidth,
                        child: _buildHeaderCard(
                          context,
                          product: p,
                          isAr: isAr,
                          raised: raised,
                          textPrimary: textPrimary,
                          muted: muted,
                          accent: accent,
                        ),
                      );
                    }).toList(),
                  ),
                ),
              ),
            ],
          ),
        ),

        // Scrollable grouped spec matrix with pinned start label column
        Expanded(
          child: SingleChildScrollView(
            padding: const EdgeInsets.only(bottom: 28),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Pinned label column
                SizedBox(
                  width: _labelColWidth,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      _labelCell(isAr ? 'الموديل' : 'Model', surface, muted, border),
                      _labelCell(isAr ? 'الضمان' : 'Warranty', surface, muted, border),
                      for (final group in filteredGroups) ...[
                        _groupHeaderCell(group.groupLabel, raised, textPrimary),
                        for (final row in group.rows)
                          _labelCell(
                            row.label,
                            row.hasDifference ? raised.withValues(alpha: 0.65) : surface,
                            row.hasDifference ? textPrimary : muted,
                            border,
                            dotColor: row.hasDifference ? accent : null,
                            bold: row.hasDifference,
                          ),
                      ],
                    ],
                  ),
                ),

                // Horizontally scrollable values grid
                Expanded(
                  child: SingleChildScrollView(
                    controller: _bodyHScroll,
                    scrollDirection: Axis.horizontal,
                    child: SizedBox(
                      width: totalDataWidth,
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          _valueRow(
                            products.map((p) => (p.modelNumber ?? '—', p.modelNumber == null, true)).toList(),
                            surface,
                            textPrimary,
                            muted,
                            border,
                          ),
                          _valueRow(
                            products
                                .map((p) => (
                                      p.warrantySummary ?? (isAr ? 'غير محدد' : '—'),
                                      p.warrantySummary == null,
                                      false,
                                    ))
                                .toList(),
                            surface,
                            textPrimary,
                            muted,
                            border,
                          ),
                          for (final group in filteredGroups) ...[
                            Container(height: 36, color: raised),
                            for (final row in group.rows)
                              _valueRow(
                                row.values
                                    .map((v) => (v.display, v.missing, !v.missing))
                                    .toList(),
                                row.hasDifference ? raised.withValues(alpha: 0.65) : surface,
                                textPrimary,
                                muted,
                                border,
                                bold: row.hasDifference,
                              ),
                          ],
                          if (_onlyDifferences && filteredGroups.isEmpty)
                            Padding(
                              padding: const EdgeInsets.all(24),
                              child: Text(
                                isAr
                                    ? 'جميع المواصفات متطابقة بين هذه المنتجات.'
                                    : 'All compared specifications match.',
                                style: TextStyle(fontSize: 13, color: muted),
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
        ),
      ],
    );
  }

  Widget _buildHeaderCard(
    BuildContext context, {
    required ComparedProductModel product,
    required bool isAr,
    required Color raised,
    required Color textPrimary,
    required Color muted,
    required Color accent,
  }) {
    final currency = isAr ? 'ج.م' : 'EGP';
    return Padding(
      padding: const EdgeInsetsDirectional.fromSTEB(6, 10, 6, 10),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Stack(
            children: [
              InkWell(
                onTap: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(
                    builder: (_) => ProductDetailScreen(
                      slug: product.slug,
                      appState: widget.appState,
                      apiClient: _api,
                    ),
                  ),
                ),
                borderRadius: BorderRadius.circular(12),
                child: Container(
                  height: 76,
                  width: double.infinity,
                  decoration: BoxDecoration(
                    color: raised,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: (() {
                    final resolved = _api.resolveMediaUrl(product.primaryImageUrl);
                    return (resolved != null && resolved.isNotEmpty)
                        ? Padding(
                            padding: const EdgeInsets.all(6),
                            child: Image.network(
                              resolved,
                              cacheWidth: 260,
                              fit: BoxFit.contain,
                              errorBuilder: (_, _, _) => Icon(
                                Icons.compare_arrows_rounded,
                                color: muted,
                              ),
                            ),
                          )
                        : Icon(Icons.compare_arrows_rounded, color: muted);
                  })(),
                ),
              ),
              PositionedDirectional(
                top: 4,
                end: 4,
                child: InkWell(
                  onTap: () => _removeProduct(product.slug),
                  borderRadius: BorderRadius.circular(12),
                  child: Container(
                    width: 22,
                    height: 22,
                    decoration: BoxDecoration(
                      color: Theme.of(context).cardColor.withValues(alpha: 0.92),
                      shape: BoxShape.circle,
                    ),
                    child: Icon(Icons.close_rounded, size: 13, color: muted),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            product.name,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w600, color: textPrimary),
          ),
          const SizedBox(height: 4),
          Directionality(
            textDirection: TextDirection.ltr,
            child: Text(
              '${formatEgp(product.minPrice.round())} $currency',
              style: TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w800,
                color: accent,
                fontFeatures: const [FontFeature.tabularFigures()],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _groupHeaderCell(String label, Color bg, Color fg) {
    return Container(
      height: 36,
      padding: const EdgeInsetsDirectional.fromSTEB(12, 0, 8, 0),
      alignment: AlignmentDirectional.centerStart,
      color: bg,
      child: Text(
        label,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w800, color: fg),
      ),
    );
  }

  Widget _labelCell(
    String text,
    Color bg,
    Color fg,
    Color border, {
    Color? dotColor,
    bool bold = false,
  }) {
    return Container(
      height: 46,
      padding: const EdgeInsetsDirectional.fromSTEB(12, 4, 8, 4),
      alignment: AlignmentDirectional.centerStart,
      decoration: BoxDecoration(
        color: bg,
        border: Border(bottom: BorderSide(color: border)),
      ),
      child: Row(
        children: [
          if (dotColor != null) ...[
            Container(
              width: 6,
              height: 6,
              decoration: BoxDecoration(color: dotColor, shape: BoxShape.circle),
            ),
            const SizedBox(width: 6),
          ],
          Expanded(
            child: Text(
              text,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 11.5,
                fontWeight: bold ? FontWeight.w700 : FontWeight.w600,
                color: fg,
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _valueRow(
    List<(String, bool, bool)> cells,
    Color bg,
    Color textPrimary,
    Color muted,
    Color border, {
    bool bold = false,
  }) {
    return Container(
      height: 46,
      decoration: BoxDecoration(
        color: bg,
        border: Border(bottom: BorderSide(color: border)),
      ),
      child: Row(
        children: cells.map((cell) {
          final (display, missing, isLtr) = cell;
          final textWidget = Text(
            display,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              fontSize: 11.5,
              fontWeight: bold && !missing ? FontWeight.w700 : FontWeight.w500,
              color: missing ? muted : textPrimary,
              fontFeatures: const [FontFeature.tabularFigures()],
            ),
          );
          return SizedBox(
            width: _productColWidth,
            child: Padding(
              padding: const EdgeInsetsDirectional.fromSTEB(8, 4, 8, 4),
              child: Align(
                alignment: AlignmentDirectional.centerStart,
                child: isLtr
                    ? Directionality(textDirection: TextDirection.ltr, child: textWidget)
                    : textWidget,
              ),
            ),
          );
        }).toList(),
      ),
    );
  }
}
