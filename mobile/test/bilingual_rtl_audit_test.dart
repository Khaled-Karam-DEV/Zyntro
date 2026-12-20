import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/network/zyntro_commerce_api.dart';
import 'package:zyntro_mobile/core/network/zyntro_payment_api.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/features/account/address_book_screen.dart';
import 'package:zyntro_mobile/features/auth/auth_screen.dart';
import 'package:zyntro_mobile/features/cart/cart_screen.dart';
import 'package:zyntro_mobile/features/comparison/presentation/comparison_screen.dart';
import 'package:zyntro_mobile/features/orders/order_detail_screen.dart';
import 'package:zyntro_mobile/features/orders/orders_screen.dart';
import 'package:zyntro_mobile/features/payment/installment_calculator_sheet.dart';
import 'package:zyntro_mobile/features/payment/payment_result_screen.dart';
import 'package:zyntro_mobile/features/payment/sandbox_payment_screen.dart';
import 'package:zyntro_mobile/features/payment/seller_offers_section.dart';

final _easternArabicDigits = RegExp(r'[\u0660-\u0669\u06F0-\u06F9]');

http.Response _jsonUtf8(Object body, [int status = 200]) => http.Response(
      jsonEncode(body),
      status,
      headers: {'content-type': 'application/json; charset=utf-8'},
    );

AppState _arabicAppState({bool signedIn = true}) {
  final state = AppState();
  state.toggleLocale(); // en -> ar
  if (signedIn) {
    state.setSession(
      const UserSession(
        accessToken: 'tok-test',
        fullName: 'أحمد حسن',
        email: 'ahmed@zyntro.eg',
        phone: '+201012345678',
        emailVerified: true,
        phoneVerified: false,
      ),
    );
  }
  return state;
}

Widget _rtlHost(Widget child) => MaterialApp(
      home: Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(body: child),
      ),
    );

void _expectNoEasternArabicDigits(WidgetTester tester) {
  for (final widget in tester.widgetList<Text>(find.byType(Text))) {
    final text = widget.data ?? widget.textSpan?.toPlainText() ?? '';
    expect(
      _easternArabicDigits.hasMatch(text),
      isFalse,
      reason: 'Found Eastern Arabic numeral in "$text"',
    );
  }
}

