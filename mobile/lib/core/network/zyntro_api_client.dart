import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import '../../data/mock_catalog.dart';
import '../state/app_state.dart';

class MegaMenuNodeItem {
  const MegaMenuNodeItem({
    required this.id,
    required this.slug,
    required this.name,
    required this.iconKey,
    required this.itemCount,
    required this.children,
  });

  final String id;
  final String slug;
  final String name;
  final String iconKey;
  final int itemCount;
  final List<MegaMenuNodeItem> children;

  factory MegaMenuNodeItem.fromJson(Map<String, dynamic> json) {
    final rawChildren = json['children'] as List<dynamic>? ?? const [];
    return MegaMenuNodeItem(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      iconKey: (json['iconKey'] as String?) ?? 'smartphone',
      itemCount: (json['itemCount'] as num?)?.toInt() ?? 0,
      children: rawChildren
          .whereType<Map<String, dynamic>>()
          .map(MegaMenuNodeItem.fromJson)
          .toList(),
    );
  }
}

class PagedProductsResult {
  const PagedProductsResult({
    required this.items,
    required this.page,
    required this.size,
    required this.totalItems,
    required this.totalPages,
    required this.hasNext,
    required this.hasPrevious,
  });

  final List<ProductModel> items;
  final int page;
  final int size;
  final int totalItems;
  final int totalPages;
  final bool hasNext;
  final bool hasPrevious;
}

class CatalogBrandItem {
  const CatalogBrandItem({
    required this.id,
    required this.slug,
    required this.name,
    this.officialWarranty,
    required this.featured,
  });

  final String id;
  final String slug;
  final String name;
  final String? officialWarranty;
  final bool featured;

  factory CatalogBrandItem.fromJson(Map<String, dynamic> json) {
    return CatalogBrandItem(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      officialWarranty: json['officialWarranty'] as String?,
      featured: json['featured'] as bool? ?? false,
    );
  }
}

class CatalogSpecField {
  const CatalogSpecField({
    required this.key,
    required this.label,
    required this.dataType,
    this.unit,
    required this.filterable,
    required this.requiredField,
  });

  final String key;
  final String label;
  final String dataType;
  final String? unit;
  final bool filterable;
  final bool requiredField;

  factory CatalogSpecField.fromJson(Map<String, dynamic> json) {
    return CatalogSpecField(
      key: (json['key'] as String?) ?? '',
      label: (json['label'] as String?) ?? '',
      dataType: (json['dataType'] as String?) ?? 'TEXT',
      unit: json['unit'] as String?,
      filterable: json['filterable'] as bool? ?? false,
      requiredField: json['required'] as bool? ?? false,
    );
  }
}

class CatalogSpecTemplate {
  const CatalogSpecTemplate({
    required this.id,
    required this.slug,
    required this.name,
    required this.schemaVersion,
    required this.fields,
  });

  final String id;
  final String slug;
  final String name;
  final int schemaVersion;
  final List<CatalogSpecField> fields;

  factory CatalogSpecTemplate.fromJson(Map<String, dynamic> json) {
    final rawFields = json['fields'] as List<dynamic>? ?? const [];
    return CatalogSpecTemplate(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      schemaVersion: (json['schemaVersion'] as num?)?.toInt() ?? 1,
      fields: rawFields
          .whereType<Map<String, dynamic>>()
          .map(CatalogSpecField.fromJson)
          .toList(),
    );
  }
}

class CatalogCategoryDetail {
  const CatalogCategoryDetail({
    required this.id,
    required this.slug,
    required this.canonicalSlug,
    required this.name,
    this.resolvedSpecTemplate,
    this.inheritedFromCategorySlug,
    required this.brands,
  });

  final String id;
  final String slug;
  final String canonicalSlug;
  final String name;
  final CatalogSpecTemplate? resolvedSpecTemplate;
  final String? inheritedFromCategorySlug;
  final List<CatalogBrandItem> brands;

  factory CatalogCategoryDetail.fromJson(Map<String, dynamic> json) {
    final rawTemplate = json['resolvedSpecTemplate'] as Map<String, dynamic>?;
    final rawBrands = json['brands'] as List<dynamic>? ?? const [];
    return CatalogCategoryDetail(
      id: (json['id'] as String?) ?? '',
      slug: (json['slug'] as String?) ?? '',
      canonicalSlug: (json['canonicalSlug'] as String?) ?? '',
      name: (json['name'] as String?) ?? '',
      resolvedSpecTemplate:
          rawTemplate == null ? null : CatalogSpecTemplate.fromJson(rawTemplate),
      inheritedFromCategorySlug: json['inheritedFromCategorySlug'] as String?,
      brands: rawBrands
          .whereType<Map<String, dynamic>>()
          .map(CatalogBrandItem.fromJson)
          .toList(),
    );
  }
}

class ApiException implements Exception {
  ApiException(this.errorCode, this.message);
  final String errorCode;
  final String message;

  @override
  String toString() => message;
}

class ZyntroApiClient {
  ZyntroApiClient({
    this.baseUrl = const String.fromEnvironment(
      'API_BASE_URL',
      defaultValue: 'http://localhost:8080',
    ),
    http.Client? client,
  }) : _client = client ?? http.Client() {
    if (kReleaseMode && !baseUrl.startsWith('https://')) {
      throw StateError('Release builds must use an HTTPS API_BASE_URL');
    }
  }

