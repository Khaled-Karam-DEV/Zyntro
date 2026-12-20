import '../state/app_state.dart';
import 'zyntro_api_client.dart';
import 'zyntro_payment_api.dart';

String localizeOrderStatus(String status, {required bool isArabic}) {
  final normalized = status.trim().toUpperCase();
  if (!isArabic) {
    return normalized.replaceAll('_', ' ');
  }
  switch (normalized) {
    case 'AWAITING_PAYMENT':
      return 'بانتظار الدفع';
    case 'PENDING_CONFIRMATION':
      return 'بانتظار التأكيد';
    case 'CONFIRMED':
      return 'مؤكد';
    case 'PROCESSING':
      return 'قيد التجهيز';
    case 'SHIPPED':
      return 'تم الشحن';
    case 'OUT_FOR_DELIVERY':
      return 'خرج للتوصيل';
    case 'READY_FOR_PICKUP':
      return 'جاهز للاستلام';
    case 'DELIVERED':
      return 'تم التسليم';
    case 'CANCELLED':
      return 'ملغي';
    case 'PAYMENT_EXPIRED':
    case 'EXPIRED':
      return 'انتهت مهلة الدفع';
    case 'PAID_OUT_OF_STOCK':
      return 'مدفوع — نفد المخزون';
    case 'REFUND_REQUIRED':
      return 'يتطلب استرداداً';
    case 'REFUNDED':
      return 'تم الاسترداد';
    default:
      return normalized.replaceAll('_', ' ');
  }
}

String localizePaymentStatus(String status, {required bool isArabic}) {
  final normalized = status.trim().toUpperCase();
  if (!isArabic) {
    return normalized.replaceAll('_', ' ');
  }
  switch (normalized) {
    case 'PENDING':
      return 'قيد الانتظار';
    case 'AUTHORIZED':
      return 'مصرح به';
    case 'PAID':
      return 'مدفوع';
    case 'FAILED':
      return 'فشل الدفع';
    case 'EXPIRED':
      return 'منتهي الصلاحية';
    case 'REFUND_REQUIRED':
      return 'يتطلب استرداداً';
    case 'REFUNDED':
      return 'تم الاسترداد';
    case 'COD_PENDING':
      return 'عند الاستلام';
    default:
      return normalized.replaceAll('_', ' ');
  }
}

String localizePaymentMethod(String method, {required bool isArabic}) {
  final normalized = method.trim().toUpperCase();
  if (!isArabic) {
    return normalized.replaceAll('_', ' ');
  }
  switch (normalized) {
    case 'COD':
      return 'الدفع عند الاستلام';
    case 'CARD':
      return 'بطاقة بنكية';
    case 'INSTALLMENT':
      return 'تقسيط شهري';
    default:
      return normalized.replaceAll('_', ' ');
  }
}

class CartItemModel {
  const CartItemModel({
    required this.productId,
    required this.productSlug,
    required this.sku,
    required this.title,
    this.variantLabel,
    this.imageUrl,
    required this.brandName,
    this.sellerName,
    this.fulfilledByZyntro = true,
    required this.unitPrice,
    required this.quantity,
    required this.availableQty,
    required this.lineTotal,
    required this.inStock,
    required this.available,
    required this.heavyAppliance,
  });

  final String productId;
  final String productSlug;
  final String sku;
  final String title;
  final String? variantLabel;
  final String? imageUrl;
  final String brandName;
  final String? sellerName;
  final bool fulfilledByZyntro;
  final num unitPrice;
  final int quantity;
  final int availableQty;
  final num lineTotal;
  final bool inStock;
  final bool available;
  final bool heavyAppliance;

  factory CartItemModel.fromJson(Map<String, dynamic> j) => CartItemModel(
        productId: (j['productId'] as String?) ?? '',
        productSlug: (j['productSlug'] as String?) ?? '',
        sku: (j['sku'] as String?) ?? '',
        title: (j['title'] as String?) ?? '',
        variantLabel: j['variantLabel'] as String?,
        imageUrl: j['imageUrl'] as String?,
        brandName: (j['brandName'] as String?) ?? '',
        sellerName: j['sellerName'] as String?,
        fulfilledByZyntro: j['fulfilledByZyntro'] as bool? ?? true,
        unitPrice: (j['unitPrice'] as num?) ?? 0,
        quantity: (j['quantity'] as num?)?.toInt() ?? 1,
        availableQty: (j['availableQty'] as num?)?.toInt() ?? 0,
        lineTotal: (j['lineTotal'] as num?) ?? 0,
        inStock: j['inStock'] as bool? ?? false,
        available: j['available'] as bool? ?? false,
        heavyAppliance: j['heavyAppliance'] as bool? ?? false,
      );
}

