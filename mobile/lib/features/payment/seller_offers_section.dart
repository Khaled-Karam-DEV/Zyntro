import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class SellerOffersSection extends StatefulWidget {
  const SellerOffersSection({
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
  State<SellerOffersSection> createState() => _SellerOffersSectionState();
}

class _SellerOffersSectionState extends State<SellerOffersSection> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  ProductSellerOffersModel? _data;
  bool _loading = true;
  String? _addingOfferSku;
  int _loadSeq = 0;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _fetch();
  }

  @override
  void didUpdateWidget(covariant SellerOffersSection oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.productSlug != widget.productSlug ||
        oldWidget.sku != widget.sku ||
        oldWidget.appState.locale.languageCode !=
            widget.appState.locale.languageCode) {
      _fetch();
    }
  }

  @override
  void dispose() {
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _fetch() async {
    final seq = ++_loadSeq;
    setState(() => _loading = true);
    try {
      final res = await _api.getProductOffers(
        productSlug: widget.productSlug,
        sku: widget.sku,
        locale: widget.appState.locale.languageCode,
      );
      if (!mounted || seq != _loadSeq) return;
      setState(() {
        _data = res;
        _loading = false;
      });
    } catch (_) {
      if (!mounted || seq != _loadSeq) return;
      setState(() {
        _data = null;
        _loading = false;
      });
    }
  }

  Future<void> _addOfferToCart(SellerOfferModel offer) async {
    final isAr = widget.appState.isArabic;
    setState(() => _addingOfferSku = offer.offerSku);
    try {
      await _api.addCartItem(widget.appState, offer.offerSku);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            isAr
                ? 'تمت الإضافة من ${offer.sellerName}'
                : 'Added from ${offer.sellerName}',
          ),
          duration: const Duration(seconds: 2),
        ),
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(e.message)),
      );
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            isAr
                ? 'تعذر إضافة العرض إلى السلة.'
                : 'Unable to add seller offer to cart.',
          ),
        ),
      );
    } finally {
      if (mounted) setState(() => _addingOfferSku = null);
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_loading || _data == null || _data!.offers.isEmpty) {
      return const SizedBox.shrink();
    }
    final isAr = widget.appState.isArabic;
    final cs = Theme.of(context).colorScheme;
    final curr = isAr ? 'ج.م' : 'EGP';
    final offers = _data!.offers;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(
              isAr ? 'أسعار من بائعين آخرين' : 'PRICES FROM OTHER SELLERS',
              style: TextStyle(
                fontSize: 12.5,
                fontWeight: FontWeight.w800,
                letterSpacing: 0.4,
                color: cs.onSurfaceVariant,
              ),
            ),
            if (_data!.lowestOfferPrice != null)
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    isAr ? 'من ' : 'From ',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: ZyntroColors.primary,
                    ),
                  ),
                  Directionality(
                    textDirection: TextDirection.ltr,
                    child: Text(
                      '${formatEgp(_data!.lowestOfferPrice!)} $curr',
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w700,
                        color: ZyntroColors.primary,
                        fontFeatures: [FontFeature.tabularFigures()],
                      ),
                    ),
                  ),
                ],
              ),
          ],
        ),
        const SizedBox(height: 10),
        ...offers.map((offer) {
          final busy = _addingOfferSku == offer.offerSku;
          return Container(
            margin: const EdgeInsets.only(bottom: 10),
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: Theme.of(context).cardColor,
              borderRadius: BorderRadius.circular(ZyntroRadii.card),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Flexible(
                            child: Text(
                              offer.sellerName,
                              style: const TextStyle(
                                fontSize: 14,
                                fontWeight: FontWeight.w800,
                              ),
                            ),
                          ),
                          const SizedBox(width: 6),
                          Icon(
                            Icons.star_rounded,
                            size: 14,
                            color: Colors.amber.shade700,
                          ),
                          const SizedBox(width: 2),
                          Directionality(
                            textDirection: TextDirection.ltr,
                            child: Text(
                              '${offer.sellerRating.toStringAsFixed(1)} (${offer.sellerReviewCount})',
                              style: TextStyle(
                                fontSize: 11.5,
                                color: cs.onSurfaceVariant,
                                fontFeatures: const [
                                  FontFeature.tabularFigures(),
                                ],
                              ),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 4),
                      Wrap(
                        spacing: 8,
                        runSpacing: 4,
                        children: [
                          if (offer.fulfilledByZyntro)
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 7,
                                vertical: 2,
                              ),
                              decoration: BoxDecoration(
                                color: cs.surfaceContainerHighest,
                                borderRadius: BorderRadius.circular(6),
                              ),
                              child: Text(
                                isAr
                                    ? 'شحن وتنفيذ Zyntro'
                                    : 'Fulfilled by Zyntro',
                                style: const TextStyle(
                                  fontSize: 10.5,
                                  fontWeight: FontWeight.w700,
                                  color: ZyntroColors.primary,
                                ),
                              ),
                            ),
                          if (offer.warrantyMonths > 0)
                            Directionality(
                              textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                              child: Text(
                                isAr
                                    ? 'ضمان ${offer.warrantyMonths} شهر'
                                    : '${offer.warrantyMonths}m warranty',
                                style: TextStyle(
                                  fontSize: 11,
                                  color: cs.onSurfaceVariant,
                                  fontFeatures: const [FontFeature.tabularFigures()],
                                ),
                              ),
                            ),
                        ],
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 10),
                Column(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    Directionality(
                      textDirection: TextDirection.ltr,
                      child: Text(
                        '${formatEgp(offer.price)} $curr',
                        style: const TextStyle(
                          fontSize: 14.5,
                          fontWeight: FontWeight.w800,
                          fontFeatures: [FontFeature.tabularFigures()],
                        ),
                      ),
                    ),
                    const SizedBox(height: 6),
                    ElevatedButton(
                      onPressed: (!offer.inStock || busy)
                          ? null
                          : () => _addOfferToCart(offer),
                      style: ElevatedButton.styleFrom(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 12,
                          vertical: 8,
                        ),
                        minimumSize: Size.zero,
                        tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                      ),
                      child: Text(
                        !offer.inStock
                            ? (isAr ? 'غير متوفر' : 'Out of Stock')
                            : busy
                                ? (isAr ? 'جارٍ...' : 'Adding...')
                                : (isAr ? 'أضف للسلة' : 'Add to Cart'),
                        style: const TextStyle(fontSize: 12),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          );
        }),
      ],
    );
  }
}
