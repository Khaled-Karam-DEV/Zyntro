import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class LocationPickerSheet extends StatefulWidget {
  const LocationPickerSheet({
    super.key,
    required this.appState,
    this.apiClient,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<LocationPickerSheet> createState() => _LocationPickerSheetState();
}

class _LocationPickerSheetState extends State<LocationPickerSheet> {
  late final ZyntroApiClient _api;
  late final bool _ownsClient;
  final TextEditingController _searchController = TextEditingController();

  List<GovernorateZonesModel> _governorates = const [];
  List<UserAddressModel> _addresses = const [];
  String _selectedGovCode = 'ALL';
  String _query = '';
  bool _loading = true;
  bool _error = false;
  int _seq = 0;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _selectedGovCode = widget.appState.deliveryZone?.governorateCode ?? 'ALL';
    _loadData();
  }

  @override
  void dispose() {
    _searchController.dispose();
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  Future<void> _loadData() async {
    final seq = ++_seq;
    final locale = widget.appState.isArabic ? 'ar' : 'en';
    if (mounted) {
      setState(() {
        _loading = true;
        _error = false;
      });
    }
    try {
      final zonesFuture = _api.fetchDeliveryZones(locale: locale);
      final addrFuture = widget.appState.session != null
          ? _api
              .runWithRefresh(widget.appState, _api.fetchUserAddresses)
              .catchError((_) => const <UserAddressModel>[])
          : Future.value(const <UserAddressModel>[]);
      final zones = await zonesFuture;
      final addrs = await addrFuture;
      if (!mounted || seq != _seq) return;
      setState(() {
        _governorates = zones.governorates;
        _addresses = addrs;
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

  DeliveryZoneModel? _matchZoneForAddress(UserAddressModel addr) {
    final govLower = (addr.governorateCode ?? addr.governorate).trim().toLowerCase();
    final cityLower = addr.city.trim().toLowerCase();
    final areaLower = (addr.area ?? '').trim().toLowerCase();

    for (final gov in _governorates) {
      for (final z in gov.zones) {
        if (addr.zoneId != null && z.id == addr.zoneId) return z;
      }
    }
    for (final gov in _governorates) {
      final matchesGov = gov.code.toLowerCase() == govLower || gov.name.toLowerCase() == govLower;
      if (!matchesGov) continue;
      for (final z in gov.zones) {
        final zName = z.name.toLowerCase();
        if ((areaLower.isNotEmpty && zName.contains(areaLower)) ||
            (cityLower.isNotEmpty && zName.contains(cityLower))) {
          return z;
        }
      }
      if (gov.zones.isNotEmpty) return gov.zones.first;
    }
    return null;
  }

  List<DeliveryZoneModel> get _filteredZones {
    final q = _query.trim().toLowerCase();
    final out = <DeliveryZoneModel>[];
    for (final gov in _governorates) {
      if (q.isEmpty && _selectedGovCode != 'ALL' && gov.code != _selectedGovCode) {
        continue;
      }
      for (final z in gov.zones) {
        if (q.isNotEmpty) {
          final hay = '${z.name} ${z.governorateName} ${z.code}'.toLowerCase();
          if (!hay.contains(q)) continue;
        }
        out.add(z);
      }
    }
    return out;
  }

  void _pickZone(DeliveryZoneModel zone) {
    widget.appState.setDeliveryZone(
      DeliveryZoneSelection(
        zoneId: zone.id,
        governorateCode: zone.governorateCode,
        governorateName: zone.governorateName,
        zoneCode: zone.code,
        zoneName: zone.name,
        isExplicit: true,
      ),
    );
    Navigator.of(context).pop();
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
    final currency = isAr ? 'ج.م' : 'EGP';
    final zones = _filteredZones;
    final activeId = widget.appState.deliveryZone?.zoneId;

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
                              isAr ? 'اختر منطقة التوصيل' : 'Choose delivery area',
                              style: TextStyle(
                                fontSize: 16,
                                fontWeight: FontWeight.w700,
                                color: textPrimary,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              isAr
                                  ? 'تُضاف تفاصيل العنوان الكامل عند إتمام الطلب.'
                                  : 'Full street details are entered later at checkout.',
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
                Padding(
                  padding: const EdgeInsetsDirectional.symmetric(horizontal: 16),
                  child: TextField(
                    key: const Key('delivery_area_search'),
                    controller: _searchController,
                    onChanged: (v) => setState(() => _query = v),
                    decoration: InputDecoration(
                      hintText: isAr
                          ? 'ابحث عن المحافظة أو المنطقة...'
                          : 'Search governorate or area...',
                      prefixIcon: const Icon(Icons.search_rounded, size: 19),
                      filled: true,
                      fillColor: raised,
                      border: OutlineInputBorder(
                        borderRadius: BorderRadius.circular(999),
                        borderSide: BorderSide.none,
                      ),
                      contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 14),
                    ),
                  ),
                ),
                if (_query.trim().isEmpty && _governorates.isNotEmpty)
                  SizedBox(
                    height: 48,
                    child: ListView(
                      scrollDirection: Axis.horizontal,
                      padding: const EdgeInsetsDirectional.fromSTEB(16, 10, 16, 4),
                      children: [
                        Padding(
                          padding: const EdgeInsetsDirectional.only(end: 6),
                          child: ChoiceChip(
                            label: Text(isAr ? 'الكل' : 'All'),
                            selected: _selectedGovCode == 'ALL',
                            onSelected: (_) => setState(() => _selectedGovCode = 'ALL'),
                          ),
                        ),
                        for (final gov in _governorates)
                          Padding(
                            padding: const EdgeInsetsDirectional.only(end: 6),
                            child: ChoiceChip(
                              label: Text(gov.name),
                              selected: _selectedGovCode == gov.code,
                              onSelected: (_) => setState(() => _selectedGovCode = gov.code),
                            ),
                          ),
                      ],
                    ),
                  ),
                const SizedBox(height: 6),
                Expanded(
                  child: _loading
                      ? const Center(child: CircularProgressIndicator())
                      : _error
                          ? Center(
                              child: TextButton.icon(
                                onPressed: _loadData,
                                icon: const Icon(Icons.refresh_rounded),
                                label: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                              ),
                            )
                          : ListView(
                              controller: scrollController,
                              padding: const EdgeInsetsDirectional.fromSTEB(16, 4, 16, 24),
                              children: [
                                if (_addresses.isNotEmpty && _query.trim().isEmpty) ...[
                                  Padding(
                                    padding: const EdgeInsets.only(bottom: 6),
                                    child: Text(
                                      isAr ? 'العناوين المحفوظة' : 'SAVED ADDRESSES',
                                      style: TextStyle(
                                        fontSize: 11,
                                        fontWeight: FontWeight.w700,
                                        color: muted,
                                      ),
                                    ),
                                  ),
                                  for (final addr in _addresses)
                                    Builder(
                                      builder: (_) {
                                        final matched = _matchZoneForAddress(addr);
                                        if (matched == null) return const SizedBox.shrink();
                                        return Padding(
                                          padding: const EdgeInsets.only(bottom: 6),
                                          child: ListTile(
                                            tileColor: raised,
                                            shape: RoundedRectangleBorder(
                                              borderRadius: BorderRadius.circular(12),
                                            ),
                                            leading: Icon(Icons.home_outlined, color: accent),
                                            title: Text(
                                              '${addr.label} · ${addr.governorate}',
                                              style: TextStyle(
                                                fontSize: 13,
                                                fontWeight: FontWeight.w600,
                                                color: textPrimary,
                                              ),
                                            ),
                                            subtitle: Text(
                                              addr.area != null && addr.area!.isNotEmpty
                                                  ? '${addr.area}, ${addr.city}'
                                                  : addr.city,
                                              style: TextStyle(fontSize: 11.5, color: muted),
                                            ),
                                            onTap: () => _pickZone(matched),
                                          ),
                                        );
                                      },
                                    ),
                                  const SizedBox(height: 10),
                                ],
                                if (zones.isEmpty)
                                  Padding(
                                    padding: const EdgeInsets.all(24),
                                    child: Center(
                                      child: Text(
                                        isAr
                                            ? 'لا توجد مناطق توصيل مطابقة.'
                                            : 'No delivery areas match your search.',
                                        style: TextStyle(fontSize: 13, color: muted),
                                      ),
                                    ),
                                  )
                                else
                                  for (final z in zones)
                                    Padding(
                                      padding: const EdgeInsets.only(bottom: 6),
                                      child: Material(
                                        color: z.id == activeId ? textPrimary : raised,
                                        borderRadius: BorderRadius.circular(12),
                                        child: InkWell(
                                          borderRadius: BorderRadius.circular(12),
                                          onTap: () => _pickZone(z),
                                          child: Padding(
                                            padding: const EdgeInsetsDirectional.symmetric(
                                              horizontal: 14,
                                              vertical: 12,
                                            ),
                                            child: Row(
                                              children: [
                                                Icon(
                                                  Icons.location_on_outlined,
                                                  size: 18,
                                                  color: z.id == activeId ? bg : muted,
                                                ),
                                                const SizedBox(width: 10),
                                                Expanded(
                                                  child: Column(
                                                    crossAxisAlignment: CrossAxisAlignment.start,
                                                    children: [
                                                      Text(
                                                        z.name,
                                                        style: TextStyle(
                                                          fontSize: 13.5,
                                                          fontWeight: FontWeight.w600,
                                                          color: z.id == activeId ? bg : textPrimary,
                                                        ),
                                                      ),
                                                      Text(
                                                        z.homeDeliverySupported
                                                            ? '${z.governorateName} · ${z.minEtaDays}–${z.maxEtaDays} ${isAr ? 'أيام' : 'days'}'
                                                            : '${z.governorateName} · ${isAr ? 'استلام فقط' : 'Pickup only'}',
                                                        style: TextStyle(
                                                          fontSize: 11.5,
                                                          color: z.id == activeId
                                                              ? bg.withValues(alpha: 0.78)
                                                              : muted,
                                                        ),
                                                      ),
                                                    ],
                                                  ),
                                                ),
                                                if (z.homeDeliverySupported)
                                                  Text(
                                                    '${formatEgp(z.baseShippingFee.round())} $currency',
                                                    textDirection: TextDirection.ltr,
                                                    style: TextStyle(
                                                      fontSize: 12,
                                                      fontWeight: FontWeight.w700,
                                                      color: z.id == activeId ? bg : textPrimary,
                                                      fontFeatures: const [
                                                        FontFeature.tabularFigures(),
                                                      ],
                                                    ),
                                                  ),
                                                if (z.id == activeId) ...[
                                                  const SizedBox(width: 6),
                                                  Icon(Icons.check_rounded, size: 18, color: bg),
                                                ],
                                              ],
                                            ),
                                          ),
                                        ),
                                      ),
                                    ),
                              ],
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