  final String baseUrl;
  final http.Client _client;

  Future<Map<String, dynamic>> _post(
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) async {
    final uri = Uri.parse('$baseUrl$path');
    final http.Response response;
    try {
      response = await _client
          .post(
            uri,
            headers: {
              'Content-Type': 'application/json',
              if (token != null) 'Authorization': 'Bearer $token',
            },
            body: jsonEncode(body),
          )
          .timeout(const Duration(seconds: 15));
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on SocketException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }

    return _decodeEnvelope(response);
  }

  Map<String, dynamic> _decodeEnvelope(http.Response response) {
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

  Future<void> logout(String token, {String? refreshToken}) async {
    if (refreshToken != null && refreshToken.isNotEmpty) {
      await _post('/api/v1/auth/logout', {'refreshToken': refreshToken}, token: token);
    } else {
      await _post('/api/v1/auth/logout-all', {}, token: token);
    }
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

  Future<Map<String, dynamic>> _get(String path) async {
    final uri = Uri.parse('$baseUrl$path');
    final http.Response response;
    try {
      response = await _client
          .get(uri)
          .timeout(const Duration(seconds: 8));
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on SocketException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }

    return _decodeEnvelope(response);
  }

  Future<List<MegaMenuNodeItem>> fetchMegaMenu(String locale) async {
    final res = await _get('/api/v1/mega-menu?locale=${Uri.encodeQueryComponent(locale)}');
    final list = res['data'] as List<dynamic>? ?? const [];
    return list
        .whereType<Map<String, dynamic>>()
        .map(MegaMenuNodeItem.fromJson)
        .toList();
  }

  Future<List<CatalogBrandItem>> fetchCatalogBrands({
    String? categorySlug,
    required String locale,
  }) async {
    final hasCategory = categorySlug != null && categorySlug.isNotEmpty && categorySlug != 'all';
    final query = hasCategory
        ? 'category=${Uri.encodeQueryComponent(categorySlug)}&locale=${Uri.encodeQueryComponent(locale)}'
        : 'locale=${Uri.encodeQueryComponent(locale)}';
    final res = await _get('/api/v1/catalog/brands?$query');
    final list = res['data'] as List<dynamic>? ?? const [];
    return list
        .whereType<Map<String, dynamic>>()
        .map(CatalogBrandItem.fromJson)
        .toList();
  }

  Future<CatalogCategoryDetail> fetchCategoryDetail({
    required String slug,
    required String locale,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/catalog/categories/$safeSlug?locale=${Uri.encodeQueryComponent(locale)}',
    );
    return CatalogCategoryDetail.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<PagedProductsResult> fetchCategoryItems({
    required String slug,
    required String locale,
    int page = 0,
    int size = 12,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/categories/$safeSlug/items?locale=${Uri.encodeQueryComponent(locale)}&page=$page&size=$size',
    );
    final data = res['data'] as Map<String, dynamic>;
    final rawItems = data['items'] as List<dynamic>? ?? const [];
    final items = rawItems.whereType<Map<String, dynamic>>().map((item) {
      final dealPrice = (item['dealPrice'] as num?)?.toInt() ?? 0;
      final originalPrice = (item['originalPrice'] as num?)?.toInt();
      final discountPercent = (item['discountPercent'] as num?)?.toInt() ?? 0;
      final title = (item['title'] as String?) ?? '';
      return ProductModel(
        id: (item['id'] as String?) ?? '',
        titleEn: title,
        titleAr: title,
        brand: (item['brand'] as String?) ?? '',
        specChip: (item['specSummary'] as String?) ?? '',
        priceEgp: dealPrice,
        oldPriceEgp:
            (originalPrice != null && originalPrice > dealPrice) ? originalPrice : null,
        monthlyInstallmentEgp: (item['monthlyInstallment'] as num?)?.toInt() ?? 0,
        rating: (item['rating'] as num?)?.toDouble() ?? 4.8,
        badgeEn: discountPercent > 0 ? '-$discountPercent%' : null,
        badgeAr: discountPercent > 0 ? '-$discountPercent%' : null,
        kind: _parseHardwareKind((item['iconKey'] as String?) ?? 'smartphone'),
      );
    }).toList();

    return PagedProductsResult(
      items: items,
      page: (data['page'] as num?)?.toInt() ?? page,
      size: (data['size'] as num?)?.toInt() ?? size,
      totalItems: (data['totalItems'] as num?)?.toInt() ?? items.length,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
      hasNext: data['hasNext'] as bool? ?? false,
      hasPrevious: data['hasPrevious'] as bool? ?? false,
    );
  }

  HardwareKind _parseHardwareKind(String key) {
    for (final kind in HardwareKind.values) {
      if (kind.name == key) return kind;
    }
    return HardwareKind.smartphone;
  }

  UserSession _sessionFromAuth(Map<String, dynamic> data) {
    final user = data['user'] as Map<String, dynamic>;
    return UserSession(
      accessToken: data['accessToken'] as String,
      refreshToken: data['refreshToken'] as String?,
      fullName: user['fullName'] as String,
      email: user['email'] as String,
      phone: user['phone'] as String?,
      emailVerified: user['emailVerified'] as bool? ?? false,
      phoneVerified: user['phoneVerified'] as bool? ?? false,
    );
  }
}