class CartPayloadModel {
  const CartPayloadModel({
    required this.items,
    required this.totalQuantity,
    required this.subtotal,
    this.couponCode,
    this.couponDescription,
    required this.discountTotal,
    required this.shippingFee,
    required this.freeShipping,
    required this.grandTotal,
    required this.hasHeavyAppliance,
    required this.deliveryAvailable,
    this.deliveryUnavailableReason,
    this.estimatedDeliveryText,
    required this.warnings,
  });

  final List<CartItemModel> items;
  final int totalQuantity;
  final num subtotal;
  final String? couponCode;
  final String? couponDescription;
  final num discountTotal;
  final num shippingFee;
  final bool freeShipping;
  final num grandTotal;
  final bool hasHeavyAppliance;
  final bool deliveryAvailable;
  final String? deliveryUnavailableReason;
  final String? estimatedDeliveryText;
  final List<String> warnings;

  factory CartPayloadModel.fromJson(Map<String, dynamic> j) {
    final rawItems = j['items'] as List<dynamic>? ?? const [];
    final rawWarnings = j['warnings'] as List<dynamic>? ?? const [];
    return CartPayloadModel(
      items: rawItems.whereType<Map<String, dynamic>>().map(CartItemModel.fromJson).toList(),
      totalQuantity: (j['totalQuantity'] as num?)?.toInt() ?? 0,
      subtotal: (j['subtotal'] as num?) ?? 0,
      couponCode: j['couponCode'] as String?,
      couponDescription: j['couponDescription'] as String?,
      discountTotal: (j['discountTotal'] as num?) ?? 0,
      shippingFee: (j['shippingFee'] as num?) ?? 0,
      freeShipping: j['freeShipping'] as bool? ?? false,
      grandTotal: (j['grandTotal'] as num?) ?? 0,
      hasHeavyAppliance: j['hasHeavyAppliance'] as bool? ?? false,
      deliveryAvailable: j['deliveryAvailable'] as bool? ?? true,
      deliveryUnavailableReason: j['deliveryUnavailableReason'] as String?,
      estimatedDeliveryText: j['estimatedDeliveryText'] as String?,
      warnings: rawWarnings
          .whereType<Map<String, dynamic>>()
          .map((w) => (w['message'] as String?) ?? '')
          .where((m) => m.isNotEmpty)
          .toList(),
    );
  }
}

class WishlistItemModel {
  const WishlistItemModel({
    required this.id,
    required this.productId,
    required this.productSlug,
    required this.sku,
    required this.title,
    required this.brandName,
    this.imageUrl,
    required this.price,
    required this.inStock,
  });

  final String id;
  final String productId;
  final String productSlug;
  final String sku;
  final String title;
  final String brandName;
  final String? imageUrl;
  final num price;
  final bool inStock;

  factory WishlistItemModel.fromJson(Map<String, dynamic> j) => WishlistItemModel(
        id: (j['id'] as String?) ?? '',
        productId: (j['productId'] as String?) ?? '',
        productSlug: (j['productSlug'] as String?) ?? '',
        sku: (j['sku'] as String?) ?? '',
        title: (j['title'] as String?) ?? '',
        brandName: (j['brandName'] as String?) ?? '',
        imageUrl: j['imageUrl'] as String?,
        price: (j['price'] as num?) ?? 0,
        inStock: j['inStock'] as bool? ?? false,
      );
}

class DeliveryBranchModel {
  const DeliveryBranchModel({
    required this.id,
    required this.code,
    required this.name,
    required this.address,
    required this.workingHours,
    required this.heavyPickupEnabled,
  });

  final String id;
  final String code;
  final String name;
  final String address;
  final String workingHours;
  final bool heavyPickupEnabled;

  factory DeliveryBranchModel.fromJson(Map<String, dynamic> j) => DeliveryBranchModel(
        id: (j['id'] as String?) ?? '',
        code: (j['code'] as String?) ?? '',
        name: (j['name'] as String?) ?? '',
        address: (j['address'] as String?) ?? '',
        workingHours: (j['workingHours'] as String?) ?? '',
        heavyPickupEnabled: j['heavyPickupEnabled'] as bool? ?? false,
      );
}

