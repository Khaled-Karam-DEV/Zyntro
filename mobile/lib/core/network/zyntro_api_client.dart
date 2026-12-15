import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import '../../data/mock_catalog.dart';
import '../state/app_state.dart';

String formatEgp(num amount) {
  final intVal = amount.round();
  final digits = intVal.abs().toString();
  final buf = StringBuffer();
  for (var i = 0; i < digits.length; i++) {
    if (i > 0 && (digits.length - i) % 3 == 0) {
      buf.write(',');
    }
    buf.write(digits[i]);
  }
  return intVal < 0 ? '-${buf.toString()}' : buf.toString();
}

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

class ProductMediaModel {
  const ProductMediaModel({
    required this.objectKey,
    required this.url,
    this.alt,
    required this.sortOrder,
    required this.primary,
  });

  final String objectKey;
  final String url;
  final String? alt;
  final int sortOrder;
  final bool primary;
}

class VariantOptionModel {
  const VariantOptionModel({required this.name, required this.value});
  final String name;
  final String value;

  factory VariantOptionModel.fromJson(Map<String, dynamic> json) {
    return VariantOptionModel(
      name: (json['name'] as String?) ?? '',
      value: (json['value'] as String?) ?? '',
    );
  }
}

class ProductVariantModel {
  const ProductVariantModel({
    required this.id,
    required this.sku,
    this.label,
    required this.options,
    required this.price,
    this.compareAtPrice,
    this.discountPercent,
    required this.stockQuantity,
    required this.inStock,
    required this.defaultVariant,
    required this.imageKeys,
  });

  final String id;
  final String sku;
  final String? label;
  final List<VariantOptionModel> options;
  final double price;
  final double? compareAtPrice;
  final int? discountPercent;
  final int stockQuantity;
  final bool inStock;
  final bool defaultVariant;
  final List<String> imageKeys;

  factory ProductVariantModel.fromJson(Map<String, dynamic> json) {
    final rawOptions = json['options'] as List<dynamic>? ?? const [];
    final rawImgKeys = json['imageKeys'] as List<dynamic>? ?? const [];
    return ProductVariantModel(
      id: (json['id'] as String?) ?? '',
      sku: (json['sku'] as String?) ?? '',
      label: json['label'] as String?,
      options: rawOptions
          .whereType<Map<String, dynamic>>()
          .map(VariantOptionModel.fromJson)
          .toList(),
      price: (json['price'] as num?)?.toDouble() ?? 0.0,
      compareAtPrice: (json['compareAtPrice'] as num?)?.toDouble(),
      discountPercent: (json['discountPercent'] as num?)?.toInt(),
      stockQuantity: (json['stockQuantity'] as num?)?.toInt() ?? 0,
      inStock: json['inStock'] as bool? ?? false,
      defaultVariant: json['defaultVariant'] as bool? ?? false,
      imageKeys: rawImgKeys.map((e) => e.toString()).toList(),
    );
  }
}

class ProductSpecEntryModel {
  const ProductSpecEntryModel({
    required this.key,
    required this.label,
    required this.displayValue,
    this.unit,
  });

  final String key;
  final String label;
  final String displayValue;
  final String? unit;

  factory ProductSpecEntryModel.fromJson(Map<String, dynamic> json) {
    return ProductSpecEntryModel(
      key: (json['key'] as String?) ?? '',
      label: (json['label'] as String?) ?? '',
      displayValue: (json['displayValue'] as String?) ?? '',
      unit: json['unit'] as String?,
    );
  }
}

class ProductSpecGroupModel {
  const ProductSpecGroupModel({required this.groupName, required this.items});
  final String groupName;
  final List<ProductSpecEntryModel> items;

  factory ProductSpecGroupModel.fromJson(Map<String, dynamic> json) {
    final rawItems = json['items'] as List<dynamic>? ?? const [];
    return ProductSpecGroupModel(
      groupName: (json['groupName'] as String?) ?? '',
      items: rawItems
          .whereType<Map<String, dynamic>>()
          .map(ProductSpecEntryModel.fromJson)
          .toList(),
    );
  }
}

class ProductKeyFeatureGroupModel {
  const ProductKeyFeatureGroupModel({
    required this.title,
    required this.bullets,
  });

  final String title;
  final List<String> bullets;

