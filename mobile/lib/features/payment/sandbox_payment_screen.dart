import 'dart:async';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import 'payment_result_screen.dart';

class SandboxPaymentScreen extends StatefulWidget {
  const SandboxPaymentScreen({
    super.key,
    required this.appState,
    required this.sessionId,
    this.apiClient,
  });

  final AppState appState;
  final String sessionId;
  final ZyntroApiClient? apiClient;

  @override
  State<SandboxPaymentScreen> createState() => _SandboxPaymentScreenState();
}

class _SandboxPaymentScreenState extends State<SandboxPaymentScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  SandboxSessionDetailModel? _session;
  bool _loading = true;
  bool _submitting = false;
  String? _error;
  Timer? _countdownTimer;
  Duration _remaining = Duration.zero;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _loadSession();
  }

  @override
  void dispose() {
    _countdownTimer?.cancel();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _loadSession() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final session = await _api.getSandboxSession(
        widget.appState,
        widget.sessionId,
      );
      if (!mounted) return;
      setState(() {
        _session = session;
        _loading = false;
      });
      _startCountdown(session.expiresAt);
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
            ? 'تعذر تحميل جلسة الدفع التجريبية.'
            : 'Unable to load sandbox payment session.';
        _loading = false;
      });
    }
  }

  void _startCountdown(String expiresAtIso) {
    _countdownTimer?.cancel();
    final expires = DateTime.tryParse(expiresAtIso)?.toUtc();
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

  Future<void> _complete(String outcome) async {
    final session = _session;
    if (session == null || _submitting) return;
    setState(() => _submitting = true);
    try {
      final res = await _api.completeSandboxSession(
        widget.appState,
        session.sessionId,
        outcome: outcome,
        failureReason:
            outcome == 'FAILED' ? 'Simulated 3DS card/BNPL decline' : null,
      );
      if (!mounted) return;
      Navigator.of(context).pushReplacement(
        MaterialPageRoute<void>(
          builder: (_) => PaymentResultScreen(
            appState: widget.appState,
            orderId: res.orderId,
            apiClient: widget.apiClient,
          ),
        ),
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(e.message)),
      );
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  String _formatRemaining() {
    final mins = _remaining.inMinutes.toString().padLeft(2, '0');
    final secs = (_remaining.inSeconds % 60).toString().padLeft(2, '0');
    return '$mins:$secs';
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final s = _session;
    final curr = isAr ? 'ج.م' : 'EGP';

    return Scaffold(
      appBar: AppBar(
        title: Text(
          isAr ? 'بوابة الدفع التجريبية (3DS)' : 'Sandbox 3DS / BNPL',
        ),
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
                          onPressed: _loadSession,
                          child: Text(isAr ? 'إعادة المحاولة' : 'Retry'),
                        ),
                      ],
                    ),
                  ),
                )
              : s == null
                  ? const SizedBox.shrink()
                  : ListView(
                      padding: const EdgeInsets.all(20),
                      children: [
                        Container(
                          padding: const EdgeInsets.all(18),
                          decoration: BoxDecoration(
                            color: Theme.of(context).cardColor,
                            borderRadius:
                                BorderRadius.circular(ZyntroRadii.card),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Text(
                                    isAr
                                        ? 'محاكي الدفع المحلي'
                                        : 'Local Sandbox Gateway',
                                    style: const TextStyle(
                                      fontSize: 16,
                                      fontWeight: FontWeight.w800,
                                    ),
                                  ),
                                  Directionality(
                                    textDirection: TextDirection.ltr,
                                    child: Container(
                                      padding: const EdgeInsets.symmetric(
                                        horizontal: 10,
                                        vertical: 4,
                                      ),
                                      decoration: BoxDecoration(
                                        color: ZyntroColors.primary,
                                        borderRadius: BorderRadius.circular(99),
                                      ),
                                      child: Text(
                                        _formatRemaining(),
                                        style: const TextStyle(
                                          fontWeight: FontWeight.w800,
                                          color: Colors.white,
                                          fontFeatures: [
                                            FontFeature.tabularFigures(),
                                          ],
                                        ),
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 12),
                              _row(
                                isAr ? 'رقم الطلب' : 'Order',
                                s.orderNumber,
                              ),
                              _row(
                                isAr ? 'الطريقة' : 'Method',
                                localizePaymentMethod(s.paymentMethod, isArabic: isAr),
                                ltr: !isAr,
                              ),
                              if (s.installmentProviderName != null &&
                                  s.tenureMonths != null)
                                _row(
                                  isAr ? 'خطة التقسيط' : 'Plan',
                                  isAr
                                      ? '${s.installmentProviderName} (${s.tenureMonths} شهر)'
                                      : '${s.installmentProviderName} (${s.tenureMonths}m)',
                                  ltr: !isAr,
                                ),
                              if (s.monthlyAmount != null)
                                _row(
                                  isAr ? 'القسط الشهري' : 'Monthly',
                                  '${formatEgpDecimal(s.monthlyAmount!)} $curr',
                                ),
                              const Divider(height: 20),
                              Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Text(
                                    isAr ? 'المبلغ المستحق' : 'Amount Due',
                                    style: const TextStyle(
                                      fontWeight: FontWeight.w800,
                                    ),
                                  ),
                                  Directionality(
                                    textDirection: TextDirection.ltr,
                                    child: Text(
                                      '${formatEgpDecimal(s.amount)} $curr',
                                      style: const TextStyle(
                                        fontSize: 18,
                                        fontWeight: FontWeight.w800,
                                        color: ZyntroColors.primary,
                                        fontFeatures: [
                                          FontFeature.tabularFigures(),
                                        ],
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 20),
                        ElevatedButton.icon(
                          onPressed: _submitting
                              ? null
                              : () => _complete('SUCCESS'),
                          style: ElevatedButton.styleFrom(
                            minimumSize: const Size.fromHeight(50),
                            backgroundColor: const Color(0xFF1B5E20),
                            foregroundColor: Colors.white,
                          ),
                          icon: const Icon(Icons.verified_user_rounded),
                          label: Text(
                            _submitting
                                ? (isAr ? 'جارٍ التنفيذ...' : 'Processing...')
                                : (isAr
                                    ? 'محاكاة قبول الدفع (3DS)'
                                    : 'Simulate Approved'),
                          ),
                        ),
                        const SizedBox(height: 10),
                        OutlinedButton.icon(
                          onPressed:
                              _submitting ? null : () => _complete('FAILED'),
                          style: OutlinedButton.styleFrom(
                            minimumSize: const Size.fromHeight(50),
                            foregroundColor:
                                Theme.of(context).colorScheme.error,
                          ),
                          icon: const Icon(Icons.cancel_outlined),
                          label: Text(
                            isAr ? 'محاكاة رفض العملية' : 'Simulate Declined',
                          ),
                        ),
                      ],
                    ),
    );
  }

  Widget _row(String label, String value, {bool ltr = true}) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: const TextStyle(fontSize: 13)),
          Directionality(
            textDirection: ltr ? TextDirection.ltr : TextDirection.rtl,
            child: Text(
              value,
              style: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w700,
                fontFeatures: [FontFeature.tabularFigures()],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
