import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../data/mock_catalog.dart';

Future<void> handleAddProductToCart(
  BuildContext context, {
  required AppState appState,
  required ZyntroApiClient api,
  required ProductModel product,
}) async {
  final isAr = appState.isArabic;
  final title = isAr ? product.titleAr : product.titleEn;
  final slug = product.slug?.trim();

  if (slug == null || slug.isEmpty) {
    appState.addToCart();
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text('${isAr ? 'تمت الإضافة:' : 'Added to cart:'} $title'),
        duration: const Duration(seconds: 1),
      ),
    );
    return;
  }

  try {
    final detail = await api.fetchProductDetail(
      slug: slug,
      locale: appState.locale.languageCode,
    );
    final variants = detail.variants;
    ProductVariantModel? chosen;
    for (final v in variants) {
      if (v.defaultVariant && v.inStock) {
        chosen = v;
        break;
      }
    }
    chosen ??= variants.cast<ProductVariantModel?>().firstWhere(
          (v) => v != null && v.inStock,
          orElse: () => null,
        );
    if (chosen == null || !chosen.inStock) {
      if (!context.mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            isAr ? 'هذا المنتج غير متوفر حالياً.' : 'This product is currently out of stock.',
          ),
        ),
      );
      return;
    }

    await api.addCartItem(appState, chosen.sku);
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text('${isAr ? 'تمت الإضافة:' : 'Added to cart:'} $title'),
        duration: const Duration(seconds: 1),
      ),
    );
  } on ApiException catch (e) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(e.message)),
    );
  } catch (_) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          isAr ? 'تعذر إضافة المنتج إلى السلة.' : 'Unable to add item to cart.',
        ),
      ),
    );
  }
}

Future<void> handleToggleProductWishlist(
  BuildContext context, {
  required AppState appState,
  required ZyntroApiClient api,
  required ProductModel product,
}) async {
  final isAr = appState.isArabic;
  if (appState.session == null) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          isAr ? 'سجّل الدخول لحفظ المنتجات في المفضلة.' : 'Sign in to save items to your wishlist.',
        ),
        action: SnackBarAction(
          label: isAr ? 'دخول' : 'Sign in',
          onPressed: () => appState.setNavIndex(3),
        ),
      ),
    );
    return;
  }

  try {
    if (appState.isWishlisted(product.id)) {
      await api.removeWishlistItem(appState, product.id);
      return;
    }
    try {
      await api.addWishlistItem(appState, product.id);
    } on ApiException catch (e) {
      if (e.errorCode == 'PRODUCT_NOT_FOUND' && product.slug != null && product.slug!.trim().isNotEmpty) {
        final detail = await api.fetchProductDetail(
          slug: product.slug!.trim(),
          locale: appState.locale.languageCode,
        );
        if (appState.isWishlisted(detail.id)) {
          await api.removeWishlistItem(appState, detail.id);
          return;
        }
        await api.addWishlistItem(appState, detail.id);
      } else {
        rethrow;
      }
    }
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(isAr ? 'تم الحفظ في المفضلة' : 'Saved to wishlist'),
        duration: const Duration(seconds: 1),
      ),
    );
  } on ApiException catch (e) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(e.message)),
    );
  } catch (_) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(isAr ? 'تعذر تحديث المفضلة.' : 'Unable to update wishlist.'),
      ),
    );
  }
}
