import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/network/zyntro_commerce_api.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/data/mock_catalog.dart';
import 'package:zyntro_mobile/features/cart/cart_action_helper.dart';
import 'package:zyntro_mobile/features/cart/cart_screen.dart';

void main() {
  test('guest cart adds item with X-Guest-Cart-Token and updates AppState cartCount', () async {
    String? seenGuestHeader;
    final mockClient = MockClient((req) async {
      seenGuestHeader = req.headers['X-Guest-Cart-Token'];
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'items': [
              {
                'productId': '11111111-1111-1111-1111-111111111111',
                'productSlug': 'iphone-16',
                'sku': 'IPH16-256',
                'title': 'iPhone 16 — 256 GB',
                'variantLabel': '256 GB',
                'imageUrl': null,
                'brandName': 'Apple',
                'unitPrice': 45000,
                'quantity': 2,
                'availableQty': 5,
                'lineTotal': 90000,
                'inStock': true,
                'available': true,
                'heavyAppliance': false,
              }
            ],
            'totalQuantity': 2,
            'subtotal': 90000,
            'couponCode': 'WELCOME10',
            'couponDescription': '10% off',
            'discountTotal': 2000,
            'shippingFee': 0,
            'freeShipping': true,
            'grandTotal': 88000,
            'hasHeavyAppliance': false,
            'deliveryAvailable': true,
            'warnings': []
          },
          'timestamp': '2026-12-19T20:00:00Z'
        }),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState();
    try {
      final cart = await api.addCartItem(appState, 'IPH16-256', quantity: 2);
      expect(seenGuestHeader, isNotNull);
      expect(seenGuestHeader!.length, 36);
      expect(cart.totalQuantity, 2);
      expect(cart.grandTotal, 88000);
      expect(cart.couponCode, 'WELCOME10');
      expect(appState.cartCount, 2);
    } finally {
      api.close();
      appState.dispose();
    }
  });

  test('checkoutCod sends Idempotency-Key header and clears cart count', () async {
    String? seenIdempotencyKey;
    final mockClient = MockClient((req) async {
      seenIdempotencyKey = req.headers['Idempotency-Key'];
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'id': '22222222-2222-2222-2222-222222222222',
            'orderNumber': 'ZYN-2026-123456',
            'status': 'PENDING_CONFIRMATION',
            'fulfillmentType': 'STORE_PICKUP',
            'subtotal': 45000,
            'discountTotal': 0,
            'shippingFee': 0,
            'grandTotal': 45000,
            'cancellable': true,
            'items': [],
            'history': []
          },
          'timestamp': '2026-12-19T20:00:00Z'
        }),
        201,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState()
      ..setCartCount(1)
      ..setSession(const UserSession(
        accessToken: 'tok-1',
        fullName: 'Ali',
        email: 'ali@zyntro.local',
        emailVerified: true,
        phoneVerified: true,
      ));
    try {
      final order = await api.checkoutCod(
        appState,
        idempotencyKey: 'idem-mob-1',
        fulfillmentType: 'STORE_PICKUP',
        pickupBranchId: '33333333-3333-3333-3333-333333333333',
        expectedGrandTotal: 45000,
      );
      expect(seenIdempotencyKey, 'idem-mob-1');
      expect(order.orderNumber, 'ZYN-2026-123456');
      expect(appState.cartCount, 0);
    } finally {
      api.close();
      appState.dispose();
    }
  });

  testWidgets('handleAddProductToCart resolves AirPods 4 ANC SKU and refreshes mounted CartScreen', (tester) async {
    var cartHasAirpods = false;
    final mockClient = MockClient((req) async {
      if (req.method == 'GET' && req.url.path == '/api/v1/products/apple-airpods-4-anc') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'id': 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
              'slug': 'apple-airpods-4-anc',
              'name': 'Apple AirPods 4 with Active Noise Cancellation',
              'brand': {'id': 'b1', 'slug': 'apple', 'name': 'Apple'},
              'breadcrumbs': [],
              'gallery': [],
              'variants': [
                {
                  'id': 'v1',
                  'sku': 'MXP93-STD',
                  'options': [],
                  'price': 9999,
                  'stockQuantity': 15,
                  'inStock': true,
                  'defaultVariant': true,
                  'imageKeys': []
                }
              ],
              'specGroups': [],
              'keyFeatures': [],
              'ratingSummary': {'averageRating': 4.8, 'reviewCount': 0, 'verifiedCount': 0, 'distribution': {}}
            },
            'timestamp': '2026-12-19T20:00:00Z'
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      if (req.method == 'POST' && req.url.path == '/api/v1/cart/items') {
        final decoded = jsonDecode(req.body) as Map<String, dynamic>;
        expect(decoded['sku'], 'MXP93-STD');
        cartHasAirpods = true;
      }
      if (req.url.path.startsWith('/api/v1/cart')) {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'items': cartHasAirpods
                  ? [
                      {
                        'productId': 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
                        'productSlug': 'apple-airpods-4-anc',
                        'sku': 'MXP93-STD',
                        'title': 'Apple AirPods 4 with Active Noise Cancellation',
                        'brandName': 'Apple',
                        'unitPrice': 9999,
                        'quantity': 1,
                        'availableQty': 15,
                        'lineTotal': 9999,
                        'inStock': true,
                        'available': true,
                        'heavyAppliance': false,
                      }
                    ]
                  : [],
              'totalQuantity': cartHasAirpods ? 1 : 0,
              'subtotal': cartHasAirpods ? 9999 : 0,
              'discountTotal': 0,
              'shippingFee': 0,
              'freeShipping': false,
              'grandTotal': cartHasAirpods ? 9999 : 0,
              'hasHeavyAppliance': false,
              'deliveryAvailable': true,
              'warnings': []
            },
            'timestamp': '2026-12-19T20:00:00Z'
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      return http.Response('{"success":false}', 404, headers: {'content-type': 'application/json; charset=utf-8'});
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    final appState = AppState();
    const airpods = ProductModel(
      id: 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
      slug: 'apple-airpods-4-anc',
      titleEn: 'Apple AirPods 4 with Active Noise Cancellation',
      titleAr: 'ابل ايربودز 4',
      brand: 'Apple',
      specChip: 'ANC',
      priceEgp: 9999,
      monthlyInstallmentEgp: 833,
      rating: 4.8,
      kind: HardwareKind.audio,
    );

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: CartScreen(appState: appState, apiClient: api),
          floatingActionButton: Builder(
            builder: (ctx) => FloatingActionButton(
              onPressed: () => handleAddProductToCart(ctx, appState: appState, api: api, product: airpods),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Your cart is empty'), findsOneWidget);

    await tester.tap(find.byType(FloatingActionButton));
    await tester.pumpAndSettle();

    expect(appState.cartCount, 1);
    expect(appState.cartRevision, 1);
    expect(find.text('Apple AirPods 4 with Active Noise Cancellation'), findsOneWidget);
    expect(find.text('SKU: MXP93-STD'), findsOneWidget);

    api.close();
    appState.dispose();
  });
}
