import 'dart:convert';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import '../state/app_state.dart';

abstract class SessionStorage {
  Future<UserSession?> readSession();
  Future<void> writeSession(UserSession session);
  Future<void> clearSession();
  Future<String?> readGuestCartToken();
  Future<void> writeGuestCartToken(String token);
}

class MemorySessionStorage implements SessionStorage {
  UserSession? _session;
  String? _guestCartToken;

  @override
  Future<UserSession?> readSession() async => _session;

  @override
  Future<void> writeSession(UserSession session) async {
    _session = session;
  }

  @override
  Future<void> clearSession() async {
    _session = null;
  }

  @override
  Future<String?> readGuestCartToken() async => _guestCartToken;

  @override
  Future<void> writeGuestCartToken(String token) async {
    _guestCartToken = token;
  }
}

class FlutterSecureSessionStorage implements SessionStorage {
  FlutterSecureSessionStorage({FlutterSecureStorage? storage})
      : _storage = storage ??
            const FlutterSecureStorage(
              aOptions: AndroidOptions(),
              iOptions: IOSOptions(
                accessibility: KeychainAccessibility.first_unlock_this_device,
              ),
            );

  static const String _sessionKey = 'zyntro_user_session_v1';
  static const String _guestCartKey = 'zyntro_guest_cart_token_v1';

  final FlutterSecureStorage _storage;

  @override
  Future<UserSession?> readSession() async {
    try {
      final raw = await _storage.read(key: _sessionKey);
      if (raw == null || raw.isEmpty) return null;
      final decoded = jsonDecode(raw) as Map<String, dynamic>;
      final accessToken = decoded['accessToken'] as String?;
      final email = decoded['email'] as String?;
      final fullName = decoded['fullName'] as String?;
      if (accessToken == null ||
          accessToken.isEmpty ||
          email == null ||
          fullName == null) {
        await clearSession();
        return null;
      }
      return UserSession(
        accessToken: accessToken,
        refreshToken: decoded['refreshToken'] as String?,
        fullName: fullName,
        email: email,
        phone: decoded['phone'] as String?,
        emailVerified: decoded['emailVerified'] as bool? ?? false,
        phoneVerified: decoded['phoneVerified'] as bool? ?? false,
      );
    } catch (_) {
      return null;
    }
  }

  @override
  Future<void> writeSession(UserSession session) async {
    try {
      final payload = jsonEncode(<String, dynamic>{
        'accessToken': session.accessToken,
        'refreshToken': session.refreshToken,
        'fullName': session.fullName,
        'email': session.email,
        'phone': session.phone,
        'emailVerified': session.emailVerified,
        'phoneVerified': session.phoneVerified,
      });
      await _storage.write(key: _sessionKey, value: payload);
    } catch (_) {
      // Never crash authentication flow if secure keystore is temporarily unavailable.
    }
  }

  @override
  Future<void> clearSession() async {
    try {
      await _storage.delete(key: _sessionKey);
    } catch (_) {}
  }

  @override
  Future<String?> readGuestCartToken() async {
    try {
      final token = await _storage.read(key: _guestCartKey);
      return (token != null && token.isNotEmpty) ? token : null;
    } catch (_) {
      return null;
    }
  }

  @override
  Future<void> writeGuestCartToken(String token) async {
    try {
      await _storage.write(key: _guestCartKey, value: token);
    } catch (_) {}
  }
}
