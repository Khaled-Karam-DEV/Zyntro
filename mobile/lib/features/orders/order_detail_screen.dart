import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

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

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _load();
  }

  @override
  void dispose() {
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final order = await _api.fetchMyOrder(widget.appState, widget.orderId);
      if (!mounted) return;
      setState(() => _order = order);
    } catch (_) {
    } finally {
      if (mounted) setState(() => _loading = false);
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
                              o.status.replaceAll('_', ' '),
                              style: const TextStyle(color: Colors.white, fontSize: 11, fontWeight: FontWeight.w700),
                            ),
                          ),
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
                                    child: Text(
                                      '${it['quantity']}× ${it['title']}',
                                      maxLines: 2,
                                      overflow: TextOverflow.ellipsis,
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
                    if (o.cancellable) ...[
                      const SizedBox(height: 16),
                      OutlinedButton(
                        onPressed: _cancelling ? null : _cancel,
                        child: Text(isAr ? 'إلغاء الطلب' : 'Cancel Order'),
                      ),
                    ],
                  ],
                ),
    );
  }
}
