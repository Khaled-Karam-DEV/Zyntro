import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/network/zyntro_commerce_api.dart';
import 'package:zyntro_mobile/core/network/zyntro_payment_api.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/features/payment/installment_calculator_sheet.dart';
import 'package:zyntro_mobile/features/payment/payment_result_screen.dart';
import 'package:zyntro_mobile/features/payment/seller_offers_section.dart';

Map<String, dynamic> _sampleInstallmentJson() => {
      'principalAmount': 45999.00,
      'currency': 'EGP',
      'eligible': true,
      'lowestMonthlyAmount': 1597.19,
      'lowestZeroInterestMonthlyAmount': 1916.63,
      'maxZeroInterestMonths': 24,
      'availableTenures': [6, 12, 24],
      'plans': [
        {
          'planCode': 'VALU_12M_ZERO',
          'providerCode': 'VALU',
          'providerName': 'valU',
          'providerType': 'BNPL',
          'tenureMonths': 12,
          'zeroInterest': true,
          'featured': true,
          'annualInterestRate': 0.0,
          'adminFeePct': 0.0,
          'downPaymentPct': 0.0,
          'downPayment': 0.0,
          'financedPrincipal': 45999.0,
          'adminFee': 0.0,
          'interestTotal': 0.0,
          'monthlyAmount': 3833.25,
          'totalPayable': 45999.0,
          'minAmount': 1000.0,
          'maxAmount': 250000.0,
        },
        {
          'planCode': 'CONTACT_24M_STD',
          'providerCode': 'CONTACT',
          'providerName': 'Contact',
          'providerType': 'BNPL',
          'tenureMonths': 24,
          'zeroInterest': false,
          'featured': false,
          'annualInterestRate': 18.0,
          'adminFeePct': 2.0,
          'downPaymentPct': 0.0,
          'downPayment': 0.0,
          'financedPrincipal': 45999.0,
          'adminFee': 919.98,
          'interestTotal': 16559.64,
          'monthlyAmount': 2644.94,
          'totalPayable': 63478.62,
          'minAmount': 1000.0,
          'maxAmount': 250000.0,
        },
      ],
    };

