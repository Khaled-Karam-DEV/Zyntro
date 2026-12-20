import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:zyntro_mobile/core/network/zyntro_api_client.dart';
import 'package:zyntro_mobile/core/network/zyntro_auth_api.dart';
import 'package:zyntro_mobile/core/routing/deep_link_router.dart';
import 'package:zyntro_mobile/core/state/app_state.dart';
import 'package:zyntro_mobile/core/storage/secure_session_storage.dart';
import 'package:zyntro_mobile/features/auth/auth_screen.dart';
import 'package:zyntro_mobile/features/auth/social_auth_section.dart';

void main() {
  test('AppState persists and clears session via SessionStorage', () async {
    final storage = MemorySessionStorage();
    final state1 = AppState(sessionStorage: storage);
    const session = UserSession(
      accessToken: 'acc-1',
      refreshToken: 'ref-1',
      fullName: 'Sara Adel',
      email: 'sara@example.com',
      emailVerified: true,
      phoneVerified: false,
    );

    state1.setSession(session);
    await Future<void>.delayed(Duration.zero);

    final state2 = AppState(sessionStorage: storage);
    await state2.hydrateFromStorage();
    expect(state2.session?.email, 'sara@example.com');
    expect(state2.session?.accessToken, 'acc-1');

    state2.setSession(null);
    await Future<void>.delayed(Duration.zero);

    final state3 = AppState(sessionStorage: storage);
    await state3.hydrateFromStorage();
    expect(state3.session, isNull);
  });

  test('DeepLinkRouter parses valid links and rejects unsafe schemes or bad slugs', () {
    final p1 = DeepLinkRouter.parse('zyntro://products/samsung-galaxy-s26-ultra');
    expect(p1?.kind, DeepLinkKind.product);
    expect(p1?.value, 'samsung-galaxy-s26-ultra');

    final p2 = DeepLinkRouter.parse('https://zyntro.app/products/lg-oled-c4');
    expect(p2?.kind, DeepLinkKind.product);
    expect(p2?.value, 'lg-oled-c4');

    final s1 = DeepLinkRouter.parse('zyntro://search?q=oled');
    expect(s1?.kind, DeepLinkKind.search);
    expect(s1?.value, 'oled');

    final o1 = DeepLinkRouter.parse('https://zyntro.app/orders/11111111-2222-3333-4444-555555555555');
    expect(o1?.kind, DeepLinkKind.order);

    expect(DeepLinkRouter.parse('javascript:alert(1)'), isNull);
    expect(DeepLinkRouter.parse('zyntro://products/invalid_slug!!'), isNull);
    expect(DeepLinkRouter.parse('zyntro://orders/not-a-uuid'), isNull);
  });

  testWidgets('SocialAuthSection enforces Apple Guideline 4.8 parity on iOS', (tester) async {
    const googleOnly = OAuthProvidersModel(
      googleEnabled: true,
      appleEnabled: false,
      googleClientId: 'g-id',
    );
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SocialAuthSection(
            providers: googleOnly,
            isArabic: false,
            isIos: true,
            loading: false,
            onGoogleTap: () {},
            onAppleTap: () {},
          ),
        ),
      ),
    );
    expect(find.text('Continue with Google'), findsNothing);

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SocialAuthSection(
            providers: googleOnly,
            isArabic: false,
            isIos: false,
            loading: false,
            onGoogleTap: () {},
            onAppleTap: () {},
          ),
        ),
      ),
    );
    expect(find.text('Continue with Google'), findsOneWidget);

    const both = OAuthProvidersModel(
      googleEnabled: true,
      appleEnabled: true,
      googleClientId: 'g-id',
      appleServiceId: 'a-id',
    );
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: SocialAuthSection(
            providers: both,
            isArabic: false,
            isIos: true,
            loading: false,
            onGoogleTap: () {},
            onAppleTap: () {},
          ),
        ),
      ),
    );
    expect(find.text('Continue with Apple'), findsOneWidget);
    expect(find.text('Continue with Google'), findsOneWidget);
  });

  testWidgets('AuthScreen Delete Account calls DELETE /api/v1/users/me and clears storage', (tester) async {
    var deletedCalled = false;
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/auth/oauth/providers') {
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {'googleEnabled': false, 'appleEnabled': false},
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      if (request.method == 'DELETE' && request.url.path == '/api/v1/users/me') {
        deletedCalled = true;
        return http.Response(
          jsonEncode({'success': true, 'data': null}),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      return http.Response(jsonEncode({'success': false}), 404);
    });

    final storage = MemorySessionStorage();
    final appState = AppState(sessionStorage: storage);
    appState.setSession(
      const UserSession(
        accessToken: 'acc-live',
        refreshToken: 'ref-live',
        fullName: 'Karim Nabil',
        email: 'karim@example.com',
        emailVerified: true,
        phoneVerified: true,
      ),
    );
    final api = ZyntroApiClient(client: mockClient);

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: AuthScreen(appState: appState, apiClient: api),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Privacy Policy'), findsOneWidget);
    expect(find.text('Terms of Service'), findsOneWidget);

    await tester.tap(find.text('Delete account'));
    await tester.pumpAndSettle();
    expect(find.text('Confirm account deletion'), findsOneWidget);

    await tester.tap(find.text('Delete account').last);
    await tester.pumpAndSettle();

    expect(deletedCalled, isTrue);
    expect(appState.session, isNull);
    expect(await storage.readSession(), isNull);
    api.close();
  });

  test('AppState.hydrationComplete waits for async storage load', () async {
    final delayed = MemorySessionStorage();
    await delayed.writeSession(
      const UserSession(
        accessToken: 'acc-hydrated',
        fullName: 'Hydrated Buyer',
        email: 'hydrated@example.com',
        emailVerified: true,
        phoneVerified: true,
      ),
    );
    final state = AppState(sessionStorage: delayed);
    var resolved = false;
    final waitFuture = state.hydrationComplete.then((_) => resolved = true);
    expect(resolved, isFalse);

    await state.hydrateFromStorage();
    await waitFuture;
    expect(resolved, isTrue);
    expect(state.session?.email, 'hydrated@example.com');
  });
}
