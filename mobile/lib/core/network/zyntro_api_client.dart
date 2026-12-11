import 'dart:convert';
import 'package:http/http.dart' as http;
import '../state/app_state.dart';

class ApiException implements Exception {
  ApiException(this.errorCode, this.message);
  final String errorCode;
  final String message;

  @override
  String toString() => message;
}

class ZyntroApiClient {
  ZyntroApiClient({this.baseUrl = 'http://localhost:8080', http.Client? client})
      : _client = client ?? http.Client();

  final String baseUrl;
  final http.Client _client;

  Future<Map<String, dynamic>> _post(
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) async {
    final uri = Uri.parse('$baseUrl$path');
    final response = await _client
        .post(
          uri,
          headers: {
            'Content-Type': 'application/json',
            if (token != null) 'Authorization': 'Bearer $token',
          },
          body: jsonEncode(body),
        )
        .timeout(const Duration(seconds: 15));

    final Map<String, dynamic> decoded;
    try {
      decoded = jsonDecode(response.body) as Map<String, dynamic>;
    } catch (_) {
      throw ApiException('NETWORK_ERROR', 'Unable to parse server response.');
    }
    if (response.statusCode < 200 ||
        response.statusCode >= 300 ||
        decoded['success'] != true) {
      throw ApiException(
        (decoded['errorCode'] as String?) ?? 'REQUEST_FAILED',
        (decoded['message'] as String?) ?? 'Request failed',
      );
    }
    return decoded;
  }

  void close() => _client.close();

  Future<UserSession> loginWithEmail(String email, String password) async {
    final res = await _post('/api/v1/auth/login', {
      'email': email.trim(),
      'password': password,
    });
    return _sessionFromAuth(res['data'] as Map<String, dynamic>);
  }

  Future<void> logout(String token) async {
    await _post('/api/v1/auth/logout', {}, token: token);
  }

  Future<void> register({
    required String fullName,
    required String email,
    String? phone,
    required String password,
  }) async {
    await _post('/api/v1/auth/register', {
      'fullName': fullName.trim(),
      'email': email.trim(),
      if (phone != null && phone.trim().isNotEmpty) 'phone': phone.trim(),
      'password': password,
    });
  }

  Future<void> resendVerificationEmail(String email) async {
    await _post('/api/v1/auth/email/resend', {'email': email.trim()});
  }

  Future<void> sendLoginOtp(String phone) async {
    await _post('/api/v1/auth/otp/login/send', {'phone': phone.trim()});
  }

  Future<UserSession> verifyLoginOtp(String phone, String code) async {
    final res = await _post('/api/v1/auth/otp/login/verify', {
      'phone': phone.trim(),
      'code': code.trim(),
    });
    return _sessionFromAuth(res['data'] as Map<String, dynamic>);
  }

  Future<void> sendPhoneVerificationOtp(String token, String phone) async {
    await _post('/api/v1/verification/phone/send', {'phone': phone.trim()}, token: token);
  }

  Future<UserSession> verifyPhoneOtp(String token, String phone, String code) async {
    final res = await _post(
      '/api/v1/verification/phone/verify',
      {'phone': phone.trim(), 'code': code.trim()},
      token: token,
    );
    final user = res['data'] as Map<String, dynamic>;
    return UserSession(
      accessToken: token,
      fullName: user['fullName'] as String,
      email: user['email'] as String,
      phone: user['phone'] as String?,
      emailVerified: user['emailVerified'] as bool? ?? false,
      phoneVerified: user['phoneVerified'] as bool? ?? false,
    );
  }

  UserSession _sessionFromAuth(Map<String, dynamic> data) {
    final user = data['user'] as Map<String, dynamic>;
    return UserSession(
      accessToken: data['accessToken'] as String,
      fullName: user['fullName'] as String,
      email: user['email'] as String,
      phone: user['phone'] as String?,
      emailVerified: user['emailVerified'] as bool? ?? false,
      phoneVerified: user['phoneVerified'] as bool? ?? false,
    );
  }
}
