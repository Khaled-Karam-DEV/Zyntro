import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/features/delivery/delivery_options_section.dart';
import 'package:zyntro_mobile/features/delivery/location_picker_sheet.dart';

http.Response _utf8Json(Map<String, dynamic> payload, {int status = 200}) {
  return http.Response(
    jsonEncode(payload),
    status,
    headers: const {'content-type': 'application/json; charset=utf-8'},
  );
}

Map<String, dynamic> _sampleZonesEnvelope() => {
      'success': true,
      'data': {
        'defaultZoneId': '22000000-0000-4000-8000-000000000001',
        'defaultGovernorateCode': 'cairo',
        'governorates': [
          {
            'id': '11000000-0000-4000-8000-000000000001',
            'code': 'cairo',
            'name': 'Cairo',
            'region': 'GREATER_CAIRO',
            'zones': [
              {
                'id': '22000000-0000-4000-8000-000000000001',
                'governorateId': '11000000-0000-4000-8000-000000000001',
                'governorateCode': 'cairo',
                'governorateName': 'Cairo',
                'code': 'cairo-nasr-city',
                'name': 'Nasr City',
                'baseShippingFee': 49,
                'heavyApplianceSurcharge': 200,
                'freeShippingThreshold': 2500,
                'minEtaDays': 1,
                'maxEtaDays': 2,
                'heavyExtraDays': 1,
                'codSupported': true,
                'homeDeliverySupported': true,
                'heavyDeliverySupported': true,
              },
              {
                'id': '22000000-0000-4000-8000-000000000002',
                'governorateId': '11000000-0000-4000-8000-000000000001',
                'governorateCode': 'cairo',
                'governorateName': 'Cairo',
                'code': 'cairo-maadi',
                'name': 'Maadi',
                'baseShippingFee': 49,
                'heavyApplianceSurcharge': 200,
                'freeShippingThreshold': 2500,
                'minEtaDays': 1,
                'maxEtaDays': 2,
                'heavyExtraDays': 1,
                'codSupported': true,
                'homeDeliverySupported': true,
                'heavyDeliverySupported': true,
              },
            ],
          },
        ],
      },
    };

Map<String, dynamic> _sampleEstimateEnvelope() => {
      'success': true,
      'data': {
        'zone': _sampleZonesEnvelope()['data']['governorates'][0]['zones'][0],
        'productSlug': 'lg-oled-c4-65',
        'sku': 'LG-C4-65',
        'quantity': 1,
        'itemSubtotal': 92000,
        'inStock': true,
        'heavyAppliance': true,
        'deliveryAvailable': true,
        'shippingFee': 249,
        'baseShippingFee': 49,
        'heavyApplianceSurcharge': 200,
        'freeShipping': false,
        'codSupported': true,
        'estimatedWindowText': 'Wed, Dec 23 – Thu, Dec 24',
        'cutoffTimeCairo': '16:00',
        'ordersBeforeCutoff': true,
        'handlingNote': 'Scheduled two-person heavy-appliance delivery.',
        'returnPolicy': {
          'standardReturnDays': 14,
          'defectiveExchangeDays': 30,
          'headline': '14-day easy returns',
          'summary': 'Return sealed items within 14 days.',
          'faqs': [
            {
              'question': 'When can I return a sealed item?',
              'answer': 'Within 14 days of delivery in original packaging.',
            },
          ],
        },
      },
    };

Map<String, dynamic> _samplePickupEnvelope() => {
      'success': true,
      'data': {
        'productSlug': 'lg-oled-c4-65',
        'sku': 'LG-C4-65',
        'heavyAppliance': true,
        'readyStoreCount': 1,
        'totalStoreCount': 1,
        'stores': [
          {
            'id': '33000000-0000-4000-8000-000000000001',
            'code': 'cairo-citystars',
            'name': 'Zyntro Citystars Mall',
            'governorateCode': 'cairo',
            'governorateName': 'Cairo',
            'address': 'Nasr City, Cairo',
            'phone': '+20224802101',
            'workingHours': 'Daily 10 AM - 11 PM',
            'pickupStatus': 'READY_IN_2_HOURS',
            'pickupLabel': 'Ready in 2 hours',
            'pickupFee': 0,
            'heavyPickupSupported': true,
          },
        ],
      },
    };