class OrderSummaryModel {
  const OrderSummaryModel({
    required this.id,
    required this.orderNumber,
    required this.status,
    required this.grandTotal,
    required this.itemCount,
    required this.firstItemTitle,
    this.firstItemImage,
  });

  final String id;
  final String orderNumber;
  final String status;
  final num grandTotal;
  final int itemCount;
  final String firstItemTitle;
  final String? firstItemImage;

  factory OrderSummaryModel.fromJson(Map<String, dynamic> j) => OrderSummaryModel(
        id: (j['id'] as String?) ?? '',
        orderNumber: (j['orderNumber'] as String?) ?? '',
        status: (j['status'] as String?) ?? '',
        grandTotal: (j['grandTotal'] as num?) ?? 0,
        itemCount: (j['itemCount'] as num?)?.toInt() ?? 0,
        firstItemTitle: (j['firstItemTitle'] as String?) ?? '',
        firstItemImage: j['firstItemImage'] as String?,
      );
}

class OrderDetailModel {
  const OrderDetailModel({
    required this.id,
    required this.orderNumber,
    required this.status,
    required this.fulfillmentType,
    this.paymentMethod = 'COD',
    this.paymentStatus = 'PENDING',
    this.paymentProvider,
    this.reservationExpiresAt,
    this.paidAt,
    this.installmentPlan,
    this.activePaymentSession,
    required this.subtotal,
    required this.discountTotal,
    required this.shippingFee,
    required this.grandTotal,
    this.estimatedDeliveryText,
    this.recipientName,
    this.recipientPhone,
    this.shippingSummary,
    this.pickupBranchName,
    this.pickupBranchAddress,
    required this.cancellable,
    required this.items,
    required this.history,
  });

  final String id;
  final String orderNumber;
  final String status;
  final String fulfillmentType;
  final String paymentMethod;
  final String paymentStatus;
  final String? paymentProvider;
  final String? reservationExpiresAt;
  final String? paidAt;
  final OrderInstallmentSnapshotModel? installmentPlan;
  final PaymentSessionModel? activePaymentSession;
  final num subtotal;
  final num discountTotal;
  final num shippingFee;
  final num grandTotal;
  final String? estimatedDeliveryText;
  final String? recipientName;
  final String? recipientPhone;
  final String? shippingSummary;
  final String? pickupBranchName;
  final String? pickupBranchAddress;
  final bool cancellable;
  final List<Map<String, dynamic>> items;
  final List<Map<String, dynamic>> history;

  factory OrderDetailModel.fromJson(Map<String, dynamic> j) {
    final gov = (j['shippingGovernorate'] as String?) ?? '';
    final area = (j['shippingArea'] as String?) ?? '';
    final street = (j['shippingStreetAddress'] as String?) ?? '';
    final summary = [gov, area, street].where((s) => s.isNotEmpty).join(', ');
    final rawPlan = j['installmentPlan'] as Map<String, dynamic>?;
    final rawSession = j['activePaymentSession'] as Map<String, dynamic>?;
    return OrderDetailModel(
      id: (j['id'] as String?) ?? '',
      orderNumber: (j['orderNumber'] as String?) ?? '',
      status: (j['status'] as String?) ?? '',
      fulfillmentType: (j['fulfillmentType'] as String?) ?? 'HOME_DELIVERY',
      paymentMethod: (j['paymentMethod'] as String?) ?? 'COD',
      paymentStatus: (j['paymentStatus'] as String?) ?? 'PENDING',
      paymentProvider: j['paymentProvider'] as String?,
      reservationExpiresAt: j['reservationExpiresAt'] as String?,
      paidAt: j['paidAt'] as String?,
      installmentPlan: rawPlan == null
          ? null
          : OrderInstallmentSnapshotModel.fromJson(rawPlan),
      activePaymentSession: rawSession == null
          ? null
          : PaymentSessionModel.fromJson(rawSession),
      subtotal: (j['subtotal'] as num?) ?? 0,
      discountTotal: (j['discountTotal'] as num?) ?? 0,
      shippingFee: (j['shippingFee'] as num?) ?? 0,
      grandTotal: (j['grandTotal'] as num?) ?? 0,
      estimatedDeliveryText: j['estimatedDeliveryText'] as String?,
      recipientName: j['recipientName'] as String?,
      recipientPhone: j['recipientPhone'] as String?,
      shippingSummary: summary.isEmpty ? null : summary,
      pickupBranchName: j['pickupBranchName'] as String?,
      pickupBranchAddress: j['pickupBranchAddress'] as String?,
      cancellable: j['cancellable'] as bool? ?? false,
      items: ((j['items'] as List<dynamic>?) ?? const []).whereType<Map<String, dynamic>>().toList(),
      history: ((j['history'] as List<dynamic>?) ?? const []).whereType<Map<String, dynamic>>().toList(),
    );
  }
}