  factory ProductKeyFeatureGroupModel.fromJson(Map<String, dynamic> json) {
    final rawBullets = json['bullets'] as List<dynamic>? ?? const [];
    return ProductKeyFeatureGroupModel(
      title: (json['title'] as String?) ?? '',
      bullets: rawBullets
          .map((e) => e?.toString().trim() ?? '')
          .where((e) => e.isNotEmpty)
          .toList(),
    );
  }
}

class ProductWarrantyModel {
  const ProductWarrantyModel({
    required this.durationMonths,
    required this.type,
    required this.provider,
    this.notes,
  });

  final int durationMonths;
  final String type;
  final String provider;
  final String? notes;

  factory ProductWarrantyModel.fromJson(Map<String, dynamic> json) {
    return ProductWarrantyModel(
      durationMonths: (json['durationMonths'] as num?)?.toInt() ?? 12,
      type: (json['type'] as String?) ?? 'MANUFACTURER',
      provider: (json['provider'] as String?) ?? '',
      notes: json['notes'] as String?,
    );
  }
}

class RatingSummaryModel {
  const RatingSummaryModel({
    required this.averageRating,
    required this.reviewCount,
    required this.verifiedReviewCount,
    required this.distribution,
  });

  final double averageRating;
  final int reviewCount;
  final int verifiedReviewCount;
  final Map<int, int> distribution;

  factory RatingSummaryModel.fromJson(Map<String, dynamic> json) {
    final rawDist = json['distribution'] as Map<String, dynamic>? ?? const {};
    final dist = <int, int>{};
    for (final entry in rawDist.entries) {
      final k = int.tryParse(entry.key);
      if (k != null) {
        dist[k] = (entry.value as num?)?.toInt() ?? 0;
      }
    }
    return RatingSummaryModel(
      averageRating: (json['averageRating'] as num?)?.toDouble() ?? 0.0,
      reviewCount: (json['reviewCount'] as num?)?.toInt() ?? 0,
      verifiedReviewCount: (json['verifiedReviewCount'] as num?)?.toInt() ?? 0,
      distribution: dist,
    );
  }
}

class ProductDetailModel {
  const ProductDetailModel({
    required this.id,
    required this.canonicalSlug,
    required this.name,
    this.shortDescription,
    this.description,
    this.modelNumber,
    required this.brandName,
    required this.categorySlug,
    required this.gallery,
    required this.variants,
    this.defaultSelectedVariantId,
    required this.specGroups,
    this.keyFeatures = const [],
    this.warranty,
    required this.ratingSummary,
  });

  final String id;
  final String canonicalSlug;
  final String name;
  final String? shortDescription;
  final String? description;
  final String? modelNumber;
  final String brandName;
  final String categorySlug;
  final List<ProductMediaModel> gallery;
  final List<ProductVariantModel> variants;
  final String? defaultSelectedVariantId;
  final List<ProductSpecGroupModel> specGroups;
  final List<ProductKeyFeatureGroupModel> keyFeatures;
  final ProductWarrantyModel? warranty;
  final RatingSummaryModel ratingSummary;
}

class ProductReviewModel {
  const ProductReviewModel({
    required this.id,
    required this.productId,
    required this.authorName,
    required this.rating,
    required this.title,
    required this.comment,
    required this.verifiedPurchase,
    required this.ownReview,
    required this.createdAt,
  });

  final String id;
  final String productId;
  final String authorName;
  final int rating;
  final String title;
  final String comment;
  final bool verifiedPurchase;
  final bool ownReview;
  final String createdAt;

  factory ProductReviewModel.fromJson(Map<String, dynamic> json) {
    return ProductReviewModel(
      id: (json['id'] as String?) ?? '',
      productId: (json['productId'] as String?) ?? '',
      authorName: (json['authorName'] as String?) ?? 'Zyntro Customer',
      rating: (json['rating'] as num?)?.toInt() ?? 5,
      title: (json['title'] as String?) ?? '',
      comment: (json['comment'] as String?) ?? '',
      verifiedPurchase: json['verifiedPurchase'] as bool? ?? false,
      ownReview: json['ownReview'] as bool? ?? false,
      createdAt: (json['createdAt'] as String?) ?? '',
    );
  }
}

class ProductReviewsPageModel {
  const ProductReviewsPageModel({
    required this.summary,
    required this.items,
    required this.totalItems,
    required this.totalPages,
    this.myReview,
  });

  final RatingSummaryModel summary;
  final List<ProductReviewModel> items;
  final int totalItems;
  final int totalPages;
  final ProductReviewModel? myReview;
}

