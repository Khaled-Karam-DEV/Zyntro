import '../state/app_state.dart';
import 'zyntro_api_client.dart';
import 'zyntro_commerce_api.dart';

String formatEgpDecimal(num amount) {
  final fixed = amount.toStringAsFixed(2);
  final parts = fixed.split('.');
  final intPart = parts[0];
  final decPart = parts[1];
  final neg = intPart.startsWith('-');
  final digits = neg ? intPart.substring(1) : intPart;
  final buf = StringBuffer();
  for (var i = 0; i < digits.length; i++) {
    if (i > 0 && (digits.length - i) % 3 == 0) {
      buf.write(',');
    }
    buf.write(digits[i]);
  }
  final formatted = '${buf.toString()}.$decPart';
  return neg ? '-$formatted' : formatted;
}

class InstallmentPlanModel {
  const InstallmentPlanModel({
    required this.planCode,
    required this.providerCode,
    required this.providerName,
    required this.providerType,
    required this.tenureMonths,
    required this.zeroInterest,
    required this.featured,
    required this.annualInterestRate,
    required this.adminFeePct,
    required this.downPaymentPct,
    required this.downPayment,
    required this.financedPrincipal,
    required this.adminFee,
    required this.interestTotal,
    required this.monthlyAmount,
    required this.totalPayable,
    required this.minAmount,
    required this.maxAmount,
  });

  final String planCode;
  final String providerCode;
  final String providerName;
  final String providerType;
  final int tenureMonths;
  final bool zeroInterest;
  final bool featured;
  final num annualInterestRate;
  final num adminFeePct;
  final num downPaymentPct;
  final num downPayment;
  final num financedPrincipal;
  final num adminFee;
  final num interestTotal;
  final num monthlyAmount;
  final num totalPayable;
  final num minAmount;
  final num maxAmount;

  factory InstallmentPlanModel.fromJson(Map<String, dynamic> j) =>
      InstallmentPlanModel(
        planCode: (j['planCode'] as String?) ?? '',
        providerCode: (j['providerCode'] as String?) ?? '',
        providerName: (j['providerName'] as String?) ?? '',
        providerType: (j['providerType'] as String?) ?? 'BANK',
        tenureMonths: (j['tenureMonths'] as num?)?.toInt() ?? 0,
        zeroInterest: j['zeroInterest'] as bool? ?? false,
        featured: j['featured'] as bool? ?? false,
        annualInterestRate: (j['annualInterestRate'] as num?) ?? 0,
        adminFeePct: (j['adminFeePct'] as num?) ?? 0,
        downPaymentPct: (j['downPaymentPct'] as num?) ?? 0,
        downPayment: (j['downPayment'] as num?) ?? 0,
        financedPrincipal: (j['financedPrincipal'] as num?) ?? 0,
        adminFee: (j['adminFee'] as num?) ?? 0,
        interestTotal: (j['interestTotal'] as num?) ?? 0,
        monthlyAmount: (j['monthlyAmount'] as num?) ?? 0,
        totalPayable: (j['totalPayable'] as num?) ?? 0,
        minAmount: (j['minAmount'] as num?) ?? 0,
        maxAmount: (j['maxAmount'] as num?) ?? 0,
      );
}

class InstallmentCalculationModel {
  const InstallmentCalculationModel({
    required this.principalAmount,
    required this.currency,
    required this.eligible,
    this.lowestMonthlyAmount,
    this.lowestZeroInterestMonthlyAmount,
    this.maxZeroInterestMonths,
    required this.availableTenures,
    required this.plans,
  });

  final num principalAmount;
  final String currency;
  final bool eligible;
  final num? lowestMonthlyAmount;
  final num? lowestZeroInterestMonthlyAmount;
  final int? maxZeroInterestMonths;
  final List<int> availableTenures;
  final List<InstallmentPlanModel> plans;

  factory InstallmentCalculationModel.fromJson(Map<String, dynamic> j) {
    final rawTenures = j['availableTenures'] as List<dynamic>? ?? const [];
    final rawPlans = j['plans'] as List<dynamic>? ?? const [];
    return InstallmentCalculationModel(
      principalAmount: (j['principalAmount'] as num?) ?? 0,
      currency: (j['currency'] as String?) ?? 'EGP',
      eligible: j['eligible'] as bool? ?? false,
      lowestMonthlyAmount: j['lowestMonthlyAmount'] as num?,
      lowestZeroInterestMonthlyAmount:
          j['lowestZeroInterestMonthlyAmount'] as num?,
      maxZeroInterestMonths: (j['maxZeroInterestMonths'] as num?)?.toInt(),
      availableTenures: rawTenures.whereType<num>().map((e) => e.toInt()).toList(),
      plans: rawPlans
          .whereType<Map<String, dynamic>>()
          .map(InstallmentPlanModel.fromJson)
          .toList(),
    );
  }
}

