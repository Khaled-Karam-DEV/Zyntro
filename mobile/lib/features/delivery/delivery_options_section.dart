import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import 'location_picker_sheet.dart';
import 'store_pickup_sheet.dart';

class DeliveryOptionsSection extends StatefulWidget {
  const DeliveryOptionsSection({
    super.key,
    required this.appState,
    required this.productSlug,
    this.sku,
    this.apiClient,
  });

  final AppState appState;
  final String productSlug;
  final String? sku;
  final ZyntroApiClient? apiClient;

  @override
  State<DeliveryOptionsSection> createState() => _DeliveryOptionsSectionState();
}

class _DeliveryOptionsSectionState extends State<DeliveryOptionsSection> {
  late final ZyntroApiClient _api;
  late final bool _ownsClient;
  DeliveryEstimateModel? _estimate;
  bool _loading = true;
  bool _error = false;
  int _seq = 0;
  String? _lastQueryKey;
  int? _openFaqIndex = 0;

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    widget.appState.addListener(_handleStateChange);
    _loadEstimateIfChanged(force: true);
  }

  @override
  void didUpdateWidget(covariant DeliveryOptionsSection oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.appState != widget.appState) {
      oldWidget.appState.removeListener(_handleStateChange);
      widget.appState.addListener(_handleStateChange);
    }
    if (oldWidget.productSlug != widget.productSlug || oldWidget.sku != widget.sku) {
      _loadEstimateIfChanged(force: true);
    }
  }

  @override
  void dispose() {
    widget.appState.removeListener(_handleStateChange);
    if (_ownsClient) {
      _api.close();
    }
    super.dispose();
  }

  void _handleStateChange() {
    _loadEstimateIfChanged();
  }

  Future<void> _loadEstimateIfChanged({bool force = false}) async {
    final locale = widget.appState.isArabic ? 'ar' : 'en';
    final zoneId = widget.appState.deliveryZone?.zoneId ?? '';
    final key = '$locale|$zoneId|${widget.productSlug}|${widget.sku ?? ''}';
    if (!force && key == _lastQueryKey) return;
    _lastQueryKey = key;

    final seq = ++_seq;
    if (mounted) {
      setState(() {
        _loading = true;
        _error = false;
      });
    }

    try {
      String effectiveZoneId = zoneId;
      if (effectiveZoneId.isEmpty) {
        final zones = await _api.fetchDeliveryZones(locale: locale);
        if (!mounted || seq != _seq) return;
        final defId = zones.defaultZoneId;
        DeliveryZoneModel? defZone;
        for (final g in zones.governorates) {
          for (final z in g.zones) {
            if (defId != null && z.id == defId) {
              defZone = z;
              break;
            }
          }
          if (defZone != null) break;
        }
        defZone ??= zones.governorates.isNotEmpty && zones.governorates.first.zones.isNotEmpty
            ? zones.governorates.first.zones.first
            : null;
        if (defZone == null) {
          setState(() {
            _loading = false;
            _error = true;
          });
          return;
        }
        effectiveZoneId = defZone.id;
        widget.appState.setDeliveryZone(
          DeliveryZoneSelection(
            zoneId: defZone.id,
            governorateCode: defZone.governorateCode,
            governorateName: defZone.governorateName,
            zoneCode: defZone.code,
            zoneName: defZone.name,
            isExplicit: false,
          ),
          notify: false,
        );
      }

      final est = await _api.fetchDeliveryEstimate(
        zoneId: effectiveZoneId,
        productSlug: widget.productSlug,
        sku: widget.sku,
        locale: locale,
      );
      if (!mounted || seq != _seq) return;
      setState(() {
        _estimate = est;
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

  void _openLocationPicker() {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => LocationPickerSheet(
        appState: widget.appState,
        apiClient: _api,
      ),
    );
  }

  void _openPickupStores() {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => StorePickupSheet(
        appState: widget.appState,
        productSlug: widget.productSlug,
        sku: widget.sku,
        defaultGovernorateCode: widget.appState.deliveryZone?.governorateCode,
        apiClient: _api,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final cardBg = isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final currency = isAr ? 'ج.م' : 'EGP';
    const positive = Color(0xFF15803D);

    final est = _estimate;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Expanded(
              child: Text(
                isAr ? 'خيارات التوصيل والاسترجاع' : 'DELIVERY & RETURNS',
                style: TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w800,
                  letterSpacing: isAr ? 0 : 0.4,
                  color: textPrimary,
                ),
              ),
            ),
            TextButton.icon(
              onPressed: _openLocationPicker,
              icon: Icon(Icons.location_on_outlined, size: 15, color: accent),
              label: Text(
                isAr ? 'تغيير المنطقة' : 'Change area',
                style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: accent),
              ),
            ),
          ],
        ),
        const SizedBox(height: 8),

        // Home Delivery Card
        Container(
          width: double.infinity,
          padding: const EdgeInsetsDirectional.all(14),
          decoration: BoxDecoration(
            color: cardBg,
            borderRadius: BorderRadius.circular(14),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Container(
                    width: 36,
                    height: 36,
                    decoration: BoxDecoration(color: raised, shape: BoxShape.circle),
                    child: Icon(Icons.local_shipping_outlined, size: 18, color: accent),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          isAr ? 'التوصيل للمنزل' : 'Home delivery',
                          style: TextStyle(
                            fontSize: 13.5,
                            fontWeight: FontWeight.w700,
                            color: textPrimary,
                          ),
                        ),
                        Text(
                          widget.appState.deliveryLabel,
                          style: TextStyle(fontSize: 11.5, color: muted),
                        ),
                      ],
                    ),
                  ),
                  if (est != null && est.deliveryAvailable && est.freeShipping)
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
                      decoration: BoxDecoration(
                        color: positive,
                        borderRadius: BorderRadius.circular(999),
                      ),
                      child: Text(
                        isAr ? 'توصيل مجاني' : 'Free delivery',
                        style: const TextStyle(
                          fontSize: 10.5,
                          fontWeight: FontWeight.w600,
                          color: Colors.white,
                        ),
                      ),
                    ),
                ],
              ),
              const SizedBox(height: 12),
              if (_loading && est == null)
                const LinearProgressIndicator(minHeight: 2)
              else if (_error)
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        isAr ? 'تعذر تحميل تقدير التوصيل.' : 'Could not load delivery estimate.',
                        style: TextStyle(fontSize: 12, color: muted),
                      ),
                    ),
                    TextButton(
                      onPressed: () => _loadEstimateIfChanged(force: true),
                      child: Text(isAr ? 'إعادة' : 'Retry'),
                    ),
                  ],
                )
              else if (est != null && est.deliveryAvailable) ...[
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      isAr ? 'الوصول المتوقع' : 'Estimated arrival',
                      style: TextStyle(fontSize: 12, color: muted),
                    ),
                    Text(
                      est.estimatedWindowText ?? '',
                      style: TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w700,
                        color: textPrimary,
                      ),
                    ),
                  ],
                ),
                if (!est.freeShipping && est.shippingFee != null) ...[
                  const SizedBox(height: 6),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text(
                        isAr ? 'رسوم الشحن' : 'Shipping fee',
                        style: TextStyle(fontSize: 12, color: muted),
                      ),
                      Text(
                        '${formatEgp(est.shippingFee!.round())} $currency',
                        textDirection: TextDirection.ltr,
                        style: TextStyle(
                          fontSize: 12.5,
                          fontWeight: FontWeight.w700,
                          color: textPrimary,
                          fontFeatures: const [FontFeature.tabularFigures()],
                        ),
                      ),
                    ],
                  ),
                ],
                if (est.heavyAppliance && est.handlingNote != null) ...[
                  const SizedBox(height: 8),
                  Container(
                    width: double.infinity,
                    padding: const EdgeInsetsDirectional.all(10),
                    decoration: BoxDecoration(
                      color: raised,
                      borderRadius: BorderRadius.circular(10),
                    ),
                    child: Text(
                      est.handlingNote!,
                      style: TextStyle(fontSize: 11.5, color: muted, height: 1.4),
                    ),
                  ),
                ],
                const SizedBox(height: 8),
                Text(
                  est.codSupported
                      ? (isAr ? 'الدفع عند الاستلام متاح' : 'Cash on delivery available')
                      : (isAr ? 'يتطلب الدفع الإلكتروني بهذه المنطقة' : 'Online payment required in this area'),
                  style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w600, color: muted),
                ),
              ] else if (est != null) ...[
                Container(
                  width: double.infinity,
                  padding: const EdgeInsetsDirectional.all(10),
                  decoration: BoxDecoration(
                    color: raised,
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: Text(
                    est.unavailableReason ??
                        (isAr
                            ? 'التوصيل المنزلي غير متاح لهذه المنطقة.'
                            : 'Home delivery unavailable for this area.'),
                    style: TextStyle(fontSize: 12, color: textPrimary, height: 1.4),
                  ),
                ),
              ],
            ],
          ),
        ),
        const SizedBox(height: 10),

        // Store Pickup Card
        Container(
          width: double.infinity,
          padding: const EdgeInsetsDirectional.all(14),
          decoration: BoxDecoration(
            color: cardBg,
            borderRadius: BorderRadius.circular(14),
          ),
          child: Row(
            children: [
              Container(
                width: 36,
                height: 36,
                decoration: BoxDecoration(color: raised, shape: BoxShape.circle),
                child: Icon(Icons.storefront_outlined, size: 18, color: accent),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      isAr ? 'الاستلام من الفرع (مجاني)' : 'Store pickup (free)',
                      style: TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w700,
                        color: textPrimary,
                      ),
                    ),
                    Text(
                      isAr ? 'تحقق من التوفر في فروع زينترو' : 'Check Zyntro branch availability',
                      style: TextStyle(fontSize: 11.5, color: muted),
                    ),
                  ],
                ),
              ),
              ElevatedButton(
                style: ElevatedButton.styleFrom(
                  backgroundColor: accent,
                  foregroundColor: Colors.white,
                  elevation: 0,
                  shape: const StadiumBorder(),
                ),
                onPressed: _openPickupStores,
                child: Text(
                  isAr ? 'الفروع' : 'Check stores',
                  style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                ),
              ),
            ],
          ),
        ),

        // Return & Exchange Policy + FAQs
        if (est != null) ...[
          const SizedBox(height: 10),
          Container(
            width: double.infinity,
            padding: const EdgeInsetsDirectional.all(14),
            decoration: BoxDecoration(
              color: cardBg,
              borderRadius: BorderRadius.circular(14),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Icon(Icons.assignment_return_outlined, size: 18, color: accent),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        isAr ? 'سياسة الاسترجاع والاستبدال' : 'Return & exchange policy',
                        style: TextStyle(
                          fontSize: 13.5,
                          fontWeight: FontWeight.w700,
                          color: textPrimary,
                        ),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  est.returnPolicy.summary,
                  style: TextStyle(fontSize: 12, color: muted, height: 1.45),
                ),
                if (est.returnPolicy.faqs.isNotEmpty) ...[
                  const SizedBox(height: 8),
                  for (var i = 0; i < est.returnPolicy.faqs.length; i++) ...[
                    InkWell(
                      onTap: () => setState(() => _openFaqIndex = _openFaqIndex == i ? null : i),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(vertical: 8),
                        child: Row(
                          children: [
                            Expanded(
                              child: Text(
                                est.returnPolicy.faqs[i].question,
                                style: TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w600,
                                  color: textPrimary,
                                ),
                              ),
                            ),
                            Icon(
                              _openFaqIndex == i
                                  ? Icons.keyboard_arrow_up_rounded
                                  : Icons.keyboard_arrow_down_rounded,
                              size: 18,
                              color: muted,
                            ),
                          ],
                        ),
                      ),
                    ),
                    if (_openFaqIndex == i)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 8),
                        child: Text(
                          est.returnPolicy.faqs[i].answer,
                          style: TextStyle(fontSize: 11.5, color: muted, height: 1.45),
                        ),
                      ),
                  ],
                ],
              ],
            ),
          ),
        ],
      ],
    );
  }
}