class ApiException implements Exception {
  ApiException(this.errorCode, this.message);
  final String errorCode;
  final String message;

  @override
  String toString() => message;
}

String _resolveDefaultBaseUrl() {
  const envUrl = String.fromEnvironment('API_BASE_URL');
  if (envUrl.isNotEmpty) {
    return envUrl;
  }
  if (!kIsWeb && Platform.isAndroid) {
    return 'http://10.0.2.2:8080';
  }
  return 'http://localhost:8080';
}

class ZyntroApiClient {
  ZyntroApiClient({
    String? baseUrl,
    http.Client? client,
  })  : baseUrl = baseUrl ?? _resolveDefaultBaseUrl(),
        _client = client ?? http.Client() {
    if (kReleaseMode && !this.baseUrl.startsWith('https://')) {
      throw StateError('Release builds must use an HTTPS API_BASE_URL');
    }
  }

  final String baseUrl;
  final http.Client _client;

  String? resolveMediaUrl(String? rawUrl) {
    if (rawUrl == null || rawUrl.trim().isEmpty) {
      return null;
    }
    final parsed = Uri.tryParse(rawUrl.trim());
    if (parsed == null || !parsed.hasScheme || parsed.host.isEmpty) {
      return null;
    }
    final scheme = parsed.scheme.toLowerCase();
    if (scheme != 'http' && scheme != 'https') {
      return null;
    }
    final baseUri = Uri.tryParse(baseUrl);
    if (baseUri != null &&
        baseUri.host.isNotEmpty &&
        (parsed.host == 'localhost' || parsed.host == '127.0.0.1') &&
        (baseUri.host != parsed.host ||
            (baseUri.scheme.isNotEmpty && baseUri.scheme.toLowerCase() != scheme))) {
      final rewritten = parsed.replace(
        scheme: baseUri.scheme.isNotEmpty ? baseUri.scheme : scheme,
        host: baseUri.host,
      );
      if (kReleaseMode && rewritten.scheme.toLowerCase() != 'https') {
        return null;
      }
      return rewritten.toString();
    }
    if (kReleaseMode && scheme != 'https') {
      return null;
    }
    return parsed.toString();
  }

