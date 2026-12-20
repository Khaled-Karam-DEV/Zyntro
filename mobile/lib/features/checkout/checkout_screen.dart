import 'dart:math';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../account/address_book_screen.dart';
import '../orders/order_detail_screen.dart';
import '../payment/sandbox_payment_screen.dart';

class CheckoutScreen extends StatefulWidget {
  const CheckoutScreen({super.key, required this.appState, this.apiClient});

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<CheckoutScreen> createState() => _CheckoutScreenState();
}

class _CheckoutScreenState extends State<CheckoutScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  final _notesCtrl = TextEditingController();

  String _fulfillmentType = 'HOME_DELIVERY';
  String _paymentMethod = 'COD';
  InstallmentCalculationModel? _installmentCalc;
  String? _selectedPlanCode;
  bool _loadingPlans = false;
  List<UserAddressModel> _addresses = const [];
  String? _selectedAddressId;
  List<DeliveryBranchModel> _branches = const [];
  String? _selectedBranchId;
  CartPayloadModel? _cart;
  bool _loading = true;
  bool _placing = false;
  late String _idempotencyKey;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _idempotencyKey = _genKey();
    _load();
  }

  @override
  void dispose() {
    _notesCtrl.dispose();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  String _genKey() {
    final r = Random.secure();
    return 'mob-${DateTime.now().millisecondsSinceEpoch}-${r.nextInt(999999)}';
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final results = await Future.wait([
        _api.runWithRefresh(widget.appState, (t) => _api.fetchUserAddresses(t)),
        _api.fetchDeliveryBranches(locale: widget.appState.locale.languageCode),
      ]);
      final addrs = results[0] as List<UserAddressModel>;
      final branches = results[1] as List<DeliveryBranchModel>;
      final defAddr = addrs.isEmpty
          ? null
          : addrs.firstWhere((a) => a.isDefault, orElse: () => addrs.first);
      _selectedAddressId ??= defAddr?.id;
      _selectedBranchId ??= branches.isNotEmpty ? branches.first.id : null;
      final selectedAddr = _selectedAddressId == null
          ? defAddr
          : addrs.firstWhere(
              (a) => a.id == _selectedAddressId,
              orElse: () => defAddr ?? addrs.first,
            );
      final cart = await _api.fetchCart(
        widget.appState,
        zoneId: _fulfillmentType == 'HOME_DELIVERY' ? selectedAddr?.zoneId : null,
        pickupBranchId: _fulfillmentType == 'STORE_PICKUP' ? _selectedBranchId : null,
        fulfillmentType: _fulfillmentType,
      );
      if (!mounted) return;
      setState(() {
        _addresses = addrs;
        _branches = branches;
        _cart = cart;
      });
      if (_paymentMethod == 'INSTALLMENT') {
        _loadInstallmentPlans(cart.grandTotal);
      }
    } catch (_) {
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _refreshTotals() async {
    String? zoneId;
    if (_fulfillmentType == 'HOME_DELIVERY' && _selectedAddressId != null) {
      final matches = _addresses.where((a) => a.id == _selectedAddressId);
      if (matches.isNotEmpty) zoneId = matches.first.zoneId;
    }
    try {
      final cart = await _api.fetchCart(
        widget.appState,
        zoneId: zoneId,
        pickupBranchId: _fulfillmentType == 'STORE_PICKUP' ? _selectedBranchId : null,
        fulfillmentType: _fulfillmentType,
      );
      if (!mounted) return;
      setState(() => _cart = cart);
      if (_paymentMethod == 'INSTALLMENT') {
        _loadInstallmentPlans(cart.grandTotal);
      }
    } catch (_) {}
  }

  Future<void> _loadInstallmentPlans(num grandTotal) async {
    if (grandTotal <= 0) return;
    setState(() => _loadingPlans = true);
    try {
      final calc = await _api.calculateInstallments(
        amount: grandTotal,
        locale: widget.appState.locale.languageCode,
      );
      if (!mounted) return;
      setState(() {
        _installmentCalc = calc;
        if (_selectedPlanCode == null && calc.plans.isNotEmpty) {
          _selectedPlanCode = calc.plans.first.planCode;
        }
        _loadingPlans = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _loadingPlans = false);
    }
  }

  Future<void> _placeOrder() async {
    final cart = _cart;
    if (cart == null || cart.items.isEmpty) return;
    if (_paymentMethod == 'INSTALLMENT' && (_selectedPlanCode == null || _selectedPlanCode!.isEmpty)) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            widget.appState.isArabic
                ? 'يرجى اختيار خطة التقسيط أولاً.'
                : 'Please select an installment plan first.',
          ),
        ),
      );
      return;
    }
    setState(() => _placing = true);
    try {
      final order = await _api.checkoutOrder(
        widget.appState,
        idempotencyKey: _idempotencyKey,
        fulfillmentType: _fulfillmentType,
        addressId: _fulfillmentType == 'HOME_DELIVERY' ? _selectedAddressId : null,
        pickupBranchId: _fulfillmentType == 'STORE_PICKUP' ? _selectedBranchId : null,
        paymentMethod: _paymentMethod,
        installmentPlanCode:
            _paymentMethod == 'INSTALLMENT' ? _selectedPlanCode : null,
        couponCode: cart.couponCode,
        expectedGrandTotal: cart.grandTotal,
        notes: _notesCtrl.text.trim().isEmpty ? null : _notesCtrl.text.trim(),
        clientPlatform: 'MOBILE',
      );
      if (!mounted) return;
      _idempotencyKey = _genKey();
      final session = order.activePaymentSession;
      if (session != null && session.sessionId.isNotEmpty) {
        Navigator.of(context).pushReplacement(
          MaterialPageRoute<void>(
            builder: (_) => SandboxPaymentScreen(
              appState: widget.appState,
              sessionId: session.sessionId,
              apiClient: widget.apiClient,
            ),
          ),
        );
      } else {
        Navigator.of(context).pushReplacement(
          MaterialPageRoute<void>(
            builder: (_) => OrderDetailScreen(
              appState: widget.appState,
              orderId: order.id,
              apiClient: widget.apiClient,
              justPlaced: true,
            ),
          ),
        );
      }
    } on ApiException catch (e) {
      if (!mounted) return;
      if (e.errorCode == 'CART_PRICE_CHANGED') {
        _idempotencyKey = _genKey();
        await _refreshTotals();
      }
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _placing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final cart = _cart;

    return Scaffold(
      appBar: AppBar(title: Text(isAr ? 'إتمام الطلب' : 'Checkout')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : cart == null || cart.items.isEmpty
              ? Center(child: Text(isAr ? 'سلة التسوق فارغة' : 'Your cart is empty'))
              : ListView(
                  padding: const EdgeInsets.all(16),
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: ChoiceChip(
                            label: Text(isAr ? 'توصيل للمنزل' : 'Home Delivery'),
                            selected: _fulfillmentType == 'HOME_DELIVERY',
                            onSelected: (_) {
                              setState(() => _fulfillmentType = 'HOME_DELIVERY');
                              _refreshTotals();
                            },
                          ),
                        ),
                        const SizedBox(width: 8),
                        Expanded(
                          child: ChoiceChip(
                            label: Text(isAr ? 'استلام من الفرع' : 'Store Pickup'),
                            selected: _fulfillmentType == 'STORE_PICKUP',
                            onSelected: (_) {
                              setState(() => _fulfillmentType = 'STORE_PICKUP');
                              _refreshTotals();
                            },
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 16),
                    if (_fulfillmentType == 'HOME_DELIVERY') ...[
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            isAr ? 'عنوان التوصيل' : 'Delivery Address',
                            style: const TextStyle(fontWeight: FontWeight.w800),
                          ),
                          TextButton(
                            onPressed: () async {
                              final added = await Navigator.of(context).push<UserAddressModel>(
                                MaterialPageRoute(
                                  builder: (_) => AddressBookScreen(
                                    appState: widget.appState,
                                    apiClient: widget.apiClient,
                                    pickMode: true,
                                  ),
                                ),
                              );
                              if (added != null) {
                                _selectedAddressId = added.id;
                                _load();
                              }
                            },
                            child: Text(isAr ? 'إضافة / اختيار' : 'Add / Pick'),
                          ),
                        ],
                      ),
                      ..._addresses.map(
                        (a) {
                          final selected = a.id == _selectedAddressId;
                          return ListTile(
                            leading: Icon(
                              selected ? Icons.radio_button_checked : Icons.radio_button_off,
                              color: selected ? ZyntroColors.primary : null,
                            ),
                            onTap: () {
                              setState(() => _selectedAddressId = a.id);
                              _refreshTotals();
                            },
                            title: Text('${a.label}${a.recipientName != null ? " — ${a.recipientName}" : ""}'),
                            subtitle: Text('${a.governorate}${isAr ? "، " : ", "}${a.area ?? ""}${a.streetAddress != null ? " — ${a.streetAddress}" : ""}'),
                          );
                        },
                      ),
                    ] else ...[
                      Text(
                        isAr ? 'اختر فرع الاستلام' : 'Select Pickup Branch',
                        style: const TextStyle(fontWeight: FontWeight.w800),
                      ),
                      const SizedBox(height: 8),
                      ..._branches.map((b) {
                        final disabled = cart.hasHeavyAppliance && !b.heavyPickupEnabled;
                        final selected = b.id == _selectedBranchId;
                        return ListTile(
                          enabled: !disabled,
                          leading: Icon(
                            selected ? Icons.radio_button_checked : Icons.radio_button_off,
                            color: selected ? ZyntroColors.primary : null,
                          ),
                          onTap: disabled
                              ? null
                              : () {
                                  setState(() => _selectedBranchId = b.id);
                                  _refreshTotals();
                                },
                          title: Text(b.name),
                          subtitle: Text(disabled
                              ? (isAr ? 'لا يدعم الأجهزة الكبيرة' : 'No heavy appliance pickup')
                              : b.address),
                        );
                      }),
                    ],
                    const SizedBox(height: 12),
                    _buildPaymentSelector(context, cart, isAr),
                    const SizedBox(height: 12),
                    TextField(
                      controller: _notesCtrl,
                      decoration: InputDecoration(
                        labelText: isAr ? 'ملاحظات (اختياري)' : 'Order notes (optional)',
                      ),
                    ),
                    const SizedBox(height: 16),
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: Theme.of(context).cardColor,
                        borderRadius: BorderRadius.circular(ZyntroRadii.card),
                      ),
                      child: Column(
                        children: [
                          _row(isAr ? 'المجموع الفرعي' : 'Subtotal', cart.subtotal, isAr),
                          if (cart.discountTotal > 0)
                            _row(isAr ? 'الخصم' : 'Discount', -cart.discountTotal, isAr),
                          _row(isAr ? 'الشحن' : 'Shipping', cart.shippingFee, isAr),
                          const Divider(),
                          _row(isAr ? 'الإجمالي' : 'Grand Total', cart.grandTotal, isAr, bold: true),
                        ],
                      ),
                    ),
                    const SizedBox(height: 16),
                    ElevatedButton(
                      onPressed: _placing || !cart.deliveryAvailable ? null : _placeOrder,
                      style: ElevatedButton.styleFrom(minimumSize: const Size.fromHeight(48)),
                      child: Text(
                        _placing
                            ? (isAr ? 'جارٍ التأكيد...' : 'Placing order...')
                            : _paymentMethod == 'COD'
                                ? (isAr ? 'تأكيد الطلب (COD)' : 'Place Order (COD)')
                                : (isAr ? 'متابعة للدفع الآمن' : 'Continue to Payment'),
                      ),
                    ),
                  ],
                ),
    );
  }

  Widget _row(String label, num val, bool isAr, {bool bold = false}) {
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

  Widget _buildPaymentSelector(
    BuildContext context,
    CartPayloadModel cart,
    bool isAr,
  ) {
    final methods = [
      (
        code: 'COD',
        icon: Icons.payments_outlined,
        title: isAr ? 'الدفع عند الاستلام (COD)' : 'Cash on Delivery (COD)',
      ),
      (
        code: 'CARD',
        icon: Icons.credit_card_rounded,
        title: isAr ? 'بطاقة بنكية وميزة' : 'Card & Meeza',
      ),
      (
        code: 'INSTALLMENT',
        icon: Icons.account_balance_wallet_outlined,
        title: isAr ? 'تقسيط شهري' : 'Monthly Installments',
      ),
    ];

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          isAr ? 'طريقة الدفع' : 'Payment Method',
          style: const TextStyle(fontWeight: FontWeight.w800),
        ),
        const SizedBox(height: 8),
        DecoratedBox(
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: Material(
            color: Colors.transparent,
            child: Column(
              children: methods.map((m) {
                final selected = _paymentMethod == m.code;
                return ListTile(
                  leading: Icon(
                    selected ? Icons.radio_button_checked : Icons.radio_button_off,
                    color: selected ? ZyntroColors.primary : null,
                  ),
                  trailing: Icon(m.icon, size: 20, color: ZyntroColors.primary),
                  title: Text(m.title, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13.5)),
                  onTap: () {
                    setState(() => _paymentMethod = m.code);
                    if (m.code == 'INSTALLMENT') {
                      _loadInstallmentPlans(cart.grandTotal);
                    }
                  },
                );
              }).toList(),
            ),
          ),
        ),
        if (_paymentMethod == 'INSTALLMENT') ...[
          const SizedBox(height: 10),
          if (_loadingPlans)
            const Padding(
              padding: EdgeInsets.all(12),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_installmentCalc != null && _installmentCalc!.plans.isNotEmpty)
            DecoratedBox(
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.card),
              ),
              child: Material(
                color: Colors.transparent,
                child: Column(
                  children: _installmentCalc!.plans.take(6).map((p) {
                    final sel = p.planCode == _selectedPlanCode;
                    return ListTile(
                      dense: true,
                      leading: Icon(
                        sel ? Icons.check_circle_rounded : Icons.circle_outlined,
                        color: sel ? ZyntroColors.primary : null,
                        size: 20,
                      ),
                      title: Text(
                        isAr
                            ? '${p.providerName} • ${p.tenureMonths} شهر${p.zeroInterest ? " (0%)" : ""}'
                            : '${p.providerName} • ${p.tenureMonths}m${p.zeroInterest ? " (0%)" : ""}',
                        style: const TextStyle(
                          fontWeight: FontWeight.w700,
                          fontSize: 13,
                          fontFeatures: [FontFeature.tabularFigures()],
                        ),
                      ),
                      trailing: Directionality(
                        textDirection: TextDirection.ltr,
                        child: Text(
                          '${formatEgpDecimal(p.monthlyAmount)} ${isAr ? "ج.م/ش" : "EGP/mo"}',
                          style: const TextStyle(
                            fontWeight: FontWeight.w800,
                            color: ZyntroColors.primary,
                            fontFeatures: [FontFeature.tabularFigures()],
                          ),
                        ),
                      ),
                      onTap: () => setState(() => _selectedPlanCode = p.planCode),
                    );
                  }).toList(),
                ),
              ),
            ),
        ],
      ],
    );
  }
}