void main() {
  test('bilingual enum localization helpers map EN and AR statuses cleanly', () {
    expect(localizeOrderStatus('AWAITING_PAYMENT', isArabic: true), 'بانتظار الدفع');
    expect(localizeOrderStatus('PENDING_CONFIRMATION', isArabic: true), 'بانتظار التأكيد');
    expect(localizeOrderStatus('PAID_OUT_OF_STOCK', isArabic: true), 'مدفوع — نفد المخزون');
    expect(localizeOrderStatus('PAYMENT_EXPIRED', isArabic: true), 'انتهت مهلة الدفع');
    expect(localizeOrderStatus('PENDING_CONFIRMATION', isArabic: false), 'PENDING CONFIRMATION');

    expect(localizePaymentStatus('PAID', isArabic: true), 'مدفوع');
    expect(localizePaymentStatus('REFUND_REQUIRED', isArabic: true), 'يتطلب استرداداً');
    expect(localizePaymentStatus('FAILED', isArabic: false), 'FAILED');

    expect(localizePaymentMethod('COD', isArabic: true), 'الدفع عند الاستلام');
    expect(localizePaymentMethod('CARD', isArabic: true), 'بطاقة بنكية');
    expect(localizePaymentMethod('INSTALLMENT', isArabic: true), 'تقسيط شهري');
  });

  testWidgets('CartScreen renders Arabic RTL, Western digits, and LTR SKU/coupon tokens', (tester) async {
    final appState = _arabicAppState(signedIn: false);
    final api = ZyntroApiClient(
      client: MockClient((req) async {
        return _jsonUtf8({
          'success': true,
          'data': {
            'items': [
              {
                'productId': 'p1',
                'productSlug': 'airpods-4',
                'sku': 'MXP93-STD',
                'title': 'سماعة أبل إيربودز 4',
                'brandName': 'Apple',
                'sellerName': 'تك مارت مصر',
                'fulfilledByZyntro': true,
                'unitPrice': 10000,
                'quantity': 1,
                'availableQty': 5,
                'lineTotal': 10000,
                'inStock': true,
                'available': true,
                'heavyAppliance': false,
              }
            ],
            'totalQuantity': 1,
            'subtotal': 10000,
            'couponCode': 'WELCOME10',
            'discountTotal': 1000,
            'shippingFee': 0,
            'freeShipping': true,
            'grandTotal': 9000,
            'hasHeavyAppliance': false,
            'deliveryAvailable': true,
            'warnings': [],
          }
        });
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(_rtlHost(CartScreen(appState: appState, apiClient: api)));
    await tester.pumpAndSettle();

    expect(find.text('سلة التسوق (1)'), findsOneWidget);
    expect(find.text('SKU: MXP93-STD'), findsOneWidget);
    expect(
      tester.widget<Directionality>(
        find.ancestor(of: find.text('SKU: MXP93-STD'), matching: find.byType(Directionality)).first,
      ).textDirection,
      TextDirection.ltr,
    );
    expect(
      tester.widget<Directionality>(
        find.ancestor(of: find.text('WELCOME10 (-1,000)'), matching: find.byType(Directionality)).first,
      ).textDirection,
      TextDirection.ltr,
    );
    _expectNoEasternArabicDigits(tester);
  });

  testWidgets('OrdersScreen & OrderDetailScreen localize status/method without duplicate payment card', (tester) async {
    final appState = _arabicAppState();
    final api = ZyntroApiClient(
      client: MockClient((req) async {
        if (req.url.path.endsWith('/orders')) {
          return _jsonUtf8({
            'success': true,
            'data': {
              'items': [
                {
                  'id': 'ord-1',
                  'orderNumber': 'ZYN-2026-000123',
                  'status': 'PENDING_CONFIRMATION',
                  'fulfillmentType': 'HOME_DELIVERY',
                  'paymentMethod': 'INSTALLMENT',
                  'paymentStatus': 'PENDING',
                  'grandTotal': 42000,
                  'itemCount': 1,
                  'firstItemTitle': 'سامسونج جالاكسي S26 ألترا',
                  'createdAt': '2026-12-20T10:00:00Z',
                }
              ],
            }
          });
        }
        return _jsonUtf8({
          'success': true,
          'data': {
            'id': 'ord-1',
            'orderNumber': 'ZYN-2026-000123',
            'status': 'AWAITING_PAYMENT',
            'fulfillmentType': 'HOME_DELIVERY',
            'paymentMethod': 'INSTALLMENT',
            'paymentStatus': 'PENDING',
            'paymentProvider': 'SANDBOX',
            'shippingSummary': 'القاهرة، مدينة نصر',
            'subtotal': 42000,
            'discountTotal': 0,
            'shippingFee': 0,
            'grandTotal': 42000,
            'cancellable': true,
            'reservationExpiresAt': DateTime.now().toUtc().add(const Duration(minutes: 10)).toIso8601String(),
            'installmentPlan': {
              'planCode': 'VALU_12M_ZERO',
              'providerCode': 'VALU',
              'providerName': 'فاليو',
              'tenureMonths': 12,
              'monthlyAmount': 3500.00,
            },
            'items': [
              {
                'sku': 'SAM-S26U-512',
                'title': 'سامسونج جالاكسي S26 ألترا',
                'quantity': 1,
                'lineTotal': 42000,
                'sellerName': 'تك مارت مصر',
              }
            ],
          }
        });
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(_rtlHost(OrdersScreen(appState: appState, apiClient: api)));
    await tester.pumpAndSettle();
    expect(find.text('بانتظار التأكيد'), findsOneWidget);
    expect(find.text('ZYN-2026-000123'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);

    await tester.pumpWidget(
      MaterialApp(
        home: Directionality(
          textDirection: TextDirection.rtl,
          child: OrderDetailScreen(appState: appState, orderId: 'ord-1', apiClient: api),
        ),
      ),
    );
    await tester.pumpAndSettle();

    // Regression: duplicate _buildPaymentStatusCard removed.
    expect(find.text('تفاصيل الدفع'), findsOneWidget);
    expect(find.text('بانتظار الدفع'), findsOneWidget);
    expect(find.text('قيد الانتظار'), findsOneWidget);
    expect(find.text('تقسيط شهري'), findsOneWidget);
    expect(find.text('فاليو • 12 شهر •'), findsOneWidget);
    expect(
      tester.widget<Directionality>(
        find.ancestor(of: find.text('ZYN-2026-000123'), matching: find.byType(Directionality)).first,
      ).textDirection,
      TextDirection.ltr,
    );
    _expectNoEasternArabicDigits(tester);
  });

  testWidgets('Installment strip, sheet, seller offers, sandbox & result screens render Arabic RTL cleanly', (tester) async {
    final appState = _arabicAppState();
    const calc = InstallmentCalculationModel(
      principalAmount: 24000,
      currency: 'EGP',
      eligible: true,
      lowestMonthlyAmount: 2000,
      maxZeroInterestMonths: 12,
      availableTenures: [6, 12],
      plans: [
        InstallmentPlanModel(
          planCode: 'VALU_12M_ZERO',
          providerCode: 'VALU',
          providerName: 'فاليو',
          providerType: 'BNPL',
          tenureMonths: 12,
          zeroInterest: true,
          featured: true,
          annualInterestRate: 0,
          adminFeePct: 0,
          downPaymentPct: 0,
          downPayment: 0,
          financedPrincipal: 24000,
          adminFee: 0,
          interestTotal: 0,
          monthlyAmount: 2000,
          totalPayable: 24000,
          minAmount: 1000,
          maxAmount: 200000,
        ),
      ],
    );

    await tester.pumpWidget(
      _rtlHost(
        Column(
          children: [
            ProductInstallmentStrip(appState: appState, calculation: calc, onTap: () {}),
            Expanded(child: InstallmentCalculatorSheet(appState: appState, calculation: calc)),
          ],
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.byIcon(Icons.chevron_left_rounded), findsOneWidget);
    expect(find.text('12 شهر'), findsNWidgets(2));
    expect(find.text('0% فوائد'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);

    final api = ZyntroApiClient(
      client: MockClient((req) async {
        if (req.url.path.endsWith('/offers')) {
          return _jsonUtf8({
            'success': true,
            'data': {
              'productSlug': 'galaxy-s26',
              'lowestOfferPrice': 28999,
              'offers': [
                {
                  'id': 'o1',
                  'offerSku': 'SAM-S26-TM',
                  'sellerName': 'تك مارت مصر',
                  'sellerRating': 4.8,
                  'sellerReviewCount': 120,
                  'price': 28999,
                  'availableQty': 4,
                  'inStock': true,
                  'warrantyMonths': 24,
                  'fulfilledByZyntro': true,
                }
              ],
            }
          });
        }
        if (req.url.path.contains('/sandbox/sessions/')) {
          return _jsonUtf8({
            'success': true,
            'data': {
              'sessionId': 'sb-1',
              'orderId': 'ord-1',
              'orderNumber': 'ZYN-2026-000999',
              'paymentMethod': 'CARD',
              'amount': 28999,
              'currency': 'EGP',
              'status': 'PENDING',
              'expiresAt': DateTime.now().toUtc().add(const Duration(minutes: 10)).toIso8601String(),
            }
          });
        }
        return _jsonUtf8({
          'success': true,
          'data': {
            'orderId': 'ord-1',
            'orderNumber': 'ZYN-2026-000999',
            'orderStatus': 'PAID_OUT_OF_STOCK',
            'paymentStatus': 'REFUND_REQUIRED',
            'paymentMethod': 'INSTALLMENT',
            'grandTotal': 28999,
            'canRetryPayment': false,
            'installmentPlan': {
              'planCode': 'VALU_12M_ZERO',
              'providerCode': 'VALU',
              'providerName': 'فاليو',
              'tenureMonths': 12,
              'monthlyAmount': 2416.58,
            },
          }
        });
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(
      _rtlHost(SellerOffersSection(appState: appState, productSlug: 'galaxy-s26', apiClient: api)),
    );
    await tester.pumpAndSettle();
    expect(find.text('من '), findsOneWidget);
    expect(find.text('ضمان 24 شهر'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);

    await tester.pumpWidget(
      MaterialApp(
        home: Directionality(
          textDirection: TextDirection.rtl,
          child: SandboxPaymentScreen(appState: appState, sessionId: 'sb-1', apiClient: api),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('بطاقة بنكية'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);

    await tester.pumpWidget(
      MaterialApp(
        home: Directionality(
          textDirection: TextDirection.rtl,
          child: PaymentResultScreen(appState: appState, orderId: 'ord-1', apiClient: api),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.textContaining('يتطلب استرداداً'), findsOneWidget);
    expect(find.textContaining('12 شهر'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);
  });

  testWidgets('AddressBookScreen & AuthScreen render fully translated Arabic UI with mirrored icons & LTR fields', (tester) async {
    final appState = _arabicAppState(signedIn: true);
    final api = ZyntroApiClient(
      client: MockClient((req) async {
        if (req.url.path.endsWith('/addresses')) {
          return _jsonUtf8({'success': true, 'data': []});
        }
        return _jsonUtf8({
          'success': true,
          'data': {
            'governorates': [
              {
                'code': 'CAI',
                'name': 'القاهرة',
                'zones': [
                  {
                    'id': 'z1',
                    'code': 'NASR',
                    'name': 'مدينة نصر',
                    'governorateCode': 'CAI',
                    'governorateName': 'القاهرة',
                    'baseShippingFee': 50,
                    'minEtaDays': 1,
                    'maxEtaDays': 2,
                    'homeDeliverySupported': true,
                    'codSupported': true,
                  }
                ],
              }
            ],
          }
        });
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(
      MaterialApp(
        home: Directionality(
          textDirection: TextDirection.rtl,
          child: AddressBookScreen(appState: appState, apiClient: api),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('رقم الهاتف (+2010XXXXXXXX)'), findsOneWidget);
    expect(find.text('التسمية (المنزل / العمل)'), findsOneWidget);
    _expectNoEasternArabicDigits(tester);

    appState.setSession(null);
    await tester.pumpWidget(_rtlHost(AuthScreen(appState: appState, apiClient: api)));
    await tester.pumpAndSettle();
    expect(find.text('البريد الإلكتروني'), findsOneWidget);
    expect(find.text('كلمة المرور'), findsOneWidget);
    expect(find.text('تسجيل الدخول'), findsOneWidget);

    appState.setSession(
      const UserSession(
        accessToken: 'tok',
        fullName: 'أحمد حسن',
        email: 'ahmed@zyntro.eg',
        emailVerified: true,
        phoneVerified: false,
      ),
    );
    await tester.pumpWidget(_rtlHost(AuthScreen(appState: appState, apiClient: api)));
    await tester.pumpAndSettle();
    expect(find.text('البريد موثّق'), findsOneWidget);
    expect(find.text('الهاتف غير موثّق'), findsOneWidget);
    expect(find.byIcon(Icons.chevron_left_rounded), findsNWidgets(3));
    expect(
      tester.widget<Directionality>(
        find.ancestor(of: find.text('ahmed@zyntro.eg'), matching: find.byType(Directionality)).first,
      ).textDirection,
      TextDirection.ltr,
    );
    _expectNoEasternArabicDigits(tester);
  });

  testWidgets('ComparisonScreen isolates model/specs LTR and droppedSlugs LTR in Arabic RTL', (tester) async {
    final appState = _arabicAppState(signedIn: false);
    final api = ZyntroApiClient(
      client: MockClient((req) async {
        return _jsonUtf8({
          'success': true,
          'data': {
            'products': [
              {
                'id': 'p1',
                'slug': 'galaxy-s26',
                'name': 'سامسونج جالاكسي S26',
                'brandName': 'Samsung',
                'categorySlug': 'phones',
                'categoryName': 'هواتف',
                'modelNumber': 'SM-S928B',
                'minPrice': 55000,
                'inStock': true,
              },
              {
                'id': 'p2',
                'slug': 'iphone-16',
                'name': 'أبل آيفون 16',
                'brandName': 'Apple',
                'categorySlug': 'phones',
                'categoryName': 'هواتف',
                'modelNumber': 'MYEA3',
                'minPrice': 52000,
                'inStock': true,
              },
            ],
            'droppedSlugs': ['old-phone-slug'],
            'categoryMismatchWarning': false,
            'specGroups': [
              {
                'groupLabel': 'الأداء',
                'rows': [
                  {
                    'key': 'ram',
                    'label': 'الذاكرة العشوائية',
                    'hasDifference': true,
                    'values': [
                      {'display': '16 GB RAM', 'missing': false},
                      {'display': '8 GB RAM', 'missing': false},
                    ],
                  }
                ],
              }
            ],
          }
        });
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(
      MaterialApp(
        home: Directionality(
          textDirection: TextDirection.rtl,
          child: ComparisonScreen(
            appState: appState,
            apiClient: api,
            initialSlugs: const ['galaxy-s26', 'iphone-16'],
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('مقارنة المنتجات'), findsOneWidget);
    expect(find.text('old-phone-slug'), findsOneWidget);
    for (final token in ['SM-S928B', '16 GB RAM', 'old-phone-slug']) {
      expect(
        tester.widget<Directionality>(
          find.ancestor(of: find.text(token), matching: find.byType(Directionality)).first,
        ).textDirection,
        TextDirection.ltr,
        reason: '$token must stay LTR inside Arabic RTL',
      );
    }
    _expectNoEasternArabicDigits(tester);
  });
}