  Future<Map<String, dynamic>> _sendWithBody(
    String method,
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) async {
    final uri = Uri.parse('$baseUrl$path');
    final headers = {
      'Content-Type': 'application/json',
      if (token != null) 'Authorization': 'Bearer $token',
    };
    final encoded = jsonEncode(body);
    final http.Response response;
    try {
      if (method == 'PUT') {
        response = await _client
            .put(uri, headers: headers, body: encoded)
            .timeout(const Duration(seconds: 15));
      } else {
        response = await _client
            .post(uri, headers: headers, body: encoded)
            .timeout(const Duration(seconds: 15));
      }
    } on TimeoutException {
      throw ApiException('NETWORK_TIMEOUT', 'Request timed out. Please try again.');
    } on SocketException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    } on http.ClientException {
      throw ApiException('NETWORK_ERROR', 'Unable to connect to the server. Please try again.');
    }
    return _decodeEnvelope(response);
  }

  Future<Map<String, dynamic>> _post(
    String path,
    Map<String, dynamic> body, {
    String? token,
  }) =>
      _sendWithBody('POST', path, body, token: token);

  Future<Map<String, dynamic>> _delete(String path, {String? token}) async {
    final uri = Uri.parse('$baseUrl$path');
    final http.Response response;
    try {
      response = await _client
          .delete(
            uri,
            headers: {
              if (token != null) 'Authorization': 'Bearer $token',
            },
          )
          .timeout(const Duration(seconds: 12));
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

  Future<Map<String, dynamic>> _get(String path, {String? token}) async {
    final uri = Uri.parse('$baseUrl$path');
    final http.Response response;
    try {
      response = await _client
          .get(
            uri,
            headers: {
              if (token != null) 'Authorization': 'Bearer $token',
            },
          )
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

  Future<PagedProductsResult> fetchProducts({
    String? categorySlug,
    String? brandSlug,
    bool? featured,
    bool? discounted,
    String sort = 'featured',
    required String locale,
    int page = 0,
    int size = 12,
  }) async {
    final params = <String, String>{
      'sort': sort,
      'locale': locale,
      'page': '$page',
      'size': '$size',
      if (categorySlug != null && categorySlug.isNotEmpty && categorySlug != 'all')
        'category': categorySlug,
      if (brandSlug != null && brandSlug.isNotEmpty) 'brand': brandSlug,
      if (featured != null) 'featured': '$featured',
      if (discounted != null) 'discounted': '$discounted',
    };
    final query = params.entries
        .map((e) => '${Uri.encodeQueryComponent(e.key)}=${Uri.encodeQueryComponent(e.value)}')
        .join('&');
    final res = await _get('/api/v1/products?$query');
    final data = res['data'] as Map<String, dynamic>;
    final rawItems = data['items'] as List<dynamic>? ?? const [];
    final items = rawItems.whereType<Map<String, dynamic>>().map((item) {
      final minPrice = (item['minPrice'] as num?)?.round() ?? 0;
      final compareAt = (item['compareAtPrice'] as num?)?.round();
      final discountPercent = (item['discountPercent'] as num?)?.toInt() ?? 0;
      final title = (item['name'] as String?) ?? '';
      final catSlug = (item['categorySlug'] as String?) ?? '';
      final avgRating = (item['averageRating'] as num?)?.toDouble() ?? 0.0;
      return ProductModel(
        id: (item['id'] as String?) ?? '',
        slug: item['slug'] as String?,
        titleEn: title,
        titleAr: title,
        brand: (item['brandName'] as String?) ?? '',
        specChip: (item['shortDescription'] as String?) ??
            (item['modelNumber'] as String?) ??
            (item['categoryName'] as String?) ??
            '',
        priceEgp: minPrice,
        oldPriceEgp: (compareAt != null && compareAt > minPrice) ? compareAt : null,
        monthlyInstallmentEgp: minPrice <= 0 ? 0 : (minPrice / 12).round().clamp(1, 999999),
        rating: avgRating > 0 ? avgRating : 4.8,
        reviewCount: (item['reviewCount'] as num?)?.toInt() ?? 0,
        badgeEn: discountPercent > 0 ? '-$discountPercent%' : null,
        badgeAr: discountPercent > 0 ? '-$discountPercent%' : null,
        imageUrl: resolveMediaUrl(item['primaryImageUrl'] as String?),
        inStock: item['inStock'] as bool? ?? true,
        hasVariants: item['hasVariants'] as bool? ?? false,
        hasWarranty: item['hasWarranty'] as bool? ?? false,
        kind: _kindFromCategorySlug(catSlug),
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

  Future<ProductDetailModel> fetchProductDetail({
    required String slug,
    required String locale,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _get(
      '/api/v1/products/$safeSlug?locale=${Uri.encodeQueryComponent(locale)}',
    );
    final data = res['data'] as Map<String, dynamic>;
    final brandMap = data['brand'] as Map<String, dynamic>? ?? const {};
    final rawCrumbs = data['breadcrumbs'] as List<dynamic>? ?? const [];
    final leafSlug = rawCrumbs.whereType<Map<String, dynamic>>().isNotEmpty
        ? (rawCrumbs.whereType<Map<String, dynamic>>().last['slug'] as String? ?? slug)
        : slug;

    final rawGallery = data['gallery'] as List<dynamic>? ?? const [];
    final gallery = rawGallery.whereType<Map<String, dynamic>>().map((g) {
      return ProductMediaModel(
        objectKey: (g['objectKey'] as String?) ?? '',
        url: resolveMediaUrl(g['url'] as String?) ?? '',
        alt: g['alt'] as String?,
        sortOrder: (g['sortOrder'] as num?)?.toInt() ?? 0,
        primary: g['primary'] as bool? ?? false,
      );
    }).toList();

    final rawVariants = data['variants'] as List<dynamic>? ?? const [];
    final variants = rawVariants
        .whereType<Map<String, dynamic>>()
        .map(ProductVariantModel.fromJson)
        .toList();

    final rawSpecGroups = data['specGroups'] as List<dynamic>? ?? const [];
    final specGroups = rawSpecGroups
        .whereType<Map<String, dynamic>>()
        .map(ProductSpecGroupModel.fromJson)
        .toList();

    final rawKeyFeatures = data['keyFeatures'] as List<dynamic>? ?? const [];
    final keyFeatures = rawKeyFeatures
        .whereType<Map<String, dynamic>>()
        .map(ProductKeyFeatureGroupModel.fromJson)
        .where((g) => g.title.isNotEmpty || g.bullets.isNotEmpty)
        .toList();

    final rawWarranty = data['warranty'] as Map<String, dynamic>?;
    final rawSummary = data['ratingSummary'] as Map<String, dynamic>? ?? const {};

    return ProductDetailModel(
      id: (data['id'] as String?) ?? '',
      canonicalSlug: (data['canonicalSlug'] as String?) ?? slug,
      name: (data['name'] as String?) ?? '',
      shortDescription: data['shortDescription'] as String?,
      description: data['description'] as String?,
      modelNumber: data['modelNumber'] as String?,
      brandName: (brandMap['name'] as String?) ?? '',
      categorySlug: leafSlug,
      gallery: gallery,
      variants: variants,
      defaultSelectedVariantId: data['defaultSelectedVariantId'] as String?,
      specGroups: specGroups,
      keyFeatures: keyFeatures,
      warranty: rawWarranty == null ? null : ProductWarrantyModel.fromJson(rawWarranty),
      ratingSummary: RatingSummaryModel.fromJson(rawSummary),
    );
  }

  Future<ProductReviewsPageModel> fetchProductReviews({
    required String slug,
    bool verifiedOnly = false,
    int? rating,
    String sort = 'newest',
    required String locale,
    int page = 0,
    int size = 10,
    String? token,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final params = <String, String>{
      'sort': sort,
      'locale': locale,
      'page': '$page',
      'size': '$size',
      if (verifiedOnly) 'verifiedOnly': 'true',
      if (rating != null) 'rating': '$rating',
    };
    final query = params.entries
        .map((e) => '${Uri.encodeQueryComponent(e.key)}=${Uri.encodeQueryComponent(e.value)}')
        .join('&');
    final res = await _get('/api/v1/products/$safeSlug/reviews?$query', token: token);
    final data = res['data'] as Map<String, dynamic>;
    final summary = RatingSummaryModel.fromJson(
      data['summary'] as Map<String, dynamic>? ?? const {},
    );
    final reviewsPage = data['reviews'] as Map<String, dynamic>? ?? const {};
    final rawItems = reviewsPage['items'] as List<dynamic>? ?? const [];
    final myReviewMap = data['myReview'] as Map<String, dynamic>?;
    return ProductReviewsPageModel(
      summary: summary,
      items: rawItems
          .whereType<Map<String, dynamic>>()
          .map(ProductReviewModel.fromJson)
          .toList(),
      totalItems: (reviewsPage['totalItems'] as num?)?.toInt() ?? 0,
      totalPages: (reviewsPage['totalPages'] as num?)?.toInt() ?? 1,
      myReview: myReviewMap == null ? null : ProductReviewModel.fromJson(myReviewMap),
    );
  }

  Future<ProductReviewModel> createProductReview({
    required String slug,
    required String token,
    required int rating,
    required String title,
    required String comment,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _sendWithBody(
      'POST',
      '/api/v1/products/$safeSlug/reviews',
      {'rating': rating, 'title': title.trim(), 'comment': comment.trim()},
      token: token,
    );
    return ProductReviewModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<ProductReviewModel> updateOwnProductReview({
    required String slug,
    required String token,
    required int rating,
    required String title,
    required String comment,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    final res = await _sendWithBody(
      'PUT',
      '/api/v1/products/$safeSlug/reviews/me',
      {'rating': rating, 'title': title.trim(), 'comment': comment.trim()},
      token: token,
    );
    return ProductReviewModel.fromJson(res['data'] as Map<String, dynamic>);
  }

  Future<void> deleteOwnProductReview({
    required String slug,
    required String token,
  }) async {
    final safeSlug = Uri.encodeComponent(slug);
    await _delete('/api/v1/products/$safeSlug/reviews/me', token: token);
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

  HardwareKind _kindFromCategorySlug(String slug) {
    final s = slug.toLowerCase();
    if (s.contains('watch')) return HardwareKind.smartwatch;
    if (s.contains('laptop') || s.contains('ultrabook') || s.contains('apple-silicon')) {
      return HardwareKind.laptop;
    }
    if (s.contains('tv') || s.contains('oled') || s.contains('qled')) return HardwareKind.tv;
    if (s.contains('fridge') ||
        s.contains('refrigerator') ||
        s.contains('microwave') ||
        s.contains('appliance')) {
      return HardwareKind.appliance;
    }
    if (s.contains('speaker')) return HardwareKind.speaker;
    if (s.contains('audio') || s.contains('earbud') || s.contains('anc')) {
      return HardwareKind.audio;
    }
    if (s.contains('ps5') || s.contains('console') || s.contains('controller') || s.contains('gaming')) {
      return HardwareKind.gaming;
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
