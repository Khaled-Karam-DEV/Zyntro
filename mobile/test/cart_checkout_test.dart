import 'dart:convert';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/network/zyntro_commerce_api.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';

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
}
