import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../payment/sandbox_payment_screen.dart';

class OrderDetailScreen extends StatefulWidget {
  const OrderDetailScreen({
    super.key,
    required this.appState,
    required this.orderId,
    this.apiClient,
    this.justPlaced = false,
  });

  final AppState appState;
  final String orderId;
  final ZyntroApiClient? apiClient;
  final bool justPlaced;

  @override
  State<OrderDetailScreen> createState() => _OrderDetailScreenState();
}

class _OrderDetailScreenState extends State<OrderDetailScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  OrderDetailModel? _order;
  bool _loading = true;
  bool _cancelling = false;
  bool _paying = false;
  Timer? _countdownTimer;
  Duration _remaining = Duration.zero;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _load();
  }

  @override
  void dispose() {
    _countdownTimer?.cancel();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final order = await _api.fetchMyOrder(widget.appState, widget.orderId);
      if (!mounted) return;
      setState(() => _order = order);
      _startCountdownIfNeeded(order);
    } catch (_) {
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _startCountdownIfNeeded(OrderDetailModel order) {
    _countdownTimer?.cancel();
    if (order.status != 'AWAITING_PAYMENT' ||
        order.reservationExpiresAt == null) {
      return;
    }
    final expires = DateTime.tryParse(order.reservationExpiresAt!)?.toUtc();
    if (expires == null) return;
    void tick() {
      final diff = expires.difference(DateTime.now().toUtc());
      if (!mounted) return;
      setState(() => _remaining = diff.isNegative ? Duration.zero : diff);
      if (diff.isNegative) {
        _countdownTimer?.cancel();
      }
    }

    tick();
    _countdownTimer = Timer.periodic(
      const Duration(seconds: 1),
      (_) => tick(),
    );
  }

  Future<void> _payNow() async {
    setState(() => _paying = true);
    try {
      final updated = await _api.payOrder(widget.appState, widget.orderId);
      if (!mounted) return;
      final session = updated.activePaymentSession;
      if (session != null && session.sessionId.isNotEmpty) {
        Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => SandboxPaymentScreen(
              appState: widget.appState,
              sessionId: session.sessionId,
              apiClient: widget.apiClient,
            ),
          ),
        );
      } else {
        setState(() => _order = updated);
      }
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _paying = false);
    }
  }

  Future<void> _cancel() async {
    setState(() => _cancelling = true);
    try {
      final updated = await _api.cancelMyOrder(widget.appState, widget.orderId);
      if (!mounted) return;
      setState(() => _order = updated);
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _cancelling = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final o = _order;

    return Scaffold(
      appBar: AppBar(title: Text(isAr ? 'تفاصيل الطلب' : 'Order Details')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : o == null
              ? Center(child: Text(isAr ? 'الطلب غير موجود' : 'Order not found'))
              : ListView(
                  padding: const EdgeInsets.all(16),
                  children: [
                    if (widget.justPlaced)
                      Container(
                        margin: const EdgeInsets.only(bottom: 12),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: const Color(0xFFE8F5E9),
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: Text(
                          isAr
                              ? 'تم استلام طلبك بنجاح بالدفع عند الاستلام!'
                              : 'Your Cash on Delivery order has been placed!',
                          style: const TextStyle(color: Color(0xFF1B5E20), fontWeight: FontWeight.w700),
                        ),
                      ),
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: Theme.of(context).cardColor,
                        borderRadius: BorderRadius.circular(ZyntroRadii.card),
                      ),
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Directionality(
                            textDirection: TextDirection.ltr,
                            child: Text(
                              o.orderNumber,
                              style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w800),
                            ),
                          ),
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                            decoration: BoxDecoration(
                              color: ZyntroColors.primary,
                              borderRadius: BorderRadius.circular(99),
                            ),
                            child: Text(
                              localizeOrderStatus(o.status, isArabic: isAr),
                              style: const TextStyle(color: Colors.white, fontSize: 11, fontWeight: FontWeight.w700),
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 12),
                    _buildPaymentStatusCard(context, o, isAr),
                    const SizedBox(height: 12),
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: Theme.of(context).cardColor,
                        borderRadius: BorderRadius.circular(ZyntroRadii.card),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            o.fulfillmentType == 'HOME_DELIVERY'
                                ? (isAr ? 'التوصيل للمنزل' : 'Home Delivery')
                                : (isAr ? 'الاستلام من الفرع' : 'Store Pickup'),
                            style: const TextStyle(fontWeight: FontWeight.w800),
                          ),
                          const SizedBox(height: 4),
                          if (o.shippingSummary != null) Text(o.shippingSummary!),
                          if (o.pickupBranchName != null) Text(o.pickupBranchName!),
                          if (o.pickupBranchAddress != null) Text(o.pickupBranchAddress!),
                        ],
                      ),
                    ),
                    const SizedBox(height: 12),
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: Theme.of(context).cardColor,
                        borderRadius: BorderRadius.circular(ZyntroRadii.card),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          ...o.items.map(
                            (it) => Padding(
                              padding: const EdgeInsets.only(bottom: 8),
                              child: Row(
                                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                children: [
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            '${it['quantity']}× ${it['title']}',
                                            maxLines: 2,
                                            overflow: TextOverflow.ellipsis,
                                          ),
                                          if (it['sellerName'] != null &&
                                              (it['sellerName'] as String).isNotEmpty)
                                            Text(
                                              isAr
                                                  ? 'البائع: ${it['sellerName']}'
                                                  : 'Sold by ${it['sellerName']}',
                                              style: const TextStyle(
                                                fontSize: 11,
                                                color: ZyntroColors.primary,
                                                fontWeight: FontWeight.w600,
                                              ),
                                            ),
                                        ],
                                      ),
                                    ),
                                  Directionality(
                                    textDirection: TextDirection.ltr,
                                    child: Text(
                                      '${formatEgp((it['lineTotal'] as num?) ?? 0)} ${isAr ? "ج.م" : "EGP"}',
                                      style: const TextStyle(fontWeight: FontWeight.w700),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                          const Divider(),
                          Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Text(isAr ? 'الإجمالي النهائي' : 'Grand Total',
                                  style: const TextStyle(fontWeight: FontWeight.w800)),
                              Directionality(
                                textDirection: TextDirection.ltr,
                                child: Text(
                                  '${formatEgp(o.grandTotal)} ${isAr ? "ج.م" : "EGP"}',
                                  style: const TextStyle(fontWeight: FontWeight.w800, color: ZyntroColors.primary),
                                ),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                    if (o.status == 'AWAITING_PAYMENT') ...[
                      const SizedBox(height: 16),
                      ElevatedButton.icon(
                        onPressed: _paying ? null : _payNow,
                        style: ElevatedButton.styleFrom(
                          minimumSize: const Size.fromHeight(48),
                        ),
                        icon: const Icon(Icons.lock_outline_rounded),
                        label: Text(
                          _paying
                              ? (isAr ? 'جارٍ التحميل...' : 'Preparing...')
                              : (isAr ? 'ادفع الآن' : 'Pay Now'),
                        ),
                      ),
                    ],
                    if (o.cancellable) ...[
                      const SizedBox(height: 10),
                      OutlinedButton(
                        onPressed: _cancelling ? null : _cancel,
                        child: Text(isAr ? 'إلغاء الطلب' : 'Cancel Order'),
                      ),
                    ],
                  ],
                ),
    );
  }

  Widget _buildPaymentStatusCard(
    BuildContext context,
    OrderDetailModel o,
    bool isAr,
  ) {
    final curr = isAr ? 'ج.م' : 'EGP';
    final mins = _remaining.inMinutes.toString().padLeft(2, '0');
    final secs = (_remaining.inSeconds % 60).toString().padLeft(2, '0');

    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: Theme.of(context).cardColor,
        borderRadius: BorderRadius.circular(ZyntroRadii.card),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                isAr ? 'تفاصيل الدفع' : 'Payment Details',
                style: const TextStyle(fontWeight: FontWeight.w800),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: BoxDecoration(
                  color: Theme.of(context).colorScheme.surfaceContainerHighest,
                  borderRadius: BorderRadius.circular(99),
                ),
                child: Text(
                  localizePaymentStatus(o.paymentStatus, isArabic: isAr),
                  style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w700),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Row(
            children: [
              Text(
                localizePaymentMethod(o.paymentMethod, isArabic: isAr),
                style: TextStyle(
                  fontSize: 12.5,
                  color: Theme.of(context).colorScheme.onSurfaceVariant,
                ),
              ),
              if (o.paymentProvider != null && o.paymentProvider!.isNotEmpty) ...[
                Text(
                  ' · ',
                  style: TextStyle(
                    fontSize: 12.5,
                    color: Theme.of(context).colorScheme.onSurfaceVariant,
                  ),
                ),
                Directionality(
                  textDirection: TextDirection.ltr,
                  child: Text(
                    o.paymentProvider!,
                    style: TextStyle(
                      fontSize: 12.5,
                      color: Theme.of(context).colorScheme.onSurfaceVariant,
                    ),
                  ),
                ),
              ],
            ],
          ),
          if (o.status == 'AWAITING_PAYMENT' && _remaining > Duration.zero) ...[
            const SizedBox(height: 6),
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  isAr ? 'مهلة الدفع المتبقية: ' : 'Reservation expires in ',
                  style: const TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                    color: ZyntroColors.primary,
                  ),
                ),
                Directionality(
                  textDirection: TextDirection.ltr,
                  child: Text(
                    '$mins:$secs',
                    style: const TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: ZyntroColors.primary,
                      fontFeatures: [FontFeature.tabularFigures()],
                    ),
                  ),
                ),
              ],
            ),
          ],
          if (o.installmentPlan != null) ...[
            const SizedBox(height: 8),
            Wrap(
              spacing: 6,
              runSpacing: 2,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(
                  isAr
                      ? '${o.installmentPlan!.providerName} • ${o.installmentPlan!.tenureMonths} شهر •'
                      : '${o.installmentPlan!.providerName} • ${o.installmentPlan!.tenureMonths}m •',
                  style: const TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                    fontFeatures: [FontFeature.tabularFigures()],
                  ),
                ),
                Directionality(
                  textDirection: TextDirection.ltr,
                  child: Text(
                    '${formatEgpDecimal(o.installmentPlan!.monthlyAmount)} $curr/${isAr ? "ش" : "mo"}',
                    style: const TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      fontFeatures: [FontFeature.tabularFigures()],
                    ),
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}