extension ZyntroCommerceApi on ZyntroApiClient {
  Future<Map<String, dynamic>> _sendCartRequest(
    AppState appState,
    String method,
    String path, {
    Map<String, dynamic>? body,
  }) {
    return appState.session != null
        ? runWithRefresh(
            appState,
            (t) => sendCommerceRequest(method, path, body: body, token: t),
          )
        : sendCommerceRequest(
            method,
            path,
            body: body,
            extraHeaders: {'X-Guest-Cart-Token': appState.guestCartToken},
          );
  }

  String _cartZoneQuery(AppState appState, {String? zoneIdOverride}) {
    final locale = Uri.encodeQueryComponent(appState.locale.languageCode);
    final zoneId = zoneIdOverride ?? appState.deliveryZone?.zoneId;
    if (zoneId != null && zoneId.isNotEmpty) {
      return 'locale=$locale&zoneId=${Uri.encodeQueryComponent(zoneId)}';
    }
    return 'locale=$locale';
  }

  Future<CartPayloadModel> fetchCart(
    AppState appState, {
    String? zoneId,
    String? pickupBranchId,
    String fulfillmentType = 'HOME_DELIVERY',
  }) async {
    final locale = appState.locale.languageCode;
    final qs = <String>[
      'locale=${Uri.encodeQueryComponent(locale)}',
      'fulfillmentType=$fulfillmentType',
      if (zoneId != null && zoneId.isNotEmpty) 'zoneId=${Uri.encodeQueryComponent(zoneId)}',
      if (pickupBranchId != null && pickupBranchId.isNotEmpty)
        'pickupBranchId=${Uri.encodeQueryComponent(pickupBranchId)}',
    ].join('&');
    final res = await _sendCartRequest(appState, 'GET', '/api/v1/cart?$qs');
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    return payload;
  }

