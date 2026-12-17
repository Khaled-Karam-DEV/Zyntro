import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/features/categories/categories_screen.dart';
import 'package:zyntro_mobile/features/products/product_detail_screen.dart';
import 'package:zyntro_mobile/features/search/dynamic_filter_sheet.dart';
import 'package:zyntro_mobile/features/search/search_screen.dart';
import 'package:zyntro_mobile/main.dart';

Map<String, dynamic> _sampleSearchResponse({
  String query = '',
  String sort = 'featured',
  String? category = 'phones',
  List<String> selectedBrands = const [],
  List<String> selectedDisplayTypes = const [],
}) {
  return {
    'success': true,
    'data': {
      'items': [
        {
          'id': 'prod-1',
          'slug': 'galaxy-s25-ultra',
          'name': 'Galaxy S25 Ultra',
          'shortDescription': '200MP · 512GB',
          'modelNumber': 'SM-S928B',
          'brandName': 'Samsung',
          'brandSlug': 'samsung',
          'categoryName': 'Smartphones',
          'categorySlug': 'phones',
          'primaryImageUrl':
              'http://localhost:9000/zyntro-media/products/seed/phones/s25.png',
          'minPrice': 54999.00,
          'maxPrice': 60499.00,
          'compareAtPrice': 59999.00,
          'discountPercent': 8,
          'inStock': true,
          'hasVariants': true,
          'hasWarranty': true,
          'featured': true,
          'averageRating': 4.9,
          'reviewCount': 3,
        }
      ],
      'page': 0,
      'size': 12,
      'totalItems': 1,
      'totalPages': 1,
      'hasNext': false,
      'hasPrevious': false,
      'query': query,
      'sort': sort,
      'searchTimeMs': 14,
      'fallbackUsed': false,
      'resolvedCategory': category == null
          ? null
          : {
              'slug': category,
              'name': 'Smartphones',
              'parentSlug': null,
              'specTemplateName': 'Smartphone specifications',
              'inheritedFromCategorySlug': null,
              'hasMixedChildTemplates': false,
            },
      'facets': {
        'categories': [
          {
            'value': 'phones',
            'label': 'Smartphones',
            'count': 12,
            'selected': category == 'phones',
            'level': 1,
          },
          {
            'value': 'laptops',
            'label': 'Laptops',
            'count': 5,
            'selected': category == 'laptops',
            'level': 1,
          },
        ],
        'brands': [
          {
            'value': 'samsung',
            'label': 'Samsung',
            'count': 5,
            'selected': selectedBrands.contains('samsung'),
            'level': null,
          },
          {
            'value': 'apple',
            'label': 'Apple',
            'count': 3,
            'selected': selectedBrands.contains('apple'),
            'level': null,
          },
        ],
        'priceRange': {
          'min': 12000.0,
          'max': 75000.0,
          'selectedMin': null,
          'selectedMax': null,
        },
        'inStockCount': 7,
        'discountedCount': 4,
        'specs': [
          {
            'key': 'display_type',
            'label': 'Display type',
            'group': 'Display',
            'dataType': 'ENUM',
            'unit': null,
            'options': [
              {
                'value': 'AMOLED',
                'label': 'AMOLED',
                'count': 4,
                'selected': selectedDisplayTypes.contains('AMOLED'),
                'level': null,
              },
              {
                'value': 'OLED',
                'label': 'OLED',
                'count': 2,
                'selected': selectedDisplayTypes.contains('OLED'),
                'level': null,
              },
            ],
            'minValue': null,
            'maxValue': null,
            'selectedValues': selectedDisplayTypes,
            'selectedMin': null,
            'selectedMax': null,
          },
          {
            'key': 'has_5g',
            'label': '5G support',
            'group': 'Connectivity',
            'dataType': 'BOOLEAN',
            'unit': null,
            'options': [
              {
                'value': 'true',
                'label': 'Yes',
                'count': 6,
                'selected': false,
                'level': null,
              }
            ],
            'minValue': null,
            'maxValue': null,
            'selectedValues': const [],
            'selectedMin': null,
            'selectedMax': null,
          },
          {
            'key': 'ram_gb',
            'label': 'RAM memory',
            'group': 'Performance',
            'dataType': 'NUMBER',
            'unit': 'GB',
            'options': [
              {'value': '8', 'label': '8', 'count': 3, 'selected': false},
              {'value': '12', 'label': '12', 'count': 4, 'selected': false},
            ],
            'minValue': 4.0,
            'maxValue': 24.0,
            'selectedValues': const [],
            'selectedMin': null,
            'selectedMax': null,
          },
        ],
      },
    },
    'timestamp': '2026-12-17T18:00:00Z',
  };
}