class SellerOfferModel {
  const SellerOfferModel({
    required this.id,
    required this.offerSku,
    required this.baseSku,
    required this.sellerCode,
    required this.sellerName,
    required this.sellerRating,
    required this.sellerReviewCount,
    required this.price,
    required this.availableQty,
    required this.inStock,
    required this.warrantyMonths,
    required this.fulfilledByZyntro,
  });

  final String id;
  final String offerSku;
  final String baseSku;
  final String sellerCode;
  final String sellerName;
  final num sellerRating;
  final int sellerReviewCount;
  final num price;
  final int availableQty;
  final bool inStock;
  final int warrantyMonths;
  final bool fulfilledByZyntro;

  factory SellerOfferModel.fromJson(Map<String, dynamic> j) => SellerOfferModel(
        id: (j['id'] as String?) ?? '',
        offerSku: (j['offerSku'] as String?) ?? '',
        baseSku: (j['baseSku'] as String?) ?? '',
        sellerCode: (j['sellerCode'] as String?) ?? '',
        sellerName: (j['sellerName'] as String?) ?? '',
        sellerRating: (j['sellerRating'] as num?) ?? 0,
        sellerReviewCount: (j['sellerReviewCount'] as num?)?.toInt() ?? 0,
        price: (j['price'] as num?) ?? 0,
        availableQty: (j['availableQty'] as num?)?.toInt() ?? 0,
        inStock: j['inStock'] as bool? ?? false,
        warrantyMonths: (j['warrantyMonths'] as num?)?.toInt() ?? 0,
        fulfilledByZyntro: j['fulfilledByZyntro'] as bool? ?? true,
      );
}

class ProductSellerOffersModel {
  const ProductSellerOffersModel({
    required this.productId,
    required this.productSlug,
    required this.baseSku,
    required this.currency,
    required this.offerCount,
    this.lowestOfferPrice,
    required this.offers,
  });

  final String productId;
  final String productSlug;
  final String baseSku;
  final String currency;
  final int offerCount;
  final num? lowestOfferPrice;
  final List<SellerOfferModel> offers;

  factory ProductSellerOffersModel.fromJson(Map<String, dynamic> j) {
    final rawOffers = j['offers'] as List<dynamic>? ?? const [];
    return ProductSellerOffersModel(
      productId: (j['productId'] as String?) ?? '',
      productSlug: (j['productSlug'] as String?) ?? '',
      baseSku: (j['baseSku'] as String?) ?? '',
      currency: (j['currency'] as String?) ?? 'EGP',
      offerCount: (j['offerCount'] as num?)?.toInt() ?? 0,
      lowestOfferPrice: j['lowestOfferPrice'] as num?,
      offers: rawOffers
          .whereType<Map<String, dynamic>>()
          .map(SellerOfferModel.fromJson)
          .toList(),
    );
  }
}

class OrderInstallmentSnapshotModel {
  const OrderInstallmentSnapshotModel({
    required this.planCode,
    required this.providerCode,
    required this.providerName,
    required this.providerType,
    required this.tenureMonths,
    required this.annualInterestRate,
    required this.downPayment,
    required this.adminFee,
    required this.interestTotal,
    required this.monthlyAmount,
    required this.totalPayable,
  });

  final String planCode;
  final String providerCode;
  final String providerName;
  final String providerType;
  final int tenureMonths;
  final num annualInterestRate;
  final num downPayment;
  final num adminFee;
  final num interestTotal;
  final num monthlyAmount;
  final num totalPayable;

  factory OrderInstallmentSnapshotModel.fromJson(Map<String, dynamic> j) =>
      OrderInstallmentSnapshotModel(
        planCode: (j['planCode'] as String?) ?? '',
        providerCode: (j['providerCode'] as String?) ?? '',
        providerName: (j['providerName'] as String?) ?? '',
        providerType: (j['providerType'] as String?) ?? 'BANK',
        tenureMonths: (j['tenureMonths'] as num?)?.toInt() ?? 0,
        annualInterestRate: (j['annualInterestRate'] as num?) ?? 0,
        downPayment: (j['downPayment'] as num?) ?? 0,
        adminFee: (j['adminFee'] as num?) ?? 0,
        interestTotal: (j['interestTotal'] as num?) ?? 0,
        monthlyAmount: (j['monthlyAmount'] as num?) ?? 0,
        totalPayable: (j['totalPayable'] as num?) ?? 0,
      );
}