  Future<CartPayloadModel> addCartItem(AppState appState, String sku, {int quantity = 1}) async {
    final path = '/api/v1/cart/items?${_cartZoneQuery(appState)}';
    final res = await _sendCartRequest(appState, 'POST', path, body: {'sku': sku, 'quantity': quantity});
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<CartPayloadModel> updateCartItem(AppState appState, String sku, int quantity) async {
    final path = '/api/v1/cart/items/${Uri.encodeComponent(sku)}?${_cartZoneQuery(appState)}';
    final res = await _sendCartRequest(appState, 'PATCH', path, body: {'quantity': quantity});
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<CartPayloadModel> removeCartItem(AppState appState, String sku) async {
    final path = '/api/v1/cart/items/${Uri.encodeComponent(sku)}?${_cartZoneQuery(appState)}';
    final res = await _sendCartRequest(appState, 'DELETE', path);
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<CartPayloadModel> applyCartCoupon(AppState appState, String code) async {
    final path = '/api/v1/cart/coupon?${_cartZoneQuery(appState)}';
    final res = await _sendCartRequest(appState, 'POST', path, body: {'code': code});
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<CartPayloadModel> removeCartCoupon(AppState appState) async {
    final path = '/api/v1/cart/coupon?${_cartZoneQuery(appState)}';
    final res = await _sendCartRequest(appState, 'DELETE', path);
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<void> mergeGuestCart(AppState appState) async {
    if (appState.session == null) return;
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/cart/merge?locale=$locale',
        token: t,
        extraHeaders: {'X-Guest-Cart-Token': appState.guestCartToken},
      ),
    );
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
  }

  Future<List<WishlistItemModel>> fetchWishlist(AppState appState) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('GET', '/api/v1/wishlist?locale=$locale', token: t),
    );
    final raw = res['data'] as List<dynamic>? ?? const [];
    final items = raw.whereType<Map<String, dynamic>>().map(WishlistItemModel.fromJson).toList();
    appState.setWishlistProductIds(items.map((e) => e.productId));
    return items;
  }

  Future<void> addWishlistItem(AppState appState, String productId, {String? sku}) async {
    final locale = appState.locale.languageCode;
    await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/wishlist/${Uri.encodeComponent(productId)}?locale=$locale',
        body: {'sku': sku},
        token: t,
      ),
    );
    final next = Set<String>.from(appState.wishlistProductIds)..add(productId);
    appState.setWishlistProductIds(next);
  }

  Future<void> removeWishlistItem(AppState appState, String productId) async {
    await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('DELETE', '/api/v1/wishlist/${Uri.encodeComponent(productId)}', token: t),
    );
    final next = Set<String>.from(appState.wishlistProductIds)..remove(productId);
    appState.setWishlistProductIds(next);
  }

  Future<CartPayloadModel> moveWishlistToCart(AppState appState, String productId) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/wishlist/${Uri.encodeComponent(productId)}/move-to-cart?locale=$locale',
        token: t,
      ),
    );
    final next = Set<String>.from(appState.wishlistProductIds)..remove(productId);
    appState.setWishlistProductIds(next);
    final payload = CartPayloadModel.fromJson(res['data'] as Map<String, dynamic>);
    appState.setCartCount(payload.totalQuantity);
    appState.bumpCartRevision();
    return payload;
  }

  Future<List<DeliveryBranchModel>> fetchDeliveryBranches({String locale = 'en'}) async {
    final res = await sendCommerceRequest('GET', '/api/v1/delivery/branches?locale=$locale');
    final raw = res['data'] as List<dynamic>? ?? const [];
    return raw.whereType<Map<String, dynamic>>().map(DeliveryBranchModel.fromJson).toList();
  }

  Future<UserAddressModel> createAddress(AppState appState, Map<String, dynamic> body) async {
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('POST', '/api/v1/users/me/addresses', body: body, token: t),
    );
    return UserAddressModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<void> deleteAddress(AppState appState, String id) async {
    await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('DELETE', '/api/v1/users/me/addresses/${Uri.encodeComponent(id)}', token: t),
    );
  }

  Future<void> setDefaultAddress(AppState appState, String id) async {
    await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('PATCH', '/api/v1/users/me/addresses/${Uri.encodeComponent(id)}/default', token: t),
    );
  }

  Future<OrderDetailModel> checkoutOrder(
    AppState appState, {
    required String idempotencyKey,
    required String fulfillmentType,
    String? addressId,
    String? pickupBranchId,
    String paymentMethod = 'COD',
    String? installmentPlanCode,
    String? couponCode,
    required num expectedGrandTotal,
    String? notes,
    String clientPlatform = 'MOBILE',
  }) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/orders/checkout?locale=$locale',
        body: {
          'fulfillmentType': fulfillmentType,
          'addressId': addressId,
          'pickupBranchId': pickupBranchId,
          'paymentMethod': paymentMethod,
          'installmentPlanCode': ?installmentPlanCode,
          'couponCode': couponCode,
          'expectedGrandTotal': expectedGrandTotal,
          'notes': notes,
          'clientPlatform': clientPlatform,
        },
        token: t,
        extraHeaders: {'Idempotency-Key': idempotencyKey},
      ),
    );
    appState.setCartCount(0);
    appState.bumpCartRevision();
    return OrderDetailModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<OrderDetailModel> checkoutCod(
    AppState appState, {
    required String idempotencyKey,
    required String fulfillmentType,
    String? addressId,
    String? pickupBranchId,
    String? couponCode,
    required num expectedGrandTotal,
    String? notes,
  }) {
    return checkoutOrder(
      appState,
      idempotencyKey: idempotencyKey,
      fulfillmentType: fulfillmentType,
      addressId: addressId,
      pickupBranchId: pickupBranchId,
      paymentMethod: 'COD',
      couponCode: couponCode,
      expectedGrandTotal: expectedGrandTotal,
      notes: notes,
    );
  }

  Future<List<OrderSummaryModel>> fetchMyOrders(AppState appState) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('GET', '/api/v1/orders?page=0&size=20&locale=$locale', token: t),
    );
    final data = res['data'] as Map<String, dynamic>;
    final raw = data['items'] as List<dynamic>? ?? const [];
    return raw.whereType<Map<String, dynamic>>().map(OrderSummaryModel.fromJson).toList();
  }

  Future<OrderDetailModel> fetchMyOrder(AppState appState, String id) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest('GET', '/api/v1/orders/${Uri.encodeComponent(id)}?locale=$locale', token: t),
    );
    return OrderDetailModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<OrderDetailModel> cancelMyOrder(AppState appState, String id, {String? reason}) async {
    final locale = appState.locale.languageCode;
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/orders/${Uri.encodeComponent(id)}/cancel?locale=$locale',
        body: {'reason': reason},
        token: t,
      ),
    );
    return OrderDetailModel.fromJson(res['data'] as Map<String, dynamic>);
  }
}