Map<String, dynamic> _sampleSuggestResponse(String q) {
  return {
    'success': true,
    'data': {
      'query': q,
      'products': [
        {
          'id': 'prod-1',
          'slug': 'galaxy-s25-ultra',
          'name': 'Galaxy S25 Ultra',
          'brandName': 'Samsung',
          'categoryName': 'Smartphones',
          'primaryImageUrl':
              'http://localhost:9000/zyntro-media/products/seed/phones/s25.png',
          'minPrice': 54999.0,
          'discountPercent': 8,
          'inStock': true,
        },
        {
          'id': 'prod-2',
          'slug': 'iphone-16-pro',
          'name': 'iPhone 16 Pro',
          'brandName': 'Apple',
          'categoryName': 'Smartphones',
          'primaryImageUrl': 'javascript:alert(1)',
          'minPrice': 62000.0,
          'discountPercent': null,
          'inStock': true,
        },
      ],
      'categories': [
        {'slug': 'phones', 'name': 'Smartphones', 'productCount': 12},
      ],
      'brands': [
        {'slug': 'samsung', 'name': 'Samsung', 'productCount': 5},
      ],
      'fallbackUsed': false,
    },
    'timestamp': '2026-12-17T18:00:00Z',
  };
}

http.Response _sampleProductDetailResponse() {
  return http.Response(
    jsonEncode({
      'success': true,
      'data': {
        'id': 'prod-1',
        'requestedSlug': 'galaxy-s25-ultra',
        'canonicalSlug': 'galaxy-s25-ultra',
        'name': 'Galaxy S25 Ultra',
        'shortDescription': '6.8" LTPO OLED 120 Hz',
        'description': 'Flagship smartphone.',
        'modelNumber': 'SM-S928B',
        'brand': {'id': 'b-1', 'slug': 'samsung', 'name': 'Samsung', 'logoUrl': null},
        'breadcrumbs': [
          {'id': 'phones', 'slug': 'phones', 'name': 'Smartphones'}
        ],
        'gallery': [],
        'variants': [
          {
            'id': 'v1',
            'sku': 'SM-S928B-256',
            'label': '256 GB',
            'options': [
              {'name': 'Storage', 'value': '256 GB'}
            ],
            'price': 54999.00,
            'compareAtPrice': 59999.00,
            'discountPercent': 8,
            'stockQuantity': 10,
            'inStock': true,
            'defaultVariant': true,
            'imageKeys': [],
          }
        ],
        'defaultSelectedVariantId': 'v1',
        'specGroups': [],
        'keyFeatures': [],
        'warranty': null,
        'ratingSummary': {
          'averageRating': 4.9,
          'reviewCount': 3,
          'verifiedReviewCount': 2,
          'distribution': {'5': 3},
        },
      },
      'timestamp': '2026-12-17T18:00:00Z',
    }),
    200,
  );
}