class PaymentSessionModel {
  const PaymentSessionModel({
    required this.transactionId,
    required this.provider,
    required this.sessionId,
    required this.checkoutUrl,
    required this.amount,
    required this.currency,
    required this.status,
    required this.expiresAt,
  });

  final String transactionId;
  final String provider;
  final String sessionId;
  final String checkoutUrl;
  final num amount;
  final String currency;
  final String status;
  final String expiresAt;

  factory PaymentSessionModel.fromJson(Map<String, dynamic> j) =>
      PaymentSessionModel(
        transactionId: (j['transactionId'] as String?) ?? '',
        provider: (j['provider'] as String?) ?? 'SANDBOX',
        sessionId: (j['sessionId'] as String?) ?? '',
        checkoutUrl: (j['checkoutUrl'] as String?) ?? '',
        amount: (j['amount'] as num?) ?? 0,
        currency: (j['currency'] as String?) ?? 'EGP',
        status: (j['status'] as String?) ?? 'INITIATED',
        expiresAt: (j['expiresAt'] as String?) ?? '',
      );
}

class OrderPaymentStatusModel {
  const OrderPaymentStatusModel({
    required this.orderId,
    required this.orderNumber,
    required this.orderStatus,
    required this.paymentMethod,
    required this.paymentStatus,
    this.paymentProvider,
    required this.grandTotal,
    required this.currency,
    this.reservationExpiresAt,
    this.paidAt,
    required this.canRetryPayment,
    this.latestFailureMessage,
    this.installmentPlan,
  });

  final String orderId;
  final String orderNumber;
  final String orderStatus;
  final String paymentMethod;
  final String paymentStatus;
  final String? paymentProvider;
  final num grandTotal;
  final String currency;
  final String? reservationExpiresAt;
  final String? paidAt;
  final bool canRetryPayment;
  final String? latestFailureMessage;
  final OrderInstallmentSnapshotModel? installmentPlan;

  factory OrderPaymentStatusModel.fromJson(Map<String, dynamic> j) {
    final rawPlan = j['installmentPlan'] as Map<String, dynamic>?;
    return OrderPaymentStatusModel(
      orderId: (j['orderId'] as String?) ?? '',
      orderNumber: (j['orderNumber'] as String?) ?? '',
      orderStatus: (j['orderStatus'] as String?) ?? '',
      paymentMethod: (j['paymentMethod'] as String?) ?? 'CARD',
      paymentStatus: (j['paymentStatus'] as String?) ?? 'PENDING',
      paymentProvider: j['paymentProvider'] as String?,
      grandTotal: (j['grandTotal'] as num?) ?? 0,
      currency: (j['currency'] as String?) ?? 'EGP',
      reservationExpiresAt: j['reservationExpiresAt'] as String?,
      paidAt: j['paidAt'] as String?,
      canRetryPayment: j['canRetryPayment'] as bool? ?? false,
      latestFailureMessage: j['latestFailureMessage'] as String?,
      installmentPlan: rawPlan == null
          ? null
          : OrderInstallmentSnapshotModel.fromJson(rawPlan),
    );
  }
}

class SandboxSessionDetailModel {
  const SandboxSessionDetailModel({
    required this.sessionId,
    required this.orderId,
    required this.orderNumber,
    required this.paymentMethod,
    this.installmentProviderName,
    this.tenureMonths,
    this.monthlyAmount,
    required this.amount,
    required this.currency,
    required this.status,
    required this.expiresAt,
    required this.returnUrl,
  });

  final String sessionId;
  final String orderId;
  final String orderNumber;
  final String paymentMethod;
  final String? installmentProviderName;
  final int? tenureMonths;
  final num? monthlyAmount;
  final num amount;
  final String currency;
  final String status;
  final String expiresAt;
  final String returnUrl;

  factory SandboxSessionDetailModel.fromJson(Map<String, dynamic> j) =>
      SandboxSessionDetailModel(
        sessionId: (j['sessionId'] as String?) ?? '',
        orderId: (j['orderId'] as String?) ?? '',
        orderNumber: (j['orderNumber'] as String?) ?? '',
        paymentMethod: (j['paymentMethod'] as String?) ?? 'CARD',
        installmentProviderName: j['installmentProviderName'] as String?,
        tenureMonths: (j['tenureMonths'] as num?)?.toInt(),
        monthlyAmount: j['monthlyAmount'] as num?,
        amount: (j['amount'] as num?) ?? 0,
        currency: (j['currency'] as String?) ?? 'EGP',
        status: (j['status'] as String?) ?? 'INITIATED',
        expiresAt: (j['expiresAt'] as String?) ?? '',
        returnUrl: (j['returnUrl'] as String?) ?? '',
      );
}

