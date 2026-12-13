import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/features/categories/categories_screen.dart';
import 'package:zyntro_mobile/main.dart';

MockClient _createMockHttpClient() {
  return MockClient((request) async {
    if (request.url.path == '/api/v1/mega-menu') {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': [
            {
              'id': 'dept-1',
              'slug': 'phones',
              'name': request.url.queryParameters['locale'] == 'ar' ? 'الهواتف الذكية' : 'Smartphones',
              'iconKey': 'smartphone',
              'itemCount': 148,
              'children': [],
            }
          ],
          'timestamp': '2026-12-13T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path.startsWith('/api/v1/categories/')) {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'items': [
              {
                'id': 'deal-1',
                'categorySlug': 'phones',
                'title': 'Galaxy S25 Ultra',
                'brand': 'Samsung',
                'specSummary': '200MP · 512GB',
                'iconKey': 'smartphone',
                'originalPrice': 65000,
                'dealPrice': 59999,
                'monthlyInstallment': 1667,
                'rating': 4.9,
                'discountPercent': 8,
              }
            ],
            'page': 0,
            'size': 12,
            'totalItems': 1,
            'totalPages': 1,
            'hasNext': false,
            'hasPrevious': false,
          },
          'timestamp': '2026-12-13T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path == '/api/v1/catalog/brands') {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': [
            {
              'id': 'b-1',
              'slug': 'samsung',
              'name': request.url.queryParameters['locale'] == 'ar' ? 'سامسونج' : 'Samsung',
              'officialWarranty': '1-year official warranty',
              'categorySlugs': ['phones'],
              'featured': true,
              'sortOrder': 1,
            }
          ],
          'timestamp': '2026-12-13T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path == '/api/v1/catalog/categories/phones') {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'id': 'phones',
            'slug': 'phones',
            'canonicalSlug': 'phones',
            'name': 'Smartphones',
            'resolvedSpecTemplate': {
              'id': 'tmpl-1',
              'slug': 'smartphone-specs',
              'name': 'Smartphone specifications',
              'schemaVersion': 1,
              'fields': [
                {
                  'key': 'ram_gb',
                  'label': 'RAM memory',
                  'group': 'Performance',
                  'dataType': 'NUMBER',
                  'unit': 'GB',
                  'required': true,
                  'filterable': true,
                  'comparable': true,
                }
              ],
            },
            'inheritedFromCategorySlug': null,
            'brands': [],
            'children': [],
          },
          'timestamp': '2026-12-13T18:00:00Z',
        }),
        200,
      );
    }
    return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
  });
}

void main() {
  test('ZyntroApiClient parses mega-menu and paginated category items', () async {
    final client = ZyntroApiClient(client: _createMockHttpClient());

    final menu = await client.fetchMegaMenu('en');
    expect(menu, hasLength(1));
    expect(menu.first.slug, 'phones');
    expect(menu.first.name, 'Smartphones');

    final paged = await client.fetchCategoryItems(slug: 'all', locale: 'en');
    expect(paged.items, hasLength(1));
    expect(paged.items.first.titleEn, 'Galaxy S25 Ultra');
    expect(paged.items.first.badgeEn, '-8%');
    expect(paged.totalItems, 1);

    final brands = await client.fetchCatalogBrands(categorySlug: 'phones', locale: 'en');
    expect(brands, hasLength(1));
    expect(brands.first.slug, 'samsung');

    final detail = await client.fetchCategoryDetail(slug: 'phones', locale: 'en');
    expect(detail.resolvedSpecTemplate?.slug, 'smartphone-specs');
    expect(detail.resolvedSpecTemplate?.fields.first.key, 'ram_gb');

    client.close();
  });

  testWidgets('Zyntro mobile renders home, toggles theme/RTL, and opens Account/OTP tab',
      (WidgetTester tester) async {
    final apiClient = ZyntroApiClient(client: _createMockHttpClient());
    await tester.pumpWidget(ZyntroApp(apiClient: apiClient));
    await tester.pumpAndSettle();

    expect(find.text('Zyntro'), findsOneWidget);
    expect(find.text('Smarter tech.\nElevated living.'), findsOneWidget);
    expect(find.text('Flash deals'), findsOneWidget);
    expect(find.text('Browse categories'), findsOneWidget);

    // Toggle Dark mode
    await tester.tap(find.byKey(const Key('theme_toggle_btn')));
    await tester.pumpAndSettle();

    // Toggle Arabic RTL
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    expect(find.text('تصفح حسب القسم'), findsOneWidget);

    // Switch back to English and open Categories tab
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Categories'));
    await tester.pumpAndSettle();

    expect(find.text('Departments'), findsOneWidget);
    expect(find.text('All departments'), findsOneWidget);
    expect(find.text('All brands'), findsOneWidget);
    expect(find.text('Samsung'), findsNWidgets(2));
    expect(find.text('Galaxy S25 Ultra'), findsOneWidget);

    await tester.tap(find.text('Smartphones'));
    await tester.pumpAndSettle();
    expect(find.text('Spec template: Smartphone specifications'), findsOneWidget);
    expect(find.text('RAM memory (GB)'), findsOneWidget);

    await tester.scrollUntilVisible(
      find.text('Page 1 of 1'),
      300.0,
      scrollable: find
          .descendant(
            of: find.byType(CategoriesScreen),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    await tester.pumpAndSettle();
    expect(find.text('Page 1 of 1'), findsOneWidget);
    expect(find.text('Previous'), findsOneWidget);
    expect(find.text('Next'), findsOneWidget);

    // Open Account/OTP tab
    await tester.tap(find.text('Account'));
    await tester.pumpAndSettle();

    expect(find.text('Sign in to Zyntro'), findsOneWidget);
    expect(find.text('SMS OTP'), findsOneWidget);
  });
}