void main() {
  test('SearchFilterParams serializes repeatable params, effectiveSort, activeFilterCount & clearFilters', () {
    final longQuery = 'a' * 120;
    final params = SearchFilterParams(
      query: '  $longQuery  ',
      category: 'all',
      brands: ['samsung', 'apple', 'samsung'],
      minPrice: 10000,
      maxPrice: 60000,
      inStock: true,
      discounted: true,
      minRating: 4,
      specValues: {
        'display_type': ['AMOLED', 'OLED'],
        'has_5g': ['true'],
      },
      specMin: {'ram_gb': 8},
      specMax: {'ram_gb': 16},
      locale: 'en',
      page: 1,
      size: 24,
    );

    final qParams = params.toQueryParameters();
    expect(qParams['q']!.single.length, 100);
    expect(qParams.containsKey('category'), isFalse);
    expect(qParams['brand'], ['samsung', 'apple']);
    expect(qParams['minPrice'], ['10000']);
    expect(qParams['maxPrice'], ['60000']);
    expect(qParams['inStock'], ['true']);
    expect(qParams['discounted'], ['true']);
    expect(qParams['minRating'], ['4']);
    expect(qParams['spec.display_type'], ['AMOLED', 'OLED']);
    expect(qParams['spec.has_5g'], ['true']);
    expect(qParams['specMin.ram_gb'], ['8']);
    expect(qParams['specMax.ram_gb'], ['16']);
    expect(qParams['sort'], ['relevance']);
    expect(qParams['locale'], ['en']);
    expect(qParams['page'], ['1']);
    expect(qParams['size'], ['24']);

    // 2 deduplicated-count or 3 raw brands? activeFilterCount counts non-empty entries in brands + price + inStock + discounted + minRating + 3 specValues + 1 spec range = 10
    expect(params.activeFilterCount, 10);

    final cleared = params.clearFilters();
    expect(cleared.query, params.query);
    expect(cleared.brands, isEmpty);
    expect(cleared.minPrice, isNull);
    expect(cleared.maxPrice, isNull);
    expect(cleared.inStock, isFalse);
    expect(cleared.discounted, isFalse);
    expect(cleared.minRating, isNull);
    expect(cleared.specValues, isEmpty);
    expect(cleared.specMin, isEmpty);
    expect(cleared.specMax, isEmpty);
    expect(cleared.page, 0);
    expect(cleared.activeFilterCount, 0);
  });

  test('SearchFilterParams.withCategory clears spec filters & resets page only when category changes', () {
    const base = SearchFilterParams(
      query: 'galaxy',
      category: 'smartphones',
      brands: ['samsung'],
      specValues: {
        'display_type': ['AMOLED'],
      },
      specMin: {'ram_gb': 8},
      specMax: {'ram_gb': 16},
      page: 2,
    );

    final sameCategory = base.withCategory('smartphones');
    expect(sameCategory.category, 'smartphones');
    expect(sameCategory.specValues, {
      'display_type': ['AMOLED'],
    });
    expect(sameCategory.specMin, {'ram_gb': 8});
    expect(sameCategory.specMax, {'ram_gb': 16});
    expect(sameCategory.page, 0);

    final changedCategory = base.withCategory('laptops');
    expect(changedCategory.category, 'laptops');
    expect(changedCategory.brands, ['samsung']);
    expect(changedCategory.specValues, isEmpty);
    expect(changedCategory.specMin, isEmpty);
    expect(changedCategory.specMax, isEmpty);
    expect(changedCategory.page, 0);

    final clearedCategory = base.withCategory(null);
    expect(clearedCategory.category, isNull);
    expect(clearedCategory.specValues, isEmpty);
    expect(clearedCategory.specMin, isEmpty);
    expect(clearedCategory.specMax, isEmpty);
    expect(clearedCategory.page, 0);
  });

  test('ZyntroApiClient parses /api/v1/search and /api/v1/search/suggest with repeatable query params & media URL resolution', () async {
    Uri? capturedSearchUri;
    Uri? capturedSuggestUri;

    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/search') {
        capturedSearchUri = request.url;
        return http.Response(
          jsonEncode(
            _sampleSearchResponse(
              query: request.url.queryParameters['q'] ?? '',
              sort: request.url.queryParameters['sort'] ?? 'relevance',
              selectedBrands: request.url.queryParametersAll['brand'] ?? const [],
              selectedDisplayTypes:
                  request.url.queryParametersAll['spec.display_type'] ?? const [],
            ),
          ),
          200,
        );
      }
      if (request.url.path == '/api/v1/search/suggest') {
        capturedSuggestUri = request.url;
        return http.Response(
          jsonEncode(_sampleSuggestResponse(request.url.queryParameters['q'] ?? '')),
          200,
        );
      }
      return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
    });

    final client = ZyntroApiClient(baseUrl: 'http://10.0.2.2:8080', client: mockClient);

    final searchRes = await client.searchProducts(
      const SearchFilterParams(
        query: 'galaxy',
        category: 'phones',
        brands: ['samsung', 'apple'],
        minPrice: 15000,
        inStock: true,
        specValues: {
          'display_type': ['AMOLED', 'OLED'],
        },
        specMin: {'ram_gb': 8},
        specMax: {'ram_gb': 16},
        locale: 'en',
      ),
    );

    expect(capturedSearchUri, isNotNull);
    expect(capturedSearchUri!.queryParametersAll['brand'], ['samsung', 'apple']);
    expect(capturedSearchUri!.queryParametersAll['spec.display_type'], ['AMOLED', 'OLED']);
    expect(capturedSearchUri!.queryParameters['specMin.ram_gb'], '8');
    expect(capturedSearchUri!.queryParameters['specMax.ram_gb'], '16');
    expect(capturedSearchUri!.queryParameters['sort'], 'relevance');

    expect(searchRes.items, hasLength(1));
    expect(
      searchRes.items.first.imageUrl,
      'http://10.0.2.2:9000/zyntro-media/products/seed/phones/s25.png',
    );
    expect(searchRes.resolvedCategory?.specTemplateName, 'Smartphone specifications');
    expect(searchRes.facets.brands, hasLength(2));
    expect(searchRes.facets.brands.first.count, 5);
    expect(searchRes.facets.inStockCount, 7);
    expect(searchRes.facets.discountedCount, 4);
    expect(searchRes.facets.specs, hasLength(3));
    expect(searchRes.facets.specs[0].dataType, 'ENUM');
    expect(searchRes.facets.specs[1].dataType, 'BOOLEAN');
    expect(searchRes.facets.specs[2].dataType, 'NUMBER');
    expect(searchRes.facets.specs[2].unit, 'GB');

    final suggestRes = await client.fetchSearchSuggestions(
      query: 'gal',
      locale: 'en',
      limit: 6,
    );

    expect(capturedSuggestUri, isNotNull);
    expect(capturedSuggestUri!.queryParameters['q'], 'gal');
    expect(capturedSuggestUri!.queryParameters['limit'], '6');
    expect(suggestRes.products, hasLength(2));
    expect(
      suggestRes.products[0].primaryImageUrl,
      'http://10.0.2.2:9000/zyntro-media/products/seed/phones/s25.png',
    );
    expect(suggestRes.products[1].primaryImageUrl, isNull);
    expect(suggestRes.categories.single.slug, 'phones');
    expect(suggestRes.brands.single.slug, 'samsung');

    client.close();
  });

  testWidgets('DynamicFilterSheet supports brand, price, switches, rating & dynamic ENUM/BOOLEAN/NUMBER spec facets plus Reset',
      (WidgetTester tester) async {
    SearchFilterParams? applied;
    final facets = SearchFacetsModel.fromJson(
      (_sampleSearchResponse()['data'] as Map<String, dynamic>)['facets']
          as Map<String, dynamic>,
    );

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Builder(
            builder: (context) => ElevatedButton(
              onPressed: () async {
                applied = await showDynamicFilterSheet(
                  context: context,
                  initialParams: const SearchFilterParams(category: 'phones'),
                  facets: facets,
                  isArabic: false,
                );
              },
              child: const Text('Open Filters'),
            ),
          ),
        ),
      ),
    );

    await tester.tap(find.text('Open Filters'));
    await tester.pumpAndSettle();

    expect(find.text('Samsung (5)'), findsOneWidget);
    expect(find.text('Apple (3)'), findsOneWidget);

    await tester.tap(find.text('Samsung (5)'));
    await tester.tap(find.text('Apple (3)'));
    await tester.enterText(find.byKey(const Key('filter_min_price_input')), '20000');
    await tester.enterText(find.byKey(const Key('filter_max_price_input')), '65000');

    final sheetScrollable = find
        .descendant(
          of: find.byType(DynamicFilterSheet),
          matching: find.byType(Scrollable),
        )
        .first;

    await tester.scrollUntilVisible(
      find.text('4★+'),
      200,
      scrollable: sheetScrollable,
    );
    await tester.tap(find.byKey(const Key('filter_in_stock_switch')));
    await tester.tap(find.byKey(const Key('filter_discounted_switch')));
    await tester.tap(find.text('4★+'));

    await tester.scrollUntilVisible(
      find.text('AMOLED (4)'),
      200,
      scrollable: sheetScrollable,
    );
    expect(find.text('AMOLED (4)'), findsOneWidget);
    await tester.tap(find.text('AMOLED (4)'));

    await tester.scrollUntilVisible(
      find.byKey(const Key('filter_spec_max_ram_gb')),
      200,
      scrollable: sheetScrollable,
    );
    expect(find.text('5G support'), findsOneWidget);
    expect(find.text('RAM memory (GB)'), findsOneWidget);
    await tester.tap(find.byKey(const Key('filter_spec_bool_has_5g')));
    await tester.enterText(find.byKey(const Key('filter_spec_min_ram_gb')), '8');
    await tester.enterText(find.byKey(const Key('filter_spec_max_ram_gb')), '16');
    await tester.pumpAndSettle();

    // Verify Reset clears selections, then re-apply a selection before popping
    await tester.tap(find.byKey(const Key('filter_reset_btn')));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('filter_spec_bool_has_5g')));
    await tester.enterText(find.byKey(const Key('filter_spec_min_ram_gb')), '12');

    await tester.scrollUntilVisible(
      find.byKey(const Key('filter_min_price_input')),
      -200,
      scrollable: sheetScrollable,
    );
    expect(
      tester.widget<TextField>(find.byKey(const Key('filter_min_price_input'))).controller?.text,
      isEmpty,
    );

    await tester.tap(find.byKey(const Key('filter_apply_btn')));
    await tester.pumpAndSettle();

    expect(applied, isNotNull);
    expect(applied!.specValues['has_5g'], ['true']);
    expect(applied!.specMin['ram_gb'], 12.0);
    expect(applied!.inStock, isFalse);
  });

  testWidgets('HomeScreen opens SearchScreen, debounces /search/suggest, submits /search, filters, and handles offline fallback',
      (WidgetTester tester) async {
    var suggestCalls = 0;
    var searchCalls = 0;
    var simulateOffline = false;

    final mockClient = MockClient((request) async {
      if (simulateOffline) {
        throw http.ClientException('Offline');
      }
      if (request.url.path == '/api/v1/mega-menu') {
        return http.Response(
          jsonEncode({'success': true, 'data': [], 'timestamp': '2026-12-17T18:00:00Z'}),
          200,
        );
      }
      if (request.url.path == '/api/v1/products') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'items': [],
              'page': 0,
              'size': 8,
              'totalItems': 0,
              'totalPages': 1,
              'hasNext': false,
              'hasPrevious': false,
            },
            'timestamp': '2026-12-17T18:00:00Z',
          }),
          200,
        );
      }
      if (request.url.path == '/api/v1/search/suggest') {
        suggestCalls++;
        return http.Response(
          jsonEncode(_sampleSuggestResponse(request.url.queryParameters['q'] ?? '')),
          200,
        );
      }
      if (request.url.path == '/api/v1/search') {
        searchCalls++;
        return http.Response(
          jsonEncode(
            _sampleSearchResponse(
              query: request.url.queryParameters['q'] ?? '',
              sort: request.url.queryParameters['sort'] ?? 'relevance',
              selectedBrands: request.url.queryParametersAll['brand'] ?? const [],
            ),
          ),
          200,
        );
      }
      if (request.url.path == '/api/v1/products/galaxy-s25-ultra') {
        return _sampleProductDetailResponse();
      }
      if (request.url.path == '/api/v1/products/galaxy-s25-ultra/reviews') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'summary': {
                'averageRating': 4.9,
                'reviewCount': 3,
                'verifiedReviewCount': 2,
                'distribution': {'5': 3},
              },
              'reviews': {
                'items': [],
                'page': 0,
                'size': 10,
                'totalItems': 0,
                'totalPages': 1,
                'hasNext': false,
                'hasPrevious': false,
              },
              'myReview': null,
            },
            'timestamp': '2026-12-17T18:00:00Z',
          }),
          200,
        );
      }
      return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
    });

    final apiClient = ZyntroApiClient(client: mockClient);
    await tester.pumpWidget(ZyntroApp(apiClient: apiClient));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('home_search_field')));
    await tester.pumpAndSettle();

    expect(find.byType(SearchScreen), findsOneWidget);

    await tester.enterText(find.byKey(const Key('search_screen_input')), 'galaxy');
    await tester.pump(const Duration(milliseconds: 260));
    await tester.pumpAndSettle();

    expect(suggestCalls, 1);
    expect(find.text('Galaxy S25 Ultra'), findsOneWidget);
    expect(find.text('Smartphones'), findsOneWidget);
    expect(find.text('Smartphones (12)'), findsNothing);
    expect(find.text('Samsung (5)'), findsOneWidget);

    // Tap product suggestion to open PDP, then pop back
    await tester.tap(find.text('Galaxy S25 Ultra'));
    await tester.pumpAndSettle();
    expect(find.byType(ProductDetailScreen), findsOneWidget);
    await tester.pageBack();
    await tester.pumpAndSettle();

    // Submit search query
    await tester.tap(find.byKey(const Key('search_submit_query_row')));
    await tester.pumpAndSettle();
    expect(searchCalls, 1);
    expect(find.text('1 results'), findsOneWidget);
    expect(find.text('Galaxy S25 Ultra'), findsOneWidget);

    // Open DynamicFilterSheet, apply brand filter, verify ActiveFilterChips and clear
    await tester.tap(find.byKey(const Key('search_filter_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Samsung (5)'));
    await tester.tap(find.byKey(const Key('filter_apply_btn')));
    await tester.pumpAndSettle();

    expect(searchCalls, 2);
    expect(find.text('Filters (1)'), findsOneWidget);
    expect(find.byKey(const Key('clear_all_filters_chip')), findsOneWidget);

    // Simulate offline mode and clear filter -> triggers local mockProducts fallback
    simulateOffline = true;
    await tester.tap(find.byKey(const Key('clear_all_filters_chip')));
    await tester.pumpAndSettle();
    expect(find.text('Offline mode — showing local catalog matches'), findsOneWidget);

    apiClient.close();
  });

  testWidgets('CategoriesScreen uses /api/v1/search with DynamicFilterSheet, ActiveFilterChips, RTL & Search button',
      (WidgetTester tester) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/mega-menu') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': [
              {
                'id': 'dept-1',
                'slug': 'phones',
                'name': request.url.queryParameters['locale'] == 'ar'
                    ? 'الهواتف الذكية'
                    : 'Smartphones',
                'iconKey': 'smartphone',
                'itemCount': 12,
                'children': [],
              }
            ],
            'timestamp': '2026-12-17T18:00:00Z',
          }),
          200,
        );
      }
      if (request.url.path == '/api/v1/search') {
        return http.Response(
          jsonEncode(
            _sampleSearchResponse(
              category: request.url.queryParameters['category'],
              selectedBrands: request.url.queryParametersAll['brand'] ?? const [],
              selectedDisplayTypes:
                  request.url.queryParametersAll['spec.display_type'] ?? const [],
            ),
          ),
          200,
        );
      }
      return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
    });

    final appState = AppState()..setSelectedCategorySlug('phones');
    final apiClient = ZyntroApiClient(client: mockClient);

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: CategoriesScreen(appState: appState, apiClient: apiClient),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Departments'), findsOneWidget);
    expect(find.text('All departments'), findsOneWidget);
    expect(find.text('All brands'), findsOneWidget);
    expect(find.text('Samsung'), findsNWidgets(2));
    expect(find.text('Spec template: Smartphone specifications'), findsOneWidget);
    expect(find.text('RAM memory (GB)'), findsOneWidget);

    await tester.tap(find.byKey(const Key('categories_filter_btn')));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('AMOLED (4)'),
      200,
      scrollable: find
          .descendant(
            of: find.byType(DynamicFilterSheet),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    await tester.tap(find.text('AMOLED (4)'));
    await tester.tap(find.byKey(const Key('filter_apply_btn')));
    await tester.pumpAndSettle();

    expect(find.text('Filters (1)'), findsOneWidget);
    expect(find.text('Display type: AMOLED'), findsOneWidget);

    final catScrollable = find
        .descendant(
          of: find.byType(CategoriesScreen),
          matching: find.byType(Scrollable),
        )
        .first;
    await tester.scrollUntilVisible(
      find.text('Page 1 of 1'),
      300,
      scrollable: catScrollable,
    );
    expect(find.text('Page 1 of 1'), findsOneWidget);

    await tester.drag(catScrollable, const Offset(0, 1000));
    await tester.pumpAndSettle();

    // Open SearchScreen from CategoriesScreen
    await tester.tap(find.byKey(const Key('categories_search_btn')));
    await tester.pumpAndSettle();
    expect(find.byType(SearchScreen), findsOneWidget);

    apiClient.close();
  });

  testWidgets('SearchScreen renders Arabic RTL and dark mode cleanly',
      (WidgetTester tester) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/search') {
        return http.Response(
          jsonEncode(_sampleSearchResponse(query: 'سامسونج', sort: 'relevance')),
          200,
        );
      }
      return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
    });

    final appState = AppState()
      ..toggleLocale()
      ..toggleTheme()
      ..addRecentSearch('سامسونج');
    final apiClient = ZyntroApiClient(client: mockClient);

    await tester.pumpWidget(
      MaterialApp(
        themeMode: appState.themeMode,
        home: SearchScreen(appState: appState, apiClient: apiClient),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('عمليات البحث الأخيرة'), findsOneWidget);
    expect(find.text('سامسونج'), findsOneWidget);

    await tester.tap(find.text('سامسونج'));
    await tester.pumpAndSettle();

    expect(find.text('1 نتيجة'), findsOneWidget);
    expect(find.text('تصفية'), findsOneWidget);

    apiClient.close();
  });

  testWidgets('SearchScreen handles brand/category suggestions, sort menu, pagination & individual chip removal',
      (WidgetTester tester) async {
    final capturedRequests = <Uri>[];
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/search/suggest') {
        return http.Response(
          jsonEncode(_sampleSuggestResponse(request.url.queryParameters['q'] ?? '')),
          200,
        );
      }
      if (request.url.path == '/api/v1/search') {
        capturedRequests.add(request.url);
        final res = _sampleSearchResponse(
          query: request.url.queryParameters['q'] ?? '',
          sort: request.url.queryParameters['sort'] ?? 'featured',
          category: request.url.queryParameters['category'],
          selectedBrands: request.url.queryParametersAll['brand'] ?? const [],
        );
        return http.Response(jsonEncode(res), 200);
      }
      return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
    });

    final appState = AppState();
    final apiClient = ZyntroApiClient(client: mockClient);

    await tester.pumpWidget(
      MaterialApp(
        home: SearchScreen(appState: appState, apiClient: apiClient),
      ),
    );
    await tester.pumpAndSettle();

    // Type query, wait 250ms debounce, tap Brand suggestion chip
    await tester.enterText(find.byKey(const Key('search_screen_input')), 'sam');
    await tester.pump(const Duration(milliseconds: 260));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Samsung (5)'));
    await tester.pumpAndSettle();

    expect(capturedRequests.last.queryParametersAll['brand'], ['samsung']);
    expect(find.text('Filters (1)'), findsOneWidget);

    // Switch sort via sort menu to price_asc
    await tester.tap(find.byKey(const Key('search_sort_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Price: Low to High'));
    await tester.pumpAndSettle();

    expect(capturedRequests.last.queryParameters['sort'], 'price_asc');

    // Remove individual Samsung chip
    await tester.tap(find.text('Samsung').first);
    await tester.pumpAndSettle();
    expect(capturedRequests.last.queryParametersAll.containsKey('brand'), isFalse);

    // Clear input -> tap Category suggestion via quick categories
    await tester.tap(find.byKey(const Key('search_clear_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Smartphones'));
    await tester.pumpAndSettle();
    expect(capturedRequests.last.queryParameters['category'], 'phones');

    apiClient.close();
  });
}
