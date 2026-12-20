import '../state/app_state.dart';
import 'zyntro_api_client.dart';

class OAuthProvidersModel {
  const OAuthProvidersModel({
    required this.googleEnabled,
    required this.appleEnabled,
    this.googleClientId,
    this.appleServiceId,
  });

  final bool googleEnabled;
  final bool appleEnabled;
  final String? googleClientId;
  final String? appleServiceId;

  static const OAuthProvidersModel disabled = OAuthProvidersModel(
    googleEnabled: false,
    appleEnabled: false,
  );

  /// Enforces Apple App Store Guideline 4.8: on iOS, Google Sign-In must never
  /// be presented unless Sign in with Apple is also offered.
  bool showGoogleButton({required bool isIos}) {
    if (!googleEnabled) return false;
    return !isIos || appleEnabled;
  }

  bool get showAppleButton => appleEnabled;

  factory OAuthProvidersModel.fromJson(Map<String, dynamic> json) {
    return OAuthProvidersModel(
      googleEnabled: json['googleEnabled'] as bool? ?? false,
      appleEnabled: json['appleEnabled'] as bool? ?? false,
      googleClientId: json['googleClientId'] as String?,
      appleServiceId: json['appleServiceId'] as String?,
    );
  }
}

extension ZyntroAuthApi on ZyntroApiClient {
  Future<OAuthProvidersModel> fetchOAuthProviders() async {
    final res = await sendCommerceRequest('GET', '/api/v1/auth/oauth/providers');
    final data = res['data'];
    if (data is Map<String, dynamic>) {
      return OAuthProvidersModel.fromJson(data);
    }
    return OAuthProvidersModel.disabled;
  }

  Future<UserSession> exchangeOAuthToken({
    required String provider,
    required String idToken,
    String? nonce,
    String? fullName,
  }) async {
    final res = await sendCommerceRequest(
      'POST',
      '/api/v1/auth/oauth/exchange',
      body: <String, dynamic>{
        'provider': provider.toUpperCase(),
        'idToken': idToken,
        if (nonce != null && nonce.isNotEmpty) 'nonce': nonce,
        if (fullName != null && fullName.trim().isNotEmpty) 'fullName': fullName.trim(),
      },
    );
    final data = res['data'] as Map<String, dynamic>;
    final user = data['user'] as Map<String, dynamic>;
    return UserSession(
      accessToken: data['accessToken'] as String,
      refreshToken: data['refreshToken'] as String?,
      fullName: (user['fullName'] as String?) ?? '',
      email: (user['email'] as String?) ?? '',
      phone: user['phone'] as String?,
      emailVerified: user['emailVerified'] as bool? ?? false,
      phoneVerified: user['phoneVerified'] as bool? ?? false,
    );
  }

  Future<void> deleteMyAccount(AppState appState) async {
    await runWithRefresh<void>(
      appState,
      (token) async {
        await sendCommerceRequest('DELETE', '/api/v1/users/me', token: token);
      },
    );
    appState.setSession(null);
    appState.setCartCount(0);
    appState.setWishlistProductIds(const <String>[]);
  }
}
