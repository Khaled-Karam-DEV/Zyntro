import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../orders/order_detail_screen.dart';
import 'sandbox_payment_screen.dart';

class PaymentResultScreen extends StatefulWidget {
  const PaymentResultScreen({
    super.key,
    required this.appState,
    required this.orderId,
    this.apiClient,
  });

  final AppState appState;
  final String orderId;
  final ZyntroApiClient? apiClient;

  @override
  State<PaymentResultScreen> createState() => _PaymentResultScreenState();
}

class _PaymentResultScreenState extends State<PaymentResultScreen> {
  static const int _maxPolls = 8;

  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  OrderPaymentStatusModel? _status;
  bool _loading = true;
  bool _retrying = false;
  String? _error;
  Timer? _pollTimer;
  int _pollCount = 0;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _fetchStatus();
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _fetchStatus({bool silent = false}) async {
    if (!silent) {
      setState(() {
        _loading = true;
        _error = null;
      });
    }
    try {
      final res = await _api.getOrderPaymentStatus(
        widget.appState,
        widget.orderId,
      );
      if (!mounted) return;
      setState(() {
        _status = res;
        _loading = false;
      });
      _schedulePollIfNeeded(res);
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.message;
        _loading = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _error = widget.appState.isArabic
            ? 'تعذر التحقق من حالة الدفع.'
            : 'Unable to check payment status.';
        _loading = false;
      });
    }
  }

  void _schedulePollIfNeeded(OrderPaymentStatusModel res) {
    final stillPending = res.orderStatus == 'AWAITING_PAYMENT' &&
        res.paymentStatus == 'PENDING';
    if (!stillPending || _pollCount >= _maxPolls) {
      _pollTimer?.cancel();
      return;
    }
    _pollTimer ??= Timer.periodic(const Duration(seconds: 2), (_) {
      if (!mounted || _pollCount >= _maxPolls) {
        _pollTimer?.cancel();
        return;
      }
      _pollCount++;
      _fetchStatus(silent: true);
    });
  }

  Future<void> _retryPayment() async {
    setState(() => _retrying = true);
    try {
      final order = await _api.payOrder(widget.appState, widget.orderId);
      if (!mounted) return;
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
        await _fetchStatus();
      }
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(e.message)),
      );
    } finally {
      if (mounted) setState(() => _retrying = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final st = _status;

    return Scaffold(
      appBar: AppBar(
        title: Text(isAr ? 'نتيجة الدفع' : 'Payment Result'),
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _error != null
              ? Center(
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Text(_error!, textAlign: TextAlign.center),
                        const SizedBox(height: 12),
                        ElevatedButton(
                          onPressed: _fetchStatus,
                          child: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                        ),
                      ],
                    ),
                  ),
                )
              : st == null
                  ? const SizedBox.shrink()
                  : _buildBody(context, st, isAr),
    );
  }

  Widget _buildBody(
    BuildContext context,
    OrderPaymentStatusModel st,
    bool isAr,
  ) {
    final curr = isAr ? 'ج.م' : 'EGP';
    final isPaid = st.paymentStatus == 'PAID' || st.orderStatus == 'CONFIRMED';
    final isOutOfStock = st.orderStatus == 'PAID_OUT_OF_STOCK';
    final isExpired =
        st.orderStatus == 'PAYMENT_EXPIRED' || st.paymentStatus == 'EXPIRED';
    final isFailed = st.paymentStatus == 'FAILED';

    final IconData icon;
    final Color color;
    final String title;
    final String subtitle;

    if (isOutOfStock) {
      icon = Icons.inventory_2_outlined;
      color = Colors.orange.shade800;
      title = isAr
          ? 'تم الدفع بعد نفاد المخزون'
          : 'Paid — Item Out of Stock';
      subtitle = isAr
          ? 'انتهت مهلة الحجز قبل إتمام الدفع ونفد المخزون. سيتم رد المبلغ (${localizePaymentStatus(st.paymentStatus, isArabic: true)}).'
          : 'Your reservation expired before capture and stock sold out. Refund status: ${localizePaymentStatus(st.paymentStatus, isArabic: false)}.';
    } else if (isPaid) {
      icon = Icons.check_circle_rounded;
      color = const Color(0xFF1B5E20);
      title = isAr ? 'تم الدفع بنجاح!' : 'Payment Confirmed!';
      subtitle = isAr
          ? 'تم تأكيد طلبك وجارٍ تجهيزه.'
          : 'Your order is confirmed and being prepared.';
    } else if (isExpired) {
      icon = Icons.timer_off_rounded;
      color = Colors.amber.shade800;
      title = isAr ? 'انتهت مهلة الدفع' : 'Payment Reservation Expired';
      subtitle = isAr
          ? 'انتهت مهلة حجز المخزون (15 دقيقة) دون إتمام الدفع.'
          : 'The 15-minute stock reservation expired before payment completed.';
    } else if (isFailed) {
      icon = Icons.error_rounded;
      color = Theme.of(context).colorScheme.error;
      title = isAr ? 'تم رفض العملية' : 'Payment Declined';
      subtitle = st.latestFailureMessage ??
          (isAr
              ? 'لم تكتمل عملية الدفع. يمكنك المحاولة مرة أخرى.'
              : 'The payment was declined. You can retry while your reservation is active.');
    } else {
      icon = Icons.hourglass_top_rounded;
      color = ZyntroColors.primary;
      title = isAr ? 'بانتظار تأكيد الدفع' : 'Awaiting Payment Confirmation';
      subtitle = isAr
          ? 'نحن نتحقق من حالة العملية...'
          : 'Checking payment confirmation status...';
    }

    return ListView(
      padding: const EdgeInsets.all(20),
      children: [
        Container(
          padding: const EdgeInsets.all(20),
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: Column(
            children: [
              Icon(icon, size: 54, color: color),
              const SizedBox(height: 12),
              Text(
                title,
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.w800,
                  color: color,
                ),
              ),
              const SizedBox(height: 6),
              Text(
                subtitle,
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontSize: 13.5,
                  color: Theme.of(context).colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 16),
              const Divider(),
              const SizedBox(height: 8),
              _infoRow(
                isAr ? 'رقم الطلب' : 'Order Number',
                st.orderNumber,
                ltr: true,
              ),
              _infoRow(
                isAr ? 'الإجمالي' : 'Amount',
                '${formatEgpDecimal(st.grandTotal)} $curr',
                ltr: true,
              ),
              if (st.installmentPlan != null)
                _infoRow(
                  isAr ? 'خطة التقسيط' : 'Installment Plan',
                  isAr
                      ? '${st.installmentPlan!.providerName} • ${st.installmentPlan!.tenureMonths} شهر (${formatEgpDecimal(st.installmentPlan!.monthlyAmount)} $curr/ش)'
                      : '${st.installmentPlan!.providerName} • ${st.installmentPlan!.tenureMonths}m (${formatEgpDecimal(st.installmentPlan!.monthlyAmount)} $curr/mo)',
                  ltr: !isAr,
                ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        if (st.canRetryPayment)
          ElevatedButton(
            onPressed: _retrying ? null : _retryPayment,
            style: ElevatedButton.styleFrom(
              minimumSize: const Size.fromHeight(48),
            ),
            child: Text(
              _retrying
                  ? (isAr ? 'جارٍ التجهيز...' : 'Preparing...')
                  : (isAr ? 'إعادة محاولة الدفع' : 'Retry Payment'),
            ),
          ),
        if (st.canRetryPayment) const SizedBox(height: 10),
        OutlinedButton(
          onPressed: () => Navigator.of(context).pushReplacement(
            MaterialPageRoute<void>(
              builder: (_) => OrderDetailScreen(
                appState: widget.appState,
                orderId: st.orderId,
                apiClient: widget.apiClient,
              ),
            ),
          ),
          style: OutlinedButton.styleFrom(
            minimumSize: const Size.fromHeight(48),
          ),
          child: Text(isAr ? 'عرض تفاصيل الطلب' : 'View Order Details'),
        ),
      ],
    );
  }

  Widget _infoRow(String label, String value, {bool ltr = false}) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: const TextStyle(fontSize: 13)),
          Flexible(
            child: Directionality(
              textDirection: ltr ? TextDirection.ltr : TextDirection.rtl,
              child: Text(
                value,
                textAlign: TextAlign.end,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w700,
                  fontFeatures: [FontFeature.tabularFigures()],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
