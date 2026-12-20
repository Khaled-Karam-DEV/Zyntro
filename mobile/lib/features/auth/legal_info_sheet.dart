import 'package:flutter/material.dart';
import '../../core/theme/zyntro_theme.dart';

enum LegalDocType { privacy, terms }

Future<void> showLegalInfoSheet(
  BuildContext context, {
  required LegalDocType type,
  required bool isArabic,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (ctx) {
      final isDark = Theme.of(ctx).brightness == Brightness.dark;
      final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
      final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
      final title = type == LegalDocType.privacy
          ? (isArabic ? 'سياسة الخصوصية' : 'Privacy Policy')
          : (isArabic ? 'شروط الاستخدام' : 'Terms of Service');
      final items = type == LegalDocType.privacy
          ? (isArabic
              ? const [
                  ('البيانات التي نجمعها', 'الاسم والبريد الإلكتروني ورقم الهاتف الاختياري وعناوين التوصيل وسجلات الطلبات فقط لتنفيذ المشتريات داخل مصر.'),
                  ('حماية الجلسات', 'يتم حفظ رموز الدخول داخل التخزين المشفر للنظام (Keychain / Android Keystore) ولا يتم حفظ كلمات المرور مطلقاً.'),
                  ('حذف الحساب', 'يمكنك حذف حسابك نهائياً من تبويب حسابي في أي وقت لإخفاء بياناتك الشخصية وحذف العناوين وروابط الدخول الاجتماعي.'),
                ]
              : const [
                  ('Data we collect', 'Your name, email, optional mobile number, delivery addresses, and order history solely to fulfill electronics purchases in Egypt.'),
                  ('Encrypted session storage', 'Session tokens are stored in OS-encrypted Keychain / Android Keystore storage. Passwords are never saved on device.'),
                  ('Account deletion', 'You can permanently delete your account from the Account tab at any time to anonymize personal data, remove addresses, and revoke sessions.'),
                ])
          : (isArabic
              ? const [
                  ('الأسعار والمخزون', 'جميع الأسعار بالجنيه المصري بأرقام غربية (0-9). يتم حجز مخزون طلبات البطاقات والتقسيط لمدة 15 دقيقة حتى تأكيد الدفع.'),
                  ('التوصيل والضمان', 'تطبق مواعيد قطع التوصيل بتوقيت القاهرة (16:00 مع استثناء الجمعة) مع استرجاع قياسي خلال 14 يوماً وضمان الوكيل الرسمي.'),
                  ('الدفع للسلع المادية', 'تتم معالجة مدفوعات الإلكترونيات عبر مزودي دفع معتمدين أو الدفع عند الاستلام.'),
                ]
              : const [
                  ('Pricing and stock', 'All prices are in EGP using Western digits (0-9). Card and installment orders reserve inventory for 15 minutes pending confirmation.'),
                  ('Delivery and warranty', 'Delivery cutoffs follow Africa/Cairo time (16:00, excluding Fridays), with 14-day returns and official manufacturer warranty.'),
                  ('Physical goods payments', 'Electronics orders are processed via approved third-party payment providers or Cash on Delivery.'),
                ]);

      return Directionality(
        textDirection: isArabic ? TextDirection.rtl : TextDirection.ltr,
        child: Container(
          constraints: BoxConstraints(maxHeight: MediaQuery.sizeOf(ctx).height * 0.78),
          decoration: BoxDecoration(
            color: Theme.of(ctx).cardColor,
            borderRadius: const BorderRadius.vertical(top: Radius.circular(20)),
            border: Border(top: BorderSide(color: borderColor)),
          ),
          padding: const EdgeInsetsDirectional.fromSTEB(18, 14, 18, 22),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      title,
                      style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w600),
                    ),
                  ),
                  IconButton(
                    onPressed: () => Navigator.of(ctx).pop(),
                    icon: const Icon(Icons.close_rounded, size: 20),
                  ),
                ],
              ),
              Text(
                isArabic ? 'آخر تحديث: ديسمبر 2026' : 'Last updated: December 2026',
                style: TextStyle(fontSize: 12, color: muted),
              ),
              const SizedBox(height: 12),
              Flexible(
                child: ListView.separated(
                  shrinkWrap: true,
                  itemCount: items.length,
                  separatorBuilder: (_, _) => const SizedBox(height: 10),
                  itemBuilder: (_, index) {
                    final entry = items[index];
                    return Container(
                      padding: const EdgeInsetsDirectional.all(14),
                      decoration: BoxDecoration(
                        color: isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised,
                        borderRadius: BorderRadius.circular(ZyntroRadii.button),
                        border: Border.all(color: borderColor),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(entry.$1, style: const TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600)),
                          const SizedBox(height: 4),
                          Text(entry.$2, style: TextStyle(fontSize: 12.5, height: 1.45, color: muted)),
                        ],
                      ),
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      );
    },
  );
}