void main() {
  test('getProductInstallments parses locked DTO fields accurately', () async {
    final mockClient = MockClient((req) async {
      expect(req.url.path, '/api/v1/products/samsung-s26/installments');
      expect(req.url.queryParameters['sku'], 'SAM-S26U-512-BLK');
      return http.Response(
        jsonEncode({
          'success': true,
          'data': _sampleInstallmentJson(),
          'timestamp': '2026-12-20T01:00:00Z',
        }),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    try {
      final calc = await api.getProductInstallments(
        productSlug: 'samsung-s26',
        sku: 'SAM-S26U-512-BLK',
      );
      expect(calc.eligible, isTrue);
      expect(calc.lowestMonthlyAmount, 1597.19);
      expect(calc.maxZeroInterestMonths, 24);
      expect(calc.plans.length, 2);
      expect(calc.plans.first.planCode, 'VALU_12M_ZERO');
      expect(calc.plans.first.monthlyAmount, 3833.25);
    } finally {
      api.close();
    }
  });

  testWidgets('InstallmentCalculatorSheet filters by tenure and 0% interest', (tester) async {
    final appState = AppState();
    final calc = InstallmentCalculationModel.fromJson(_sampleInstallmentJson());

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: InstallmentCalculatorSheet(
            appState: appState,
            calculation: calc,
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('valU'), findsOneWidget);
    expect(find.text('Contact'), findsOneWidget);

    await tester.tap(find.text('0% Interest only'));
    await tester.pumpAndSettle();
    expect(find.text('valU'), findsOneWidget);
    expect(find.text('Contact'), findsNothing);

    await tester.tap(find.text('24m'));
    await tester.pumpAndSettle();
    expect(find.text('No plans match the selected filters.'), findsOneWidget);

    appState.dispose();
  });

  testWidgets('SellerOffersSection loads offers and adds offerSku to cart', (tester) async {
    String? addedSku;
    final mockClient = MockClient((req) async {
      if (req.method == 'GET' && req.url.path.endsWith('/offers')) {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'productId': '550e8400-e29b-41d4-a716-446655440000',
              'productSlug': 'samsung-s26',
              'baseSku': 'SAM-S26U-512-BLK',
              'currency': 'EGP',
              'offerCount': 1,
              'lowestOfferPrice': 58499.0,
              'offers': [
                {
                  'id': '81000000-0000-0000-0000-000000000001',
                  'offerSku': 'SAM-S26U-512-BLK__SLR_TECHMART',
                  'baseSku': 'SAM-S26U-512-BLK',
                  'sellerCode': 'TECHMART',
                  'sellerName': 'TechMart Egypt',
                  'sellerRating': 4.8,
                  'sellerReviewCount': 342,
                  'price': 58499.0,
                  'availableQty': 6,
                  'inStock': true,
                  'warrantyMonths': 12,
                  'fulfilledByZyntro': true,
                },
              ],
            },
            'timestamp': '2026-12-20T01:00:00Z',
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      if (req.method == 'POST' && req.url.path == '/api/v1/cart/items') {
        final body = jsonDecode(req.body) as Map<String, dynamic>;
        addedSku = body['sku'] as String?;
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'items': [],
              'totalQuantity': 1,
              'subtotal': 58499,
              'discountTotal': 0,
              'shippingFee': 0,
              'freeShipping': true,
              'grandTotal': 58499,
              'hasHeavyAppliance': false,
              'deliveryAvailable': true,
              'warnings': [],
            },
            'timestamp': '2026-12-20T01:00:00Z',
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      return http.Response('{"success":false}', 404);
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState();
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SingleChildScrollView(
            child: SellerOffersSection(
              appState: appState,
              productSlug: 'samsung-s26',
              sku: 'SAM-S26U-512-BLK',
              apiClient: api,
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('TechMart Egypt'), findsOneWidget);
    expect(find.text('Fulfilled by Zyntro'), findsOneWidget);

    await tester.tap(find.text('Add to Cart'));
    await tester.pumpAndSettle();
    expect(addedSku, 'SAM-S26U-512-BLK__SLR_TECHMART');

    api.close();
    appState.dispose();
  });

  test('checkoutOrder sends paymentMethod, installmentPlanCode, and MOBILE platform', () async {
    Map<String, dynamic>? sentBody;
    final mockClient = MockClient((req) async {
      sentBody = jsonDecode(req.body) as Map<String, dynamic>;
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'id': '91000000-0000-0000-0000-000000000001',
            'orderNumber': 'ZYN-2026-482910',
            'status': 'AWAITING_PAYMENT',
            'fulfillmentType': 'HOME_DELIVERY',
            'paymentMethod': 'INSTALLMENT',
            'paymentStatus': 'PENDING',
            'paymentProvider': 'SANDBOX',
            'reservationExpiresAt': '2026-12-20T01:15:00Z',
            'subtotal': 45999,
            'discountTotal': 0,
            'shippingFee': 0,
            'grandTotal': 45999,
            'cancellable': true,
            'activePaymentSession': {
              'transactionId': '92000000-0000-0000-0000-000000000001',
              'provider': 'SANDBOX',
              'sessionId': 'sbx_sess_8f3e2a1c9d4b',
              'checkoutUrl': '/payments/sandbox/sbx_sess_8f3e2a1c9d4b',
              'amount': 45999,
              'currency': 'EGP',
              'status': 'INITIATED',
              'expiresAt': '2026-12-20T01:15:00Z',
            },
            'items': [],
            'history': [],
          },
          'timestamp': '2026-12-20T01:00:00Z',
        }),
        201,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState()
      ..setSession(const UserSession(
        accessToken: 'tok-1',
        fullName: 'Ali',
        email: 'ali@zyntro.local',
        emailVerified: true,
        phoneVerified: true,
      ));
    try {
      final order = await api.checkoutOrder(
        appState,
        idempotencyKey: 'idem-pay-1',
        fulfillmentType: 'HOME_DELIVERY',
        addressId: '71000000-0000-0000-0000-000000000001',
        paymentMethod: 'INSTALLMENT',
        installmentPlanCode: 'VALU_12M_ZERO',
        expectedGrandTotal: 45999,
      );
      expect(sentBody?['paymentMethod'], 'INSTALLMENT');
      expect(sentBody?['installmentPlanCode'], 'VALU_12M_ZERO');
      expect(sentBody?['clientPlatform'], 'MOBILE');
      expect(order.activePaymentSession?.sessionId, 'sbx_sess_8f3e2a1c9d4b');
    } finally {
      api.close();
      appState.dispose();
    }
  });

  testWidgets('PaymentResultScreen displays declined state and Retry Payment button', (tester) async {
    final mockClient = MockClient((req) async {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'orderId': '91000000-0000-0000-0000-000000000001',
            'orderNumber': 'ZYN-2026-482910',
            'orderStatus': 'AWAITING_PAYMENT',
            'paymentMethod': 'CARD',
            'paymentStatus': 'FAILED',
            'paymentProvider': 'SANDBOX',
            'grandTotal': 45999.0,
            'currency': 'EGP',
            'canRetryPayment': true,
            'latestFailureMessage': 'Simulated 3DS decline',
          },
          'timestamp': '2026-12-20T01:02:14Z',
        }),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState()
      ..setSession(const UserSession(
        accessToken: 'tok-1',
        fullName: 'Ali',
        email: 'ali@zyntro.local',
        emailVerified: true,
        phoneVerified: true,
      ));

    await tester.pumpWidget(
      MaterialApp(
        home: PaymentResultScreen(
          appState: appState,
          orderId: '91000000-0000-0000-0000-000000000001',
          apiClient: api,
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Payment Declined'), findsOneWidget);
    expect(find.text('Simulated 3DS decline'), findsOneWidget);
    expect(find.text('Retry Payment'), findsOneWidget);

    api.close();
    appState.dispose();
  });
}
