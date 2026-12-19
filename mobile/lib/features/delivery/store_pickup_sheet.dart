import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class StorePickupSheet extends StatefulWidget {
  const StorePickupSheet({
    super.key,
    required this.appState,
    required this.productSlug,
    this.sku,
    this.defaultGovernorateCode,
    this.apiClient,
  });

  final AppState appState;
  final String productSlug;
  final String? sku;
  final String? defaultGovernorateCode;
  final ZyntroApiClient? apiClient;

  @override
  State<StorePickupSheet> createState() => _StorePickupSheetState();
}

class _StorePickupSheetState extends State<StorePickupSheet> {
  late final ZyntroApiClient _api;
  late final bool _ownsClient;
  PickupStoresResponseModel? _data;
  String _govFilter = 'ALL';
  bool _loading = true;
  bool _error = false;
  int _seq = 0;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _loadStores();
  }

  @override
  void dispose() {
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  Future<void> _loadStores() async {
    final seq = ++_seq;
    final locale = widget.appState.isArabic ? 'ar' : 'en';
    if (mounted) {
      setState(() {
        _loading = true;
        _error = false;
      });
    }
    try {
      final res = await _api.fetchPickupStores(
        productSlug: widget.productSlug,
        sku: widget.sku,
        governorateCode: widget.defaultGovernorateCode,
        locale: locale,
      );
      if (!mounted || seq != _seq) return;
      setState(() {
        _data = res;
        _loading = false;
      });
    } catch (_) {
      if (!mounted || seq != _seq) return;
      setState(() {
        _error = true;
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final bg = isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    const positive = Color(0xFF15803D);

    final govMap = <String, String>{};
    if (_data != null) {
      for (final s in _data!.stores) {
        govMap.putIfAbsent(s.governorateCode, () => s.governorateName);
      }
    }
    final stores = _data == null
        ? const <PickupStoreModel>[]
        : (_govFilter == 'ALL'
            ? _data!.stores
            : _data!.stores.where((s) => s.governorateCode == _govFilter).toList());

    return Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: DraggableScrollableSheet(
        initialChildSize: 0.78,
        minChildSize: 0.45,
        maxChildSize: 0.94,
        builder: (context, scrollController) {
          return Container(
            decoration: BoxDecoration(
              color: bg,
              borderRadius: const BorderRadius.vertical(top: Radius.circular(20)),
            ),
            child: Column(
              children: [
                const SizedBox(height: 10),
                Container(
                  width: 38,
                  height: 4,
                  decoration: BoxDecoration(
                    color: muted.withValues(alpha: 0.4),
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
                Padding(
                  padding: const EdgeInsetsDirectional.fromSTEB(18, 12, 10, 8),
                  child: Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              isAr ? 'الاستلام من الفروع' : 'Store pickup availability',
                              style: TextStyle(
                                fontSize: 16,
                                fontWeight: FontWeight.w700,
                                color: textPrimary,
                              ),
                            ),
                            if (_data != null)
                              Text(
                                isAr
                                    ? '${_data!.readyStoreCount} من ${_data!.totalStoreCount} فرع جاهز خلال ساعتين'
                                    : '${_data!.readyStoreCount} of ${_data!.totalStoreCount} branches ready in 2 hours',
                                style: TextStyle(fontSize: 11.5, color: muted),
                              ),
                          ],
                        ),
                      ),
                      IconButton(
                        onPressed: () => Navigator.of(context).pop(),
                        icon: Icon(Icons.close_rounded, color: textPrimary),
                      ),
                    ],
                  ),
                ),
                if (govMap.length > 1)
                  SizedBox(
                    height: 46,
                    child: ListView(
                      scrollDirection: Axis.horizontal,
                      padding: const EdgeInsetsDirectional.fromSTEB(16, 4, 16, 6),
                      children: [
                        Padding(
                          padding: const EdgeInsetsDirectional.only(end: 6),
                          child: ChoiceChip(
                            label: Text(isAr ? 'الكل' : 'All'),
                            selected: _govFilter == 'ALL',
                            onSelected: (_) => setState(() => _govFilter = 'ALL'),
                          ),
                        ),
                        for (final entry in govMap.entries)
                          Padding(
                            padding: const EdgeInsetsDirectional.only(end: 6),
                            child: ChoiceChip(
                              label: Text(entry.value),
                              selected: _govFilter == entry.key,
                              onSelected: (_) => setState(() => _govFilter = entry.key),
                            ),
                          ),
                      ],
                    ),
                  ),
                Expanded(
                  child: _loading
                      ? const Center(child: CircularProgressIndicator())
                      : _error
                          ? Center(
                              child: TextButton.icon(
                                onPressed: _loadStores,
                                icon: const Icon(Icons.refresh_rounded),
                                label: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                              ),
                            )
                          : ListView.builder(
                              controller: scrollController,
                              padding: const EdgeInsetsDirectional.fromSTEB(16, 8, 16, 24),
                              itemCount: stores.length,
                              itemBuilder: (context, index) {
                                final s = stores[index];
                                final isReady = s.pickupStatus == 'READY_IN_2_HOURS';
                                final isSoon = s.pickupStatus == 'AVAILABLE_IN_2_DAYS';
                                final pillBg = isReady
                                    ? positive
                                    : (isSoon ? textPrimary : raised);
                                final pillFg = (isReady || isSoon)
                                    ? (isReady ? Colors.white : bg)
                                    : muted;

                                return Container(
                                  margin: const EdgeInsets.only(bottom: 10),
                                  padding: const EdgeInsetsDirectional.all(14),
                                  decoration: BoxDecoration(
                                    color: raised,
                                    borderRadius: BorderRadius.circular(14),
                                  ),
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      Row(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Icon(Icons.storefront_outlined, size: 18, color: accent),
                                          const SizedBox(width: 8),
                                          Expanded(
                                            child: Column(
                                              crossAxisAlignment: CrossAxisAlignment.start,
                                              children: [
                                                Text(
                                                  s.name,
                                                  style: TextStyle(
                                                    fontSize: 13.5,
                                                    fontWeight: FontWeight.w700,
                                                    color: textPrimary,
                                                  ),
                                                ),
                                                Text(
                                                  s.governorateName,
                                                  style: TextStyle(fontSize: 11.5, color: muted),
                                                ),
                                              ],
                                            ),
                                          ),
                                          Container(
                                            padding: const EdgeInsets.symmetric(
                                              horizontal: 9,
                                              vertical: 4,
                                            ),
                                            decoration: BoxDecoration(
                                              color: pillBg,
                                              borderRadius: BorderRadius.circular(999),
                                            ),
                                            child: Text(
                                              s.pickupLabel,
                                              style: TextStyle(
                                                fontSize: 10.5,
                                                fontWeight: FontWeight.w600,
                                                color: pillFg,
                                              ),
                                            ),
                                          ),
                                        ],
                                      ),
                                      const SizedBox(height: 8),
                                      Text(
                                        s.address,
                                        style: TextStyle(fontSize: 12, color: muted, height: 1.35),
                                      ),
                                      const SizedBox(height: 6),
                                      Wrap(
                                        spacing: 12,
                                        runSpacing: 4,
                                        children: [
                                          Text(
                                            s.workingHours,
                                            style: TextStyle(fontSize: 11, color: muted),
                                          ),
                                          Text(
                                            s.phone,
                                            textDirection: TextDirection.ltr,
                                            style: TextStyle(
                                              fontSize: 11.5,
                                              fontWeight: FontWeight.w600,
                                              color: accent,
                                            ),
                                          ),
                                          Text(
                                            isAr ? 'استلام مجاني' : 'Free pickup',
                                            style: const TextStyle(
                                              fontSize: 11,
                                              fontWeight: FontWeight.w700,
                                              color: positive,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ],
                                  ),
                                );
                              },
                            ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}
