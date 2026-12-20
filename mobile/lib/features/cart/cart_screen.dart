import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../checkout/checkout_screen.dart';

class CartScreen extends StatefulWidget {
  const CartScreen({super.key, required this.appState, this.apiClient});

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<CartScreen> createState() => _CartScreenState();
}

class _CartScreenState extends State<CartScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  final _promoCtrl = TextEditingController();
  CartPayloadModel? _cart;
  bool _loading = true;
  bool _mutating = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    widget.appState.addListener(_onAppStateChange);
    _load();
  }

  String? _lastZoneId;
  String? _lastLocale;
  String? _lastUser;
  int _lastCartRevision = 0;
  int _lastNavIndex = 0;
  int _loadSeq = 0;

  void _onAppStateChange() {
    final z = widget.appState.deliveryZone?.zoneId;
    final l = widget.appState.locale.languageCode;
    final u = widget.appState.session?.email;
    final rev = widget.appState.cartRevision;
    final nav = widget.appState.navIndex;
    final becameActiveTab = nav == 2 && _lastNavIndex != 2;
    _lastNavIndex = nav;

    if (z != _lastZoneId || l != _lastLocale || u != _lastUser || rev != _lastCartRevision || becameActiveTab) {
      _lastZoneId = z;
      _lastLocale = l;
      _lastUser = u;
      _lastCartRevision = rev;
      _load();
    }
  }

  @override
  void dispose() {
    widget.appState.removeListener(_onAppStateChange);
    _promoCtrl.dispose();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _load() async {
    final seq = ++_loadSeq;
    _lastZoneId = widget.appState.deliveryZone?.zoneId;
    _lastLocale = widget.appState.locale.languageCode;
    _lastUser = widget.appState.session?.email;
    _lastCartRevision = widget.appState.cartRevision;
    _lastNavIndex = widget.appState.navIndex;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final cart = await _api.fetchCart(
        widget.appState,
        zoneId: widget.appState.deliveryZone?.zoneId,
      );
      if (!mounted || seq != _loadSeq) return;
      setState(() => _cart = cart);
    } on ApiException catch (e) {
      if (!mounted || seq != _loadSeq) return;
      setState(() => _error = e.message);
    } catch (_) {
      if (!mounted || seq != _loadSeq) return;
      setState(() => _error = widget.appState.isArabic ? 'تعذر تحميل السلة.' : 'Unable to load cart.');
    } finally {
      if (mounted && seq == _loadSeq) setState(() => _loading = false);
    }
  }

  Future<void> _updateQty(CartItemModel item, int nextQty) async {
    setState(() => _mutating = true);
    try {
      final updated = await _api.updateCartItem(widget.appState, item.sku, nextQty);
      if (!mounted) return;
      setState(() => _cart = updated);
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _mutating = false);
    }
  }

  Future<void> _remove(CartItemModel item) async {
    setState(() => _mutating = true);
    try {
      final updated = await _api.removeCartItem(widget.appState, item.sku);
      if (!mounted) return;
      setState(() => _cart = updated);
    } finally {
      if (mounted) setState(() => _mutating = false);
    }
  }

  Future<void> _applyPromo() async {
    final code = _promoCtrl.text.trim().toUpperCase();
    if (code.isEmpty) return;
    setState(() => _mutating = true);
    try {
      final updated = await _api.applyCartCoupon(widget.appState, code);
      if (!mounted) return;
      _promoCtrl.clear();
      setState(() => _cart = updated);
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _mutating = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final cart = _cart;

    if (_loading && cart == null) {
      return const Center(child: CircularProgressIndicator());
    }
    if (_error != null && cart == null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(_error!),
              const SizedBox(height: 12),
              ElevatedButton(onPressed: _load, child: Text(isAr ? 'إعادة المحاولة' : 'Retry')),
            ],
          ),
        ),
      );
    }
    if (cart == null || cart.items.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(24, 24, 24, 100),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.shopping_bag_rounded, size: 52, color: ZyntroColors.primary),
              const SizedBox(height: 12),
              Text(
                isAr ? 'سلة التسوق فارغة' : 'Your cart is empty',
                style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
              ),
              const SizedBox(height: 12),
              ElevatedButton(
                onPressed: () => widget.appState.setNavIndex(0),
                child: Text(isAr ? 'متابعة التسوق' : 'Continue Shopping'),
              ),
            ],
          ),
        ),
      );
    }

    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsetsDirectional.fromSTEB(16, 16, 16, 110),
        children: [
          Text(
            isAr ? 'سلة التسوق (${cart.totalQuantity})' : 'Shopping Cart (${cart.totalQuantity})',
            style: const TextStyle(fontSize: 20, fontWeight: FontWeight.w800),
          ),
          const SizedBox(height: 12),
          ...cart.items.map((item) {
            final img = _api.resolveMediaUrl(item.imageUrl);
            return Container(
              margin: const EdgeInsets.only(bottom: 10),
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.card),
              ),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Container(
                    width: 68,
                    height: 68,
                    decoration: BoxDecoration(
                      color: Theme.of(context).colorScheme.surfaceContainerHighest,
                      borderRadius: BorderRadius.circular(10),
                    ),
                    clipBehavior: Clip.antiAlias,
                    child: img != null
                        ? Image.network(img, fit: BoxFit.contain, cacheWidth: 160)
                        : const Icon(Icons.devices_rounded),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(item.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13.5)),
                        Directionality(
                          textDirection: TextDirection.ltr,
                          child: Text('SKU: ${item.sku}', style: const TextStyle(fontSize: 11)),
                        ),
                        if (item.sellerName != null && item.sellerName!.isNotEmpty) ...[
                          const SizedBox(height: 4),
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                            decoration: BoxDecoration(
                              color: Theme.of(context).colorScheme.primaryContainer,
                              borderRadius: BorderRadius.circular(6),
                            ),
                            child: Text(
                              isAr
                                  ? 'البائع: ${item.sellerName}'
                                  : 'Sold by ${item.sellerName}',
                              style: const TextStyle(
                                fontSize: 10.5,
                                fontWeight: FontWeight.w700,
                                color: ZyntroColors.primary,
                              ),
                            ),
                          ),
                        ],
                        const SizedBox(height: 6),
                        Directionality(
                          textDirection: TextDirection.ltr,
                          child: Text(
                            '${formatEgp(item.lineTotal)} ${isAr ? "ج.م" : "EGP"}',
                            style: const TextStyle(fontWeight: FontWeight.w800, color: ZyntroColors.primary),
                          ),
                        ),
                        const SizedBox(height: 6),
                        Row(
                          children: [
                            IconButton(
                              onPressed: _mutating || item.quantity <= 1
                                  ? null
                                  : () => _updateQty(item, item.quantity - 1),
                              icon: const Icon(Icons.remove_circle_outline_rounded, size: 22),
                              padding: EdgeInsets.zero,
                              constraints: const BoxConstraints(),
                            ),
                            Padding(
                              padding: const EdgeInsets.symmetric(horizontal: 10),
                              child: Text('${item.quantity}', style: const TextStyle(fontWeight: FontWeight.w800)),
                            ),
                            IconButton(
                              onPressed: _mutating || item.quantity >= item.availableQty
                                  ? null
                                  : () => _updateQty(item, item.quantity + 1),
                              icon: const Icon(Icons.add_circle_outline_rounded, size: 22),
                              padding: EdgeInsets.zero,
                              constraints: const BoxConstraints(),
                            ),
                            const Spacer(),
                            IconButton(
                              onPressed: _mutating ? null : () => _remove(item),
                              icon: const Icon(Icons.delete_outline_rounded, size: 20),
                              padding: EdgeInsets.zero,
                              constraints: const BoxConstraints(),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            );
          }),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _promoCtrl,
                  textDirection: TextDirection.ltr,
                  decoration: InputDecoration(
                    hintText: isAr ? 'كود الخصم (WELCOME10)' : 'Promo code (WELCOME10)',
                  ),
                ),
              ),
              const SizedBox(width: 8),
              ElevatedButton(
                onPressed: _mutating ? null : _applyPromo,
                child: Text(isAr ? 'تطبيق' : 'Apply'),
              ),
            ],
          ),
          if (cart.couponCode != null)
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Directionality(
                    textDirection: TextDirection.ltr,
                    child: Text(
                      '${cart.couponCode} (-${formatEgp(cart.discountTotal)})',
                      style: const TextStyle(
                        fontWeight: FontWeight.w700,
                        color: ZyntroColors.primary,
                        fontFeatures: [FontFeature.tabularFigures()],
                      ),
                    ),
                  ),
                  TextButton(
                    onPressed: () async {
                      final updated = await _api.removeCartCoupon(widget.appState);
                      if (!mounted) return;
                      setState(() => _cart = updated);
                    },
                    child: Text(isAr ? 'إزالة' : 'Remove'),
                  ),
                ],
              ),
            ),
          const SizedBox(height: 14),
          Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: Theme.of(context).cardColor,
              borderRadius: BorderRadius.circular(ZyntroRadii.card),
            ),
            child: Column(
              children: [
                _summaryRow(isAr ? 'المجموع الفرعي' : 'Subtotal', cart.subtotal, isAr),
                if (cart.discountTotal > 0)
                  _summaryRow(isAr ? 'الخصم' : 'Discount', -cart.discountTotal, isAr),
                _summaryRow(isAr ? 'الشحن' : 'Shipping', cart.shippingFee, isAr),
                const Divider(),
                _summaryRow(isAr ? 'الإجمالي النهائي' : 'Grand Total', cart.grandTotal, isAr, bold: true),
              ],
            ),
          ),
          const SizedBox(height: 14),
          ElevatedButton(
            style: ElevatedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
            onPressed: () {
              if (widget.appState.session == null) {
                widget.appState.setNavIndex(3);
                return;
              }
              Navigator.of(context).push(
                MaterialPageRoute<void>(
                  builder: (_) => CheckoutScreen(
                    appState: widget.appState,
                    apiClient: widget.apiClient,
                  ),
                ),
              );
            },
            child: Text(widget.appState.session == null
                ? (isAr ? 'سجّل الدخول لإتمام الطلب' : 'Sign in to Checkout')
                : (isAr ? 'إتمام الطلب' : 'Proceed to Checkout')),
          ),
        ],
      ),
    );
  }

  Widget _summaryRow(String label, num val, bool isAr, {bool bold = false}) {
    final style = TextStyle(fontWeight: bold ? FontWeight.w800 : FontWeight.w500);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: style),
          Directionality(
            textDirection: TextDirection.ltr,
            child: Text('${formatEgp(val)} ${isAr ? "ج.م" : "EGP"}', style: style),
          ),
        ],
      ),
    );
  }
}
