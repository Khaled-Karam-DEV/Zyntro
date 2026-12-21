import 'dart:async';
import 'dart:convert';
import 'dart:ui' as ui;
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/core/theme/zyntro_theme.dart';
import 'package:zyntro_mobile/features/auth/auth_screen.dart';
import 'package:zyntro_mobile/features/categories/categories_screen.dart';
import 'package:zyntro_mobile/features/products/product_detail_screen.dart';
import 'package:zyntro_mobile/main.dart';
import 'package:zyntro_mobile/shared/widgets/zyntro_skeleton.dart';

Future<http.Response> _handleMockRequest(http.Request request) async {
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
              'itemCount': 40,
              'children': [],
            }
          ],
          'timestamp': '2026-12-15T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path == '/api/v1/products') {
      return http.Response(
        jsonEncode({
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
                'primaryImageUrl': null,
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
          },
          'timestamp': '2026-12-15T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path == '/api/v1/products/galaxy-s25-ultra') {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'id': 'prod-1',
            'requestedSlug': 'galaxy-s25-ultra',
            'canonicalSlug': 'galaxy-s25-ultra',
            'name': 'Galaxy S25 Ultra',
            'shortDescription': '6.8" LTPO OLED 120 Hz, 200 MP camera',
            'description': 'Full flagship smartphone description.',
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
                'label': '256 GB / Titanium Black',
                'options': [
                  {'name': 'Storage', 'value': '256 GB'}
                ],
                'price': 54999.00,
                'compareAtPrice': 59999.00,
                'discountPercent': 8,
                'stockQuantity': 14,
                'inStock': true,
                'defaultVariant': true,
                'imageKeys': [],
              },
              {
                'id': 'v2',
                'sku': 'SM-S928B-512',
                'label': '512 GB / Natural Titanium',
                'options': [
                  {'name': 'Storage', 'value': '512 GB'}
                ],
                'price': 60499.00,
                'compareAtPrice': null,
                'discountPercent': null,
                'stockQuantity': 0,
                'inStock': false,
                'defaultVariant': false,
                'imageKeys': [],
              }
            ],
            'defaultSelectedVariantId': 'v1',
            'specGroups': [
              {
                'groupName': 'Performance',
                'items': [
                  {'key': 'ram_gb', 'label': 'RAM memory', 'displayValue': '12 GB', 'unit': 'GB'}
                ],
              }
            ],
            'keyFeatures': [
              {
                'title': 'Pro-grade 200MP Quad Telephoto Camera',
                'bullets': [
                  'Nightography captures crisp low-light portraits with AI ISP.',
                  '6.8-inch Dynamic AMOLED 2X display with 120Hz adaptive refresh.',
                ],
              }
            ],
            'warranty': {
              'durationMonths': 12,
              'type': 'MANUFACTURER',
              'provider': 'Samsung Egypt Official Authorized Service',
              'notes': '12 months official hardware coverage.',
            },
            'ratingSummary': {
              'averageRating': 4.9,
              'reviewCount': 3,
              'verifiedReviewCount': 2,
              'distribution': {'5': 3},
            },
          },
          'timestamp': '2026-12-15T18:00:00Z',
        }),
        200,
      );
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
              'items': [
                {
                  'id': 'r1',
                  'productId': 'prod-1',
                  'authorName': 'Karim Mansour',
                  'rating': 5,
                  'title': 'Excellent OLED',
                  'comment': 'Matches specs and fast shipping.',
                  'verifiedPurchase': true,
                  'ownReview': false,
                  'createdAt': '2026-12-15T12:00:00Z',
                  'updatedAt': '2026-12-15T12:00:00Z',
                }
              ],
              'page': 0,
              'size': 10,
              'totalItems': 1,
              'totalPages': 1,
              'hasNext': false,
              'hasPrevious': false,
            },
            'myReview': null,
          },
          'timestamp': '2026-12-15T18:00:00Z',
        }),
        200,
      );
    }
    if (request.url.path.startsWith('/api/v1/categories/')) {
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {
            'items': [],
            'page': 0,
            'size': 12,
            'totalItems': 0,
            'totalPages': 1,
            'hasNext': false,
            'hasPrevious': false,
          },
          'timestamp': '2026-12-15T18:00:00Z',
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
          'timestamp': '2026-12-15T18:00:00Z',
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
          'timestamp': '2026-12-15T18:00:00Z',
        }),
        200,
      );
    }
    return http.Response('{"success":false,"errorCode":"NOT_FOUND","message":"Not found"}', 404);
}

MockClient _createMockHttpClient() => MockClient(_handleMockRequest);