class SandboxCompleteResponseModel {
  const SandboxCompleteResponseModel({
    required this.sessionId,
    required this.orderId,
    required this.transactionStatus,
    required this.orderStatus,
    required this.paymentStatus,
    required this.returnUrl,
  });

  final String sessionId;
  final String orderId;
  final String transactionStatus;
  final String orderStatus;
  final String paymentStatus;
  final String returnUrl;

  factory SandboxCompleteResponseModel.fromJson(Map<String, dynamic> j) =>
      SandboxCompleteResponseModel(
        sessionId: (j['sessionId'] as String?) ?? '',
        orderId: (j['orderId'] as String?) ?? '',
        transactionStatus: (j['transactionStatus'] as String?) ?? '',
        orderStatus: (j['orderStatus'] as String?) ?? '',
        paymentStatus: (j['paymentStatus'] as String?) ?? '',
        returnUrl: (j['returnUrl'] as String?) ?? '',
      );
}

extension ZyntroPaymentApi on ZyntroApiClient {
  Future<InstallmentCalculationModel> getProductInstallments({
    required String productSlug,
    String? sku,
    String locale = 'en',
  }) async {
    final qs = <String>[
      'locale=${Uri.encodeQueryComponent(locale)}',
      if (sku != null && sku.isNotEmpty) 'sku=${Uri.encodeQueryComponent(sku)}',
    ].join('&');
    final res = await sendCommerceRequest(
      'GET',
      '/api/v1/products/${Uri.encodeComponent(productSlug)}/installments?$qs',
    );
    return InstallmentCalculationModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }

  Future<InstallmentCalculationModel> calculateInstallments({
    required num amount,
    String locale = 'en',
  }) async {
    final qs =
        'amount=${amount.toStringAsFixed(2)}&locale=${Uri.encodeQueryComponent(locale)}';
    final res = await sendCommerceRequest(
      'GET',
      '/api/v1/payments/installments/calculate?$qs',
    );
    return InstallmentCalculationModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }

  Future<ProductSellerOffersModel> getProductOffers({
    required String productSlug,
    String? sku,
    String locale = 'en',
  }) async {
    final qs = <String>[
      'locale=${Uri.encodeQueryComponent(locale)}',
      if (sku != null && sku.isNotEmpty) 'sku=${Uri.encodeQueryComponent(sku)}',
    ].join('&');
    final res = await sendCommerceRequest(
      'GET',
      '/api/v1/products/${Uri.encodeComponent(productSlug)}/offers?$qs',
    );
    return ProductSellerOffersModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }

  Future<OrderDetailModel> payOrder(
    AppState appState,
    String orderId, {
    String clientPlatform = 'MOBILE',
  }) async {
    final locale = Uri.encodeQueryComponent(appState.locale.languageCode);
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/orders/${Uri.encodeComponent(orderId)}/pay?locale=$locale',
        body: {'clientPlatform': clientPlatform},
        token: t,
      ),
    );
    return OrderDetailModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<OrderPaymentStatusModel> getOrderPaymentStatus(
    AppState appState,
    String orderId,
  ) async {
    final locale = Uri.encodeQueryComponent(appState.locale.languageCode);
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'GET',
        '/api/v1/orders/${Uri.encodeComponent(orderId)}/payment-status?locale=$locale',
        token: t,
      ),
    );
    return OrderPaymentStatusModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }

  Future<SandboxSessionDetailModel> getSandboxSession(
    AppState appState,
    String sessionId,
  ) async {
    final locale = Uri.encodeQueryComponent(appState.locale.languageCode);
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'GET',
        '/api/v1/payments/sandbox/sessions/${Uri.encodeComponent(sessionId)}?locale=$locale',
        token: t,
      ),
    );
    return SandboxSessionDetailModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }

  Future<SandboxCompleteResponseModel> completeSandboxSession(
    AppState appState,
    String sessionId, {
    required String outcome,
    String? failureReason,
  }) async {
    final res = await runWithRefresh(
      appState,
      (t) => sendCommerceRequest(
        'POST',
        '/api/v1/payments/sandbox/sessions/${Uri.encodeComponent(sessionId)}/complete',
        body: {
          'outcome': outcome,
          'failureReason': failureReason,
        },
        token: t,
      ),
    );
    return SandboxCompleteResponseModel.fromJson(
      res['data'] as Map<String, dynamic>,
    );
  }
}
