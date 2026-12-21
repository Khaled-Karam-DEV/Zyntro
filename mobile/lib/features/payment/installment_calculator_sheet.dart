import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_payment_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class ProductInstallmentStrip extends StatelessWidget {
  const ProductInstallmentStrip({
    super.key,
    required this.appState,
    required this.calculation,
    required this.onTap,
  });

  final AppState appState;
  final InstallmentCalculationModel calculation;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    if (!calculation.eligible || calculation.lowestMonthlyAmount == null) {
      return const SizedBox.shrink();
    }
    final isAr = appState.isArabic;
    final cs = Theme.of(context).colorScheme;
    final monthly = formatEgpDecimal(calculation.lowestMonthlyAmount!);
    final zeroMonths = calculation.maxZeroInterestMonths;

    final isDark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(12),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: AlignmentDirectional.centerEnd,
            end: AlignmentDirectional.centerStart,
            colors: isDark
                ? const [ZyntroColors.accentGradFromDark, ZyntroColors.accentGradToDark]
                : const [ZyntroColors.accentGradFromLight, ZyntroColors.accentGradToLight],
          ),
          borderRadius: BorderRadius.circular(12),
        ),
        child: Row(
          children: [
            const Icon(
              Icons.account_balance_wallet_outlined,
              size: 18,
              color: ZyntroColors.primary,
            ),
            const SizedBox(width: 8),
            Expanded(
              child: Wrap(
                crossAxisAlignment: WrapCrossAlignment.center,
                spacing: 4,
                children: [
                  Text(
                    isAr ? 'قسّط من' : 'From',
                    style: const TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  Directionality(
                    textDirection: TextDirection.ltr,
                    child: Text(
                      '$monthly ${isAr ? "ج.م/شهر" : "EGP/mo"}',
                      style: const TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w800,
                        color: ZyntroColors.primary,
                        fontFeatures: [FontFeature.tabularFigures()],
                      ),
                    ),
                  ),
                  if (zeroMonths != null && zeroMonths > 0)
                    Directionality(
                      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                      child: Text(
                        isAr
                            ? '• حتى $zeroMonths شهر 0% فوائد'
                            : '• up to ${zeroMonths}m 0% interest',
                        style: TextStyle(
                          fontSize: 11.5,
                          color: cs.onSurfaceVariant,
                          fontFeatures: const [FontFeature.tabularFigures()],
                        ),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(width: 6),
            Text(
              isAr ? 'عرض الخطط' : 'Check plans',
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w700,
                color: ZyntroColors.primary,
              ),
            ),
            const SizedBox(width: 2),
            Icon(
              isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded,
              size: 18,
              color: ZyntroColors.primary,
            ),
          ],
        ),
      ),
    );
  }
}

Future<void> showInstallmentCalculatorSheet(
  BuildContext context, {
  required AppState appState,
  required InstallmentCalculationModel calculation,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    backgroundColor: Theme.of(context).scaffoldBackgroundColor,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
    ),
    builder: (_) => DraggableScrollableSheet(
      initialChildSize: 0.78,
      minChildSize: 0.5,
      maxChildSize: 0.94,
      expand: false,
      builder: (context, scrollController) => InstallmentCalculatorSheet(
        appState: appState,
        calculation: calculation,
        scrollController: scrollController,
      ),
    ),
  );
}

class InstallmentCalculatorSheet extends StatefulWidget {
  const InstallmentCalculatorSheet({
    super.key,
    required this.appState,
    required this.calculation,
    this.scrollController,
  });

  final AppState appState;
  final InstallmentCalculationModel calculation;
  final ScrollController? scrollController;

  @override
  State<InstallmentCalculatorSheet> createState() =>
      _InstallmentCalculatorSheetState();
}