void main() {
  test('ZyntroApiClient parses Phase 5 products, PDP detail, reviews, and media URL host rewrite', () async {
    final client = ZyntroApiClient(baseUrl: 'http://10.0.2.2:8080', client: _createMockHttpClient());

    expect(
      client.resolveMediaUrl('http://localhost:9000/zyntro-media/products/seed/phones/a-1.png'),
      'http://10.0.2.2:9000/zyntro-media/products/seed/phones/a-1.png',
    );
    expect(client.resolveMediaUrl('javascript:alert(1)'), isNull);
    expect(client.resolveMediaUrl('file:///etc/passwd'), isNull);
    expect(
      client.resolveMediaUrl('https://cdn.zyntro.app/img.png'),
      'https://cdn.zyntro.app/img.png',
    );
    expect(formatEgp(54999), '54,999');

    final paged = await client.fetchProducts(locale: 'en');
    expect(paged.items, hasLength(1));
    expect(paged.items.first.slug, 'galaxy-s25-ultra');
    expect(paged.items.first.badgeEn, '-8%');

    final detail = await client.fetchProductDetail(slug: 'galaxy-s25-ultra', locale: 'en');
    expect(detail.variants, hasLength(2));
    expect(detail.warranty?.durationMonths, 12);
    expect(detail.specGroups.first.items.first.displayValue, '12 GB');
    expect(detail.keyFeatures, hasLength(1));
    expect(detail.keyFeatures.first.title, 'Pro-grade 200MP Quad Telephoto Camera');
    expect(detail.keyFeatures.first.bullets, hasLength(2));

    final reviews = await client.fetchProductReviews(slug: 'galaxy-s25-ultra', locale: 'en');
    expect(reviews.items.first.verifiedPurchase, true);
    expect(reviews.items.first.authorName, 'Karim Mansour');

    client.close();
  });

  testWidgets('Zyntro mobile renders products, opens PDP with variant pills, warranty, specs & reviews',
      (WidgetTester tester) async {
    final apiClient = ZyntroApiClient(client: _createMockHttpClient());
    await tester.pumpWidget(ZyntroApp(apiClient: apiClient));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('home_brand_logo')), findsOneWidget);
    expect(find.text('Smarter tech.\nElevated living.'), findsOneWidget);
    expect(find.text('Flash deals'), findsOneWidget);

    // Toggle Dark mode and verify floating bottom nav bar colors and ripple-free taps
    expect(
      find.ancestor(of: find.text('Home'), matching: find.byType(InkResponse)),
      findsNothing,
    );
    await tester.tap(find.byKey(const Key('theme_toggle_btn')));
    await tester.pumpAndSettle();

    final activeHomeIcon = tester.widget<Icon>(find.byIcon(Icons.home_rounded));
    expect(activeHomeIcon.color, ZyntroColors.primaryDark);
    final activeHomeLabel = tester.widget<Text>(find.text('Home'));
    expect(activeHomeLabel.style?.color, ZyntroColors.primaryDark);
    expect(tester.getSemantics(find.text('Home')).flagsCollection.isSelected, ui.Tristate.isTrue);
    final unselectedCatIcon = tester.widget<Icon>(find.byIcon(Icons.grid_view_outlined));
    expect(unselectedCatIcon.color, Colors.white);
    final unselectedAccountLabel = tester.widget<Text>(find.text('Account'));
    expect(unselectedAccountLabel.style?.color, Colors.white);

    // Toggle Arabic RTL and verify Brand Shop + Browse categories render
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    expect(find.text('تسوق حسب الماركة'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('تصفح حسب القسم'),
      200.0,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.pumpAndSettle();
    expect(find.text('تصفح حسب القسم'), findsOneWidget);

    // Switch back to English and verify Browse categories card opens Categories tab filtered to Smartphones
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    expect(find.text('40 items'), findsNothing);
    await tester.scrollUntilVisible(
      find.text('Smartphones'),
      200.0,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Smartphones'));
    await tester.pumpAndSettle();

    expect(find.text('Departments'), findsOneWidget);
    expect(find.text('All departments'), findsOneWidget);
    expect(find.text('All brands'), findsOneWidget);
    expect(find.text('Samsung'), findsNWidgets(2));
    expect(find.text('Galaxy S25 Ultra'), findsOneWidget);
    expect(find.text('Spec template: Smartphone specifications'), findsOneWidget);
    expect(find.text('RAM memory (GB)'), findsOneWidget);

    await tester.tap(find.text('All departments'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Smartphones'));
    await tester.pumpAndSettle();
    expect(find.text('Spec template: Smartphone specifications'), findsOneWidget);

    // Tap product card to open ProductDetailScreen
    await tester.tap(find.text('Galaxy S25 Ultra').last);
    await tester.pumpAndSettle();

    expect(find.byType(ProductDetailScreen), findsOneWidget);
    expect(find.text('Overview'), findsOneWidget);
    expect(find.text('Specifications'), findsNWidgets(2));
    expect(find.text('Key features'), findsNWidgets(2));
    expect(find.text('Reviews'), findsOneWidget);
    expect(find.text('Delivery options'), findsNothing);
    expect(find.text('54,999 EGP'), findsNWidgets(2));
    expect(find.text('In stock (14 left)'), findsOneWidget);

    await tester.scrollUntilVisible(
      find.text('512 GB'),
      250.0,
      scrollable: find
          .descendant(
            of: find.byType(ProductDetailScreen),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    await tester.pumpAndSettle();

    // Switch variant pill to out-of-stock 512 GB variant
    await tester.tap(find.text('512 GB'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('60,499 EGP').first,
      -250.0,
      scrollable: find
          .descendant(
            of: find.byType(ProductDetailScreen),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    await tester.pumpAndSettle();
    expect(find.text('60,499 EGP'), findsNWidgets(2));
    expect(find.text('Out of stock'), findsNWidgets(2));

    // Verify warranty inside info summary container
    await tester.scrollUntilVisible(
      find.text('12 months'),
      250.0,
      scrollable: find
          .descendant(
            of: find.byType(ProductDetailScreen),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    await tester.pumpAndSettle();
    expect(find.text('12 months'), findsOneWidget);

    // Tap Specifications anchor tab & verify specs section
    await tester.tap(find.text('Specifications').first);
    await tester.pumpAndSettle();
    expect(find.text('Specifications'), findsNWidgets(2));
    expect(find.text('Brand'), findsOneWidget);
    expect(find.text('Model Name'), findsOneWidget);
    expect(find.text('SM-S928B'), findsOneWidget);
    expect(find.text('12 GB'), findsOneWidget);

    // Tap Key features anchor tab & verify bulleted key features
    await tester.tap(find.text('Key features').first);
    await tester.pumpAndSettle();
    expect(find.text('Key features'), findsNWidgets(2));
    expect(find.text('Pro-grade 200MP Quad Telephoto Camera'), findsOneWidget);
    expect(
      find.text('Nightography captures crisp low-light portraits with AI ISP.'),
      findsOneWidget,
    );

    // Tap Reviews anchor tab & verify customer reviews
    await tester.tap(find.text('Reviews'));
    await tester.pumpAndSettle();
    expect(find.text('Customer reviews'), findsOneWidget);
    expect(find.text('Karim Mansour'), findsOneWidget);
    expect(find.text('Verified Purchase'), findsOneWidget);

    // Tap Overview anchor tab to scroll back to top section
    await tester.tap(find.text('Overview'));
    await tester.pumpAndSettle();
    expect(find.text('60,499 EGP').first, findsOneWidget);

    // Navigate back & check pagination + Account tab
    await tester.pageBack();
    await tester.pumpAndSettle();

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

    await tester.tap(find.text('Account'));
    await tester.pumpAndSettle();
    expect(find.text('Sign in to Zyntro'), findsOneWidget);
    final activeAccountIcon = tester.widget<Icon>(find.byIcon(Icons.person_rounded));
    expect(activeAccountIcon.color, ZyntroColors.primaryDark);
  });

  testWidgets('ProductDetailScreen shows ZyntroProductDetailSkeleton while delayed and renders PDP once resolved',
      (WidgetTester tester) async {
    final detailCompleter = Completer<http.Response>();
    final delayedHttpClient = MockClient((request) async {
      if (request.url.path == '/api/v1/products/galaxy-s25-ultra') {
        return detailCompleter.future;
      }
      return _handleMockRequest(request);
    });

    final apiClient = ZyntroApiClient(client: delayedHttpClient);
    final appState = AppState();

    await tester.pumpWidget(
      MaterialApp(
        home: ProductDetailScreen(
          slug: 'galaxy-s25-ultra',
          appState: appState,
          apiClient: apiClient,
        ),
      ),
    );
    await tester.pump();

    expect(find.byType(ZyntroProductDetailSkeleton), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);

    final resolvedResponse = await _handleMockRequest(
      http.Request('GET', Uri.parse('http://localhost:8080/api/v1/products/galaxy-s25-ultra')),
    );
    detailCompleter.complete(resolvedResponse);
    await tester.pumpAndSettle();

    expect(find.byType(ZyntroProductDetailSkeleton), findsNothing);
    expect(find.text('Galaxy S25 Ultra'), findsNWidgets(2));
    expect(find.text('54,999 EGP'), findsNWidgets(2));
    expect(find.text('Overview'), findsOneWidget);
    expect(find.text('Key features'), findsNWidgets(2));

    apiClient.close();
  });

  testWidgets('AuthScreen signs in with injected MockClient and updates AppState session',
      (WidgetTester tester) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/auth/login') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'accessToken': 'token-123',
              'refreshToken': 'refresh-123',
              'user': {
                'id': 'u-1',
                'fullName': 'Khaled Karam',
                'email': 'khaled@zyntro.app',
                'phone': null,
                'emailVerified': true,
                'phoneVerified': false,
              },
            },
            'timestamp': '2026-12-15T18:00:00Z',
          }),
          200,
        );
      }
      return _handleMockRequest(request);
    });

    final apiClient = ZyntroApiClient(client: mockClient);
    final appState = AppState();

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: AuthScreen(appState: appState, apiClient: apiClient),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.enterText(
      find.widgetWithText(TextField, 'Email address'),
      'khaled@zyntro.app',
    );
    await tester.enterText(
      find.widgetWithText(TextField, 'Password'),
      'secret123',
    );
    await tester.tap(find.text('Sign in'));
    await tester.pumpAndSettle();

    expect(appState.session?.fullName, 'Khaled Karam');
    expect(find.text('Khaled Karam'), findsOneWidget);

    apiClient.close();
  });

  testWidgets('ProductDetailScreen still renders when /reviews returns 500',
      (WidgetTester tester) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/products/galaxy-s25-ultra/reviews') {
        return http.Response(
          '{"success":false,"errorCode":"INTERNAL","message":"Reviews down"}',
          500,
        );
      }
      return _handleMockRequest(request);
    });

    final apiClient = ZyntroApiClient(client: mockClient);
    final appState = AppState();

    await tester.pumpWidget(
      MaterialApp(
        home: ProductDetailScreen(
          slug: 'galaxy-s25-ultra',
          appState: appState,
          apiClient: apiClient,
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Galaxy S25 Ultra'), findsNWidgets(2));
    await tester.tap(find.text('Reviews'));
    await tester.pumpAndSettle();
    expect(find.text('No reviews match this filter yet.'), findsOneWidget);

    apiClient.close();
  });

  testWidgets('ProductDetailScreen review sheet refreshes expired token on 401 and disposes controllers cleanly',
      (WidgetTester tester) async {
    var refreshCalls = 0;
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/auth/refresh') {
        refreshCalls++;
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'accessToken': 'fresh-access',
              'refreshToken': 'refresh-next',
              'user': {
                'id': 'u-1',
                'fullName': 'Karim Mansour',
                'email': 'karim@zyntro.app',
                'phone': null,
                'emailVerified': true,
                'phoneVerified': false,
              },
            },
            'timestamp': '2026-12-15T18:00:00Z',
          }),
          200,
        );
      }
      if (request.url.path == '/api/v1/products/galaxy-s25-ultra/reviews' &&
          request.method == 'POST') {
        final authHeader = request.headers['Authorization'];
        if (authHeader == 'Bearer expired-access') {
          return http.Response(
            '{"success":false,"errorCode":"UNAUTHORIZED","message":"Token expired"}',
            401,
          );
        }
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {
              'id': 'r-new',
              'productId': 'prod-1',
              'authorName': 'Karim Mansour',
              'rating': 5,
              'title': 'Crisp OLED',
              'comment': 'Great flagship.',
              'verifiedPurchase': false,
              'ownReview': true,
              'createdAt': '2026-12-15T19:00:00Z',
              'updatedAt': '2026-12-15T19:00:00Z',
            },
            'timestamp': '2026-12-15T19:00:00Z',
          }),
          201,
        );
      }
      return _handleMockRequest(request);
    });

    final apiClient = ZyntroApiClient(client: mockClient);
    final appState = AppState()
      ..setSession(
        const UserSession(
          accessToken: 'expired-access',
          refreshToken: 'refresh-ok',
          fullName: 'Karim Mansour',
          email: 'karim@zyntro.app',
          emailVerified: true,
          phoneVerified: false,
        ),
      );

    await tester.pumpWidget(
      MaterialApp(
        home: ProductDetailScreen(
          slug: 'galaxy-s25-ultra',
          appState: appState,
          apiClient: apiClient,
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Reviews'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Write review'));
    await tester.pumpAndSettle();

    await tester.enterText(find.widgetWithText(TextField, 'Headline'), 'Crisp OLED');
    await tester.enterText(find.widgetWithText(TextField, 'Your review'), 'Great flagship.');
    await tester.tap(find.text('Submit review'));
    await tester.pumpAndSettle();

    expect(refreshCalls, 1);
    expect(appState.session?.accessToken, 'fresh-access');
    expect(find.text('Submit review'), findsNothing);

    apiClient.close();
  });
}
