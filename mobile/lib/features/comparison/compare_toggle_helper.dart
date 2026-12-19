import 'package:flutter/material.dart';
import '../../core/state/app_state.dart';
import '../../data/mock_catalog.dart';

Future<void> handleProductCompareToggle(
  BuildContext context, {
  required AppState appState,
  required ProductModel product,
}) {
  final slug = product.slug;
  if (slug == null || slug.isEmpty) return Future.value();
  return handleCompareToggle(
    context,
    appState: appState,
    item: CompareTrayItem(
      slug: slug,
      name: appState.isArabic ? product.titleAr : product.titleEn,
      imageUrl: product.imageUrl,
      categorySlug: product.categorySlug ?? '',
      categoryName: product.categoryName ?? '',
      priceEgp: product.priceEgp,
    ),
  );
}

Future<void> handleCompareToggle(
  BuildContext context, {
  required AppState appState,
  required CompareTrayItem item,
}) async {
  final isAr = appState.isArabic;
  final result = appState.addOrToggleCompare(item);
  final messenger = ScaffoldMessenger.maybeOf(context);

  switch (result) {
    case CompareToggleResult.added:
      messenger?.showSnackBar(
        SnackBar(
          content: Text(isAr ? 'تمت الإضافة للمقارنة' : 'Added to comparison'),
          duration: const Duration(seconds: 1),
        ),
      );
      return;
    case CompareToggleResult.removed:
      messenger?.showSnackBar(
        SnackBar(
          content: Text(isAr ? 'تمت الإزالة من المقارنة' : 'Removed from comparison'),
          duration: const Duration(seconds: 1),
        ),
      );
      return;
    case CompareToggleResult.maxReached:
      messenger?.showSnackBar(
        SnackBar(
          content: Text(
            isAr
                ? 'يمكنك مقارنة ما يصل إلى 4 منتجات فقط'
                : 'You can compare up to 4 products at a time',
          ),
          duration: const Duration(seconds: 2),
        ),
      );
      return;
    case CompareToggleResult.conflict:
      final currentCat = appState.currentCompareGroupLabel;
      final nextCat = appState
          .resolveCompareGroup(item.categorySlug, fallbackName: item.categoryName)
          .groupLabel;

      final shouldReplace = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(isAr ? 'تغيير نوع المقارنة؟' : 'Switch comparison category?'),
          content: Text(
            isAr
                ? 'لا يمكن مقارنة $currentCat مع $nextCat. هل تريد مسح المقارنة الحالية والبدء بمنتجات $nextCat؟'
                : 'Cannot compare $currentCat with $nextCat. Clear your current comparison to compare $nextCat?',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(false),
              child: Text(isAr ? 'إلغاء' : 'Cancel'),
            ),
            ElevatedButton(
              onPressed: () => Navigator.of(ctx).pop(true),
              child: Text(isAr ? 'مسح وإضافة' : 'Clear & add'),
            ),
          ],
        ),
      );
      if (shouldReplace == true) {
        appState.replaceCompareWith(item);
      }
      return;
  }
}