class _InstallmentCalculatorSheetState
    extends State<InstallmentCalculatorSheet> {
  int? _selectedTenure;
  bool _zeroInterestOnly = false;

  static const List<int> _defaultTenures = [3, 6, 12, 18, 24, 36];

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final cs = Theme.of(context).colorScheme;
    final tenures = widget.calculation.availableTenures.isNotEmpty
        ? widget.calculation.availableTenures
        : _defaultTenures;

    final filtered = widget.calculation.plans.where((p) {
      if (_zeroInterestOnly && !p.zeroInterest) return false;
      if (_selectedTenure != null && p.tenureMonths != _selectedTenure) {
        return false;
      }
      return true;
    }).toList();

    return Column(
      children: [
        Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(16, 12, 16, 8),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Center(
                child: Container(
                  width: 36,
                  height: 4,
                  decoration: BoxDecoration(
                    color: cs.outlineVariant,
                    borderRadius: BorderRadius.circular(99),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text(
                    isAr ? 'حاسبة التقسيط الشهري' : 'Installment Calculator',
                    style: const TextStyle(
                      fontSize: 17,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                  Directionality(
                    textDirection: TextDirection.ltr,
                    child: Text(
                      '${formatEgp(widget.calculation.principalAmount)} ${isAr ? "ج.م" : "EGP"}',
                      style: const TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w800,
                        color: ZyntroColors.primary,
                        fontFeatures: [FontFeature.tabularFigures()],
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    Padding(
                      padding: const EdgeInsetsDirectional.only(end: 6),
                      child: ChoiceChip(
                        label: Text(isAr ? 'الكل' : 'All'),
                        selected: _selectedTenure == null,
                        onSelected: (_) =>
                            setState(() => _selectedTenure = null),
                      ),
                    ),
                    ...tenures.map(
                      (m) => Padding(
                        padding: const EdgeInsetsDirectional.only(end: 6),
                        child: ChoiceChip(
                          label: Directionality(
                            textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                            child: Text(isAr ? '$m شهر' : '${m}m'),
                          ),
                          selected: _selectedTenure == m,
                          onSelected: (_) =>
                              setState(() => _selectedTenure = m),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 6),
              FilterChip(
                label: Text(
                  isAr ? 'فائدة 0% فقط' : '0% Interest only',
                  style: const TextStyle(fontWeight: FontWeight.w600),
                ),
                selected: _zeroInterestOnly,
                onSelected: (v) => setState(() => _zeroInterestOnly = v),
              ),
            ],
          ),
        ),
        const Divider(height: 1),
        Expanded(
          child: filtered.isEmpty
              ? Center(
                  child: Text(
                    isAr
                        ? 'لا توجد خطط مطابقة لهذا الفلتر'
                        : 'No plans match the selected filters.',
                    style: TextStyle(color: cs.onSurfaceVariant),
                  ),
                )
              : ListView.separated(
                  controller: widget.scrollController,
                  padding: const EdgeInsets.all(16),
                  itemCount: filtered.length,
                  separatorBuilder: (_, _) => const SizedBox(height: 10),
                  itemBuilder: (context, index) => _PlanCard(
                    plan: filtered[index],
                    isAr: isAr,
                  ),
                ),
        ),
      ],
    );
  }
}

class _PlanCard extends StatelessWidget {
  const _PlanCard({required this.plan, required this.isAr});

  final InstallmentPlanModel plan;
  final bool isAr;

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final curr = isAr ? 'ج.م' : 'EGP';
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
            children: [
              Expanded(
                child: Row(
                  children: [
                    Flexible(
                      child: Text(
                        plan.providerName,
                        style: const TextStyle(
                          fontSize: 14.5,
                          fontWeight: FontWeight.w800,
                        ),
                      ),
                    ),
                    const SizedBox(width: 6),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 7,
                        vertical: 2,
                      ),
                      decoration: BoxDecoration(
                        color: cs.surfaceContainerHighest,
                        borderRadius: BorderRadius.circular(6),
                      ),
                      child: Directionality(
                        textDirection: TextDirection.ltr,
                        child: Text(
                          plan.providerType,
                          style: TextStyle(
                            fontSize: 10,
                            fontWeight: FontWeight.w700,
                            color: cs.onSurfaceVariant,
                          ),
                        ),
                      ),
                    ),
                    if (plan.zeroInterest) ...[
                      const SizedBox(width: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 7,
                          vertical: 2,
                        ),
                        decoration: BoxDecoration(
                          color: const Color(0xFFE8F5E9),
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: Directionality(
                          textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
                          child: Text(
                            isAr ? '0% فوائد' : '0% APR',
                            style: const TextStyle(
                              fontSize: 10,
                              fontWeight: FontWeight.w700,
                              color: Color(0xFF1B5E20),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              Directionality(
                textDirection: TextDirection.ltr,
                child: Text(
                  '${formatEgpDecimal(plan.monthlyAmount)} $curr/${isAr ? "شهر" : "mo"}',
                  style: const TextStyle(
                    fontSize: 14.5,
                    fontWeight: FontWeight.w800,
                    color: ZyntroColors.primary,
                    fontFeatures: [FontFeature.tabularFigures()],
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          Wrap(
            spacing: 14,
            runSpacing: 4,
            children: [
              _metaItem(
                isAr ? 'المدة' : 'Tenure',
                '${plan.tenureMonths} ${isAr ? "شهر" : "mo"}',
                cs,
              ),
              _metaItem(
                isAr ? 'المقدم' : 'Down',
                '${formatEgpDecimal(plan.downPayment)} $curr',
                cs,
              ),
              _metaItem(
                isAr ? 'المصاريف الإدارية' : 'Admin Fee',
                '${formatEgpDecimal(plan.adminFee)} $curr',
                cs,
              ),
              _metaItem(
                isAr ? 'الإجمالي' : 'Total',
                '${formatEgpDecimal(plan.totalPayable)} $curr',
                cs,
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _metaItem(String label, String value, ColorScheme cs) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(
          '$label: ',
          style: TextStyle(fontSize: 11.5, color: cs.onSurfaceVariant),
        ),
        Directionality(
          textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
          child: Text(
            value,
            style: const TextStyle(
              fontSize: 11.5,
              fontWeight: FontWeight.w700,
              fontFeatures: [FontFeature.tabularFigures()],
            ),
          ),
        ),
      ],
    );
  }
}