void main() {
  test('AppState stores and notifies delivery zone selection', () {
    final state = AppState();
    var notifications = 0;
    state.addListener(() => notifications++);

    expect(state.deliveryLabel, 'Cairo · Nasr City');
    state.setDeliveryZone(
      const DeliveryZoneSelection(
        zoneId: '22000000-0000-4000-8000-000000000002',
        governorateCode: 'cairo',
        governorateName: 'Cairo',
        zoneCode: 'cairo-maadi',
        zoneName: 'Maadi',
        isExplicit: true,
      ),
    );
    expect(state.deliveryLabel, 'Cairo · Maadi');
    expect(notifications, 1);
  });

  testWidgets('DeliveryOptionsSection loads estimate and opens pickup sheet', (tester) async {
    final mockClient = MockClient((request) async {
      final path = request.url.path;
      if (path == '/api/v1/delivery/zones') {
        return _utf8Json(_sampleZonesEnvelope());
      }
      if (path == '/api/v1/delivery/estimate') {
        return _utf8Json(_sampleEstimateEnvelope());
      }
      if (path == '/api/v1/delivery/pickup-stores') {
        return _utf8Json(_samplePickupEnvelope());
      }
      return _utf8Json({'success': false, 'errorCode': 'NOT_FOUND', 'message': 'Not found'}, status: 404);
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    addTearDown(api.close);
    final appState = AppState();

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SingleChildScrollView(
            padding: const EdgeInsets.all(16),
            child: DeliveryOptionsSection(
              appState: appState,
              productSlug: 'lg-oled-c4-65',
              sku: 'LG-C4-65',
              apiClient: api,
            ),
          ),
        ),
      ),
    );

    await tester.pumpAndSettle();

    expect(find.text('Wed, Dec 23 – Thu, Dec 24'), findsOneWidget);
    expect(find.text('Scheduled two-person heavy-appliance delivery.'), findsOneWidget);
    expect(find.text('Within 14 days of delivery in original packaging.'), findsOneWidget);

    await tester.tap(find.text('Check stores'));
    await tester.pumpAndSettle();

    expect(find.text('Zyntro Citystars Mall'), findsOneWidget);
    expect(find.text('Ready in 2 hours'), findsOneWidget);
  });

  testWidgets('LocationPickerSheet filters zones and updates AppState', (tester) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/delivery/zones') {
        return _utf8Json(_sampleZonesEnvelope());
      }
      return _utf8Json({'success': false, 'errorCode': 'NOT_FOUND', 'message': 'Not found'}, status: 404);
    });

    final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);
    addTearDown(api.close);
    final appState = AppState();

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Builder(
            builder: (context) => ElevatedButton(
              onPressed: () {
                showModalBottomSheet<void>(
                  context: context,
                  isScrollControlled: true,
                  builder: (_) => LocationPickerSheet(appState: appState, apiClient: api),
                );
              },
              child: const Text('Open'),
            ),
          ),
        ),
      ),
    );

    await tester.tap(find.text('Open'));
    await tester.pumpAndSettle();

    await tester.enterText(find.byKey(const Key('delivery_area_search')), 'Maadi');
    await tester.pumpAndSettle();

    final maadiTile = find.widgetWithText(InkWell, 'Maadi');
    expect(maadiTile, findsOneWidget);
    expect(find.widgetWithText(InkWell, 'Nasr City'), findsNothing);

    await tester.tap(maadiTile);
    await tester.pumpAndSettle();

    expect(appState.deliveryZone?.zoneCode, 'cairo-maadi');
    expect(appState.deliveryLabel, 'Cairo · Maadi');
  });

  test('DeliveryZonesResponseModel.resolveDefaultZone prefers ID, code, default, then first', () {
    const z1 = DeliveryZoneModel(
      id: 'z-1',
      governorateId: 'g-1',
      governorateCode: 'cairo',
      governorateName: 'Cairo',
      code: 'cairo-nasr-city',
      name: 'Nasr City',
      baseShippingFee: 49,
      heavyApplianceSurcharge: 200,
      minEtaDays: 1,
      maxEtaDays: 2,
      heavyExtraDays: 1,
      codSupported: true,
      homeDeliverySupported: true,
      heavyDeliverySupported: true,
    );
    const z2 = DeliveryZoneModel(
      id: 'z-2',
      governorateId: 'g-1',
      governorateCode: 'cairo',
      governorateName: 'Cairo',
      code: 'cairo-maadi',
      name: 'Maadi',
      baseShippingFee: 49,
      heavyApplianceSurcharge: 200,
      minEtaDays: 1,
      maxEtaDays: 2,
      heavyExtraDays: 1,
      codSupported: true,
      homeDeliverySupported: true,
      heavyDeliverySupported: true,
    );
    const model = DeliveryZonesResponseModel(
      defaultZoneId: 'z-2',
      defaultGovernorateCode: 'cairo',
      governorates: [
        GovernorateZonesModel(
          id: 'g-1',
          code: 'cairo',
          name: 'Cairo',
          region: 'GREATER_CAIRO',
          zones: [z1, z2],
        ),
      ],
    );

    expect(model.resolveDefaultZone(preferredZoneId: 'z-1')?.id, 'z-1');
    expect(model.resolveDefaultZone(preferredZoneCode: 'cairo-nasr-city')?.id, 'z-1');
    expect(model.resolveDefaultZone()?.id, 'z-2');

    const noDefault = DeliveryZonesResponseModel(
      governorates: [
        GovernorateZonesModel(
          id: 'g-1',
          code: 'cairo',
          name: 'Cairo',
          region: 'GREATER_CAIRO',
          zones: [z1, z2],
        ),
      ],
    );
    expect(noDefault.resolveDefaultZone()?.id, 'z-1');
  });
}
