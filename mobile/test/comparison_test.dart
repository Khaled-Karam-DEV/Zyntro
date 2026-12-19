import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/features/comparison/presentation/comparison_screen.dart';

void main() {
  group('AppState compare tray', () {
    test('allows same-template siblings (OLED vs QLED, laptops) and blocks incompatible types', () {
      final state = AppState();
      addTearDown(state.dispose);

      // OLED + QLED share the TVs spec template
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'lg-oled-evo-c4-65',
          name: 'LG OLED evo C4',
          categorySlug: 'oled-tvs',
          categoryName: 'OLED TVs',
        )),
        CompareToggleResult.added,
      );
      expect(state.isInCompare('LG-OLED-EVO-C4-65'), isTrue);
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'samsung-qn90d-neo-qled-65',
          name: 'Samsung QN90D Neo QLED',
          categorySlug: 'qled-tvs',
          categoryName: 'QLED TVs',
        )),
        CompareToggleResult.added,
      );

      // Incompatible types blocked: TV vs Phone, TV vs Audio/Headset
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'iphone-16',
          name: 'iPhone 16',
          categorySlug: 'flagship-phones',
          categoryName: 'Flagship Phones',
        )),
        CompareToggleResult.conflict,
      );
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'sony-wf-1000xm5',
          name: 'Sony WF-1000XM5',
          categorySlug: 'wireless-earbuds',
          categoryName: 'Wireless Earbuds',
        )),
        CompareToggleResult.conflict,
      );

      // Replace with Phones, then block Smartwatches
      state.replaceCompareWith(const CompareTrayItem(
        slug: 'iphone-16',
        name: 'iPhone 16',
        categorySlug: 'flagship-phones',
        categoryName: 'Flagship Phones',
      ));
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'apple-watch-ultra-2',
          name: 'Apple Watch Ultra 2',
          categorySlug: 'smartwatches',
          categoryName: 'Smartwatches',
        )),
        CompareToggleResult.conflict,
      );

      // Replace with Laptops: Ultrabooks + Gaming Laptops allowed together
      state.replaceCompareWith(const CompareTrayItem(
        slug: 'dell-xps-14',
        name: 'Dell XPS 14',
        categorySlug: 'ultrabooks',
        categoryName: 'Ultrabooks',
      ));
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'rog-strix-18',
          name: 'ROG Strix 18',
          categorySlug: 'gaming-laptops',
          categoryName: 'Gaming Laptops',
        )),
        CompareToggleResult.added,
      );
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'macbook-pro-14',
          name: 'MacBook Pro 14',
          categorySlug: 'ultrabooks',
          categoryName: 'Ultrabooks',
        )),
        CompareToggleResult.added,
      );
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'lenovo-legion-7',
          name: 'Lenovo Legion 7',
          categorySlug: 'gaming-laptops',
          categoryName: 'Gaming Laptops',
        )),
        CompareToggleResult.added,
      );
      expect(state.compareItems, hasLength(4));

      // 5th item rejected
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'extra-laptop',
          name: 'Extra Laptop',
          categorySlug: 'ultrabooks',
          categoryName: 'Ultrabooks',
        )),
        CompareToggleResult.maxReached,
      );

      // Toggle existing off
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'rog-strix-18',
          name: 'ROG Strix 18',
          categorySlug: 'gaming-laptops',
          categoryName: 'Gaming Laptops',
        )),
        CompareToggleResult.removed,
      );
      expect(state.compareItems, hasLength(3));

      // Level 3 fallback slugs match their parent spec-template group
      state.replaceCompareWith(const CompareTrayItem(
        slug: 'galaxy-s26-5g',
        name: 'Galaxy S26 5G',
        categorySlug: '5g-flagships',
        categoryName: '5G Flagships',
      ));
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'iphone-16',
          name: 'iPhone 16',
          categorySlug: 'flagship-phones',
          categoryName: 'Flagship Phones',
        )),
        CompareToggleResult.added,
      );
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'lg-c4-65',
          name: 'LG C4 65',
          categorySlug: '65-inch-oled',
          categoryName: '65-inch OLED',
        )),
        CompareToggleResult.conflict,
      );
      state.replaceCompareWith(const CompareTrayItem(
        slug: 'lg-c4-65',
        name: 'LG C4 65',
        categorySlug: '65-inch-oled',
        categoryName: '65-inch OLED',
      ));
      expect(
        state.addOrToggleCompare(const CompareTrayItem(
          slug: 'samsung-qn90d-65',
          name: 'Samsung QN90D',
          categorySlug: 'qled-tvs',
          categoryName: 'QLED TVs',
        )),
        CompareToggleResult.added,
      );
    });
  });

  group('ComparisonScreen', () {
    testWidgets('renders specs, missing placeholder, and filters differences only', (tester) async {
      final state = AppState();
      addTearDown(state.dispose);
      state.addOrToggleCompare(const CompareTrayItem(
        slug: 'iphone-16',
        name: 'Apple iPhone 16',
        categorySlug: 'smartphones',
      ));
      state.addOrToggleCompare(const CompareTrayItem(
        slug: 'galaxy-s26',
        name: 'Samsung Galaxy S26',
        categorySlug: 'smartphones',
      ));

      final mockClient = MockClient((request) async {
        expect(request.url.path, '/api/v1/products/compare');
        final payload = {
          'success': true,
          'data': {
            'products': [
              {
                'id': 'p1',
                'slug': 'iphone-16',
                'name': 'Apple iPhone 16',
                'brandName': 'Apple',
                'categoryName': 'Smartphones',
                'categorySlug': 'smartphones',
                'specTemplateId': 'tpl-phones',
                'modelNumber': 'A3293',
                'primaryImageUrl': null,
                'minPrice': 52999,
                'maxPrice': 56999,
                'compareAtPrice': 58999,
                'discountPercent': 10,
                'inStock': true,
                'averageRating': 4.8,
                'reviewCount': 12,
                'warrantySummary': '12 Months Official',
                'variantOptionsSummary': {'Color': ['Black']},
              },
              {
                'id': 'p2',
                'slug': 'galaxy-s26',
                'name': 'Samsung Galaxy S26',
                'brandName': 'Samsung',
                'categoryName': 'Smartphones',
                'categorySlug': 'smartphones',
                'specTemplateId': 'tpl-phones',
                'modelNumber': 'SM-S948B',
                'primaryImageUrl': null,
                'minPrice': 49999,
                'maxPrice': 54999,
                'compareAtPrice': null,
                'discountPercent': null,
                'inStock': true,
                'averageRating': 4.7,
                'reviewCount': 9,
                'warrantySummary': '24 Months Official',
                'variantOptionsSummary': {'Color': ['Titanium']},
              },
            ],
            'specGroups': [
              {
                'groupLabel': 'Display',
                'rows': [
                  {
                    'key': 'screen_size',
                    'label': 'Screen Size',
                    'unit': 'inch',
                    'dataType': 'NUMBER',
                    'hasDifference': true,
                    'values': [
                      {'display': '6.1 inch', 'raw': 6.1, 'missing': false},
                      {'display': '6.8 inch', 'raw': 6.8, 'missing': false},
                    ],
                  },
                  {
                    'key': 'network',
                    'label': 'Network',
                    'unit': null,
                    'dataType': 'ENUM',
                    'hasDifference': false,
                    'values': [
                      {'display': '5G', 'raw': '5g', 'missing': false},
                      {'display': '5G', 'raw': '5g', 'missing': false},
                    ],
                  },
                  {
                    'key': 'stylus',
                    'label': 'Stylus',
                    'unit': null,
                    'dataType': 'BOOLEAN',
                    'hasDifference': true,
                    'values': [
                      {'display': '—', 'raw': null, 'missing': true},
                      {'display': 'Yes', 'raw': true, 'missing': false},
                    ],
                  },
                ],
              },
            ],
            'categoryMismatchWarning': false,
            'droppedSlugs': [],
            'resolvedRedirects': {},
          },
          'timestamp': '2026-12-19T16:00:00Z',
        };
        return http.Response(
          jsonEncode(payload),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      });

      final api = ZyntroApiClient(baseUrl: 'http://localhost:8080', client: mockClient);

      await tester.pumpWidget(
        MaterialApp(
          home: ComparisonScreen(
            appState: state,
            apiClient: api,
            initialSlugs: const ['iphone-16', 'galaxy-s26'],
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Apple iPhone 16'), findsOneWidget);
      expect(find.text('Samsung Galaxy S26'), findsOneWidget);
      expect(find.text('Screen Size'), findsOneWidget);
      expect(find.text('Network'), findsOneWidget);
      expect(find.text('6.1 inch'), findsOneWidget);
      expect(find.text('—'), findsOneWidget);

      await tester.tap(find.text('Differences only'));
      await tester.pumpAndSettle();

      expect(find.text('Screen Size'), findsOneWidget);
      expect(find.text('Stylus'), findsOneWidget);
      expect(find.text('Network'), findsNothing);

      // Removing with a const initialSlugs list must not throw UnsupportedError
      await tester.tap(find.byIcon(Icons.close_rounded).first);
      await tester.pumpAndSettle();

      // Locale toggle triggers reload without throwing
      state.toggleLocale();
      await tester.pumpAndSettle();
    });
  });
}
