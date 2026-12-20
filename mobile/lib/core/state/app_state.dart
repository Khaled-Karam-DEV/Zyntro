import 'dart:async';
import 'dart:math';
import 'package:flutter/material.dart';
import '../storage/secure_session_storage.dart';

class UserSession {
  const UserSession({
    required this.accessToken,
    this.refreshToken,
    required this.fullName,
    required this.email,
    this.phone,
    required this.emailVerified,
    required this.phoneVerified,
  });

  final String accessToken;
  final String? refreshToken;
  final String fullName;
  final String email;
  final String? phone;
  final bool emailVerified;
  final bool phoneVerified;
}

class CompareTrayItem {
  const CompareTrayItem({
    required this.slug,
    required this.name,
    this.imageUrl,
    this.categorySlug = '',
    this.categoryName = '',
    this.priceEgp = 0,
  });

  final String slug;
  final String name;
  final String? imageUrl;
  final String categorySlug;
  final String categoryName;
  final int priceEgp;
}

class CompareCategoryGroup {
  const CompareCategoryGroup({
    required this.groupKey,
    required this.groupLabel,
  });

  final String groupKey;
  final String groupLabel;
}

enum CompareToggleResult { added, removed, conflict, maxReached }

class DeliveryZoneSelection {
  const DeliveryZoneSelection({
    required this.zoneId,
    required this.governorateCode,
    required this.governorateName,
    required this.zoneCode,
    required this.zoneName,
    this.isExplicit = false,
  });

  final String zoneId;
  final String governorateCode;
  final String governorateName;
  final String zoneCode;
  final String zoneName;
  final bool isExplicit;
}

class AppState extends ChangeNotifier {
  AppState({SessionStorage? sessionStorage})
      : _sessionStorage = sessionStorage ?? MemorySessionStorage();

  static const int maxCompareItems = 4;
  final SessionStorage _sessionStorage;
  final Completer<void> _hydrationCompleter = Completer<void>();

  Future<void> get hydrationComplete => _hydrationCompleter.future;

  static const Map<String, CompareCategoryGroup> _fallbackCompareGroups = {
    'phones': CompareCategoryGroup(groupKey: 'cat:phones', groupLabel: 'Phones'),
    'flagship-phones': CompareCategoryGroup(groupKey: 'cat:phones', groupLabel: 'Phones'),
    '5g-flagships': CompareCategoryGroup(groupKey: 'cat:phones', groupLabel: 'Phones'),
    'smartwatches': CompareCategoryGroup(groupKey: 'cat:smartwatches', groupLabel: 'Smartwatches'),
    'laptops': CompareCategoryGroup(groupKey: 'cat:laptops', groupLabel: 'Laptops'),
    'ultrabooks': CompareCategoryGroup(groupKey: 'cat:laptops', groupLabel: 'Laptops'),
    'gaming-laptops': CompareCategoryGroup(groupKey: 'cat:laptops', groupLabel: 'Laptops'),
    'apple-silicon': CompareCategoryGroup(groupKey: 'cat:laptops', groupLabel: 'Laptops'),
    'tvs': CompareCategoryGroup(groupKey: 'cat:tvs', groupLabel: 'TVs'),
    'oled-tvs': CompareCategoryGroup(groupKey: 'cat:tvs', groupLabel: 'TVs'),
    'qled-tvs': CompareCategoryGroup(groupKey: 'cat:tvs', groupLabel: 'TVs'),
    '65-inch-oled': CompareCategoryGroup(groupKey: 'cat:tvs', groupLabel: 'TVs'),
    'refrigerators': CompareCategoryGroup(groupKey: 'cat:refrigerators', groupLabel: 'Refrigerators'),
    'inverter-fridges': CompareCategoryGroup(groupKey: 'cat:refrigerators', groupLabel: 'Refrigerators'),
    'microwaves': CompareCategoryGroup(groupKey: 'cat:microwaves', groupLabel: 'Microwaves'),
    'audio': CompareCategoryGroup(groupKey: 'cat:audio', groupLabel: 'Audio'),
    'wireless-earbuds': CompareCategoryGroup(groupKey: 'cat:audio', groupLabel: 'Audio'),
    'anc-earbuds': CompareCategoryGroup(groupKey: 'cat:audio', groupLabel: 'Audio'),
    'smart-speakers': CompareCategoryGroup(groupKey: 'cat:audio', groupLabel: 'Audio'),
    'gaming': CompareCategoryGroup(groupKey: 'cat:gaming', groupLabel: 'Gaming'),
    'consoles': CompareCategoryGroup(groupKey: 'cat:gaming', groupLabel: 'Gaming'),
    'ps5-bundles': CompareCategoryGroup(groupKey: 'cat:gaming', groupLabel: 'Gaming'),
    'controllers': CompareCategoryGroup(groupKey: 'cat:gaming', groupLabel: 'Gaming'),
  };

  ThemeMode _themeMode = ThemeMode.light;
  Locale _locale = const Locale('en');
  int _cartCount = 0;
  int _navIndex = 0;
  String _selectedCategorySlug = 'all';
  String _searchQuery = '';
  final List<String> _recentSearches = <String>[];
  final List<CompareTrayItem> _compareItems = <CompareTrayItem>[];
  Map<String, CompareCategoryGroup> _categoryCompareGroups = const {};
  DeliveryZoneSelection? _deliveryZone;
  UserSession? _session;
  final Set<String> _wishlistProductIds = <String>{};
  int _cartRevision = 0;
  String? _guestCartToken;

  int get cartRevision => _cartRevision;

  void bumpCartRevision() {
    _cartRevision++;
    notifyListeners();
  }

  String get guestCartToken {
    if (_guestCartToken != null && _guestCartToken!.isNotEmpty) {
      return _guestCartToken!;
    }
    final generated = _generateUuidV4();
    _guestCartToken = generated;
    unawaited(_sessionStorage.writeGuestCartToken(generated));
    return generated;
  }

  Future<void> hydrateFromStorage() async {
    try {
      final storedGuest = await _sessionStorage.readGuestCartToken();
      if (storedGuest != null && storedGuest.isNotEmpty) {
        _guestCartToken = storedGuest;
      }
      final storedSession = await _sessionStorage.readSession();
      if (storedSession != null) {
        _session = storedSession;
        notifyListeners();
      }
    } finally {
      if (!_hydrationCompleter.isCompleted) {
        _hydrationCompleter.complete();
      }
    }
  }

  static String _generateUuidV4() {
    final rng = Random.secure();
    final bytes = List<int>.generate(16, (_) => rng.nextInt(256));
    bytes[6] = (bytes[6] & 0x0f) | 0x40;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    final hex = bytes.map((b) => b.toRadixString(16).padLeft(2, '0')).join();
    return '${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}';
  }

  Set<String> get wishlistProductIds => Set.unmodifiable(_wishlistProductIds);

  bool isWishlisted(String productId) => _wishlistProductIds.contains(productId);

  void setWishlistProductIds(Iterable<String> ids) {
    _wishlistProductIds
      ..clear()
      ..addAll(ids);
    notifyListeners();
  }

  void setCartCount(int count) {
    final safe = count < 0 ? 0 : count;
    if (_cartCount == safe) return;
    _cartCount = safe;
    notifyListeners();
  }

  ThemeMode get themeMode => _themeMode;
  bool get isDark => _themeMode == ThemeMode.dark;
  Locale get locale => _locale;
  bool get isArabic => _locale.languageCode == 'ar';
  int get cartCount => _cartCount;
  int get navIndex => _navIndex;
  String get selectedCategorySlug => _selectedCategorySlug;
  String get searchQuery => _searchQuery;
  List<String> get recentSearches => List.unmodifiable(_recentSearches);
  List<CompareTrayItem> get compareItems => List.unmodifiable(_compareItems);
  List<String> get compareSlugs => List.unmodifiable(_compareItems.map((e) => e.slug));
  DeliveryZoneSelection? get deliveryZone => _deliveryZone;
  String get deliveryLabel {
    final z = _deliveryZone;
    if (z != null && z.zoneName.isNotEmpty) {
      return '${z.governorateName} · ${z.zoneName}';
    }
    return isArabic ? 'القاهرة · مدينة نصر' : 'Cairo · Nasr City';
  }
  UserSession? get session => _session;

  void setDeliveryZone(DeliveryZoneSelection next, {bool notify = true}) {
    _deliveryZone = next;
    if (notify) {
      notifyListeners();
    }
  }

  bool isInCompare(String? slug) {
    if (slug == null || slug.trim().isEmpty) return false;
    final normalized = slug.trim().toLowerCase();
    return _compareItems.any((item) => item.slug == normalized);
  }

  void setCategoryCompareGroups(Map<String, CompareCategoryGroup> groups) {
    _categoryCompareGroups = Map.unmodifiable(groups);
  }

  CompareCategoryGroup resolveCompareGroup(String categorySlug, {String fallbackName = ''}) {
    final slug = categorySlug.trim().toLowerCase();
    if (slug.isNotEmpty && _categoryCompareGroups.containsKey(slug)) {
      return _categoryCompareGroups[slug]!;
    }
    if (slug.isNotEmpty && _fallbackCompareGroups.containsKey(slug)) {
      return _fallbackCompareGroups[slug]!;
    }
    return CompareCategoryGroup(
      groupKey: slug.isNotEmpty ? 'cat:$slug' : 'cat:unknown',
      groupLabel: fallbackName.isNotEmpty ? fallbackName : slug,
    );
  }

  String get currentCompareGroupLabel {
    if (_compareItems.isEmpty) return '';
    final first = _compareItems.first;
    return resolveCompareGroup(first.categorySlug, fallbackName: first.categoryName).groupLabel;
  }

  bool canAddWithoutConflict(String categorySlug) {
    if (_compareItems.isEmpty) return true;
    final current = resolveCompareGroup(_compareItems.first.categorySlug);
    final incoming = resolveCompareGroup(categorySlug);
    if (current.groupKey == 'cat:unknown' || incoming.groupKey == 'cat:unknown') {
      return true;
    }
    return current.groupKey == incoming.groupKey;
  }

  CompareToggleResult addOrToggleCompare(CompareTrayItem rawItem) {
    final normalized = rawItem.slug.trim().toLowerCase();
    if (normalized.isEmpty) return CompareToggleResult.maxReached;
    final existingIndex = _compareItems.indexWhere((item) => item.slug == normalized);
    if (existingIndex >= 0) {
      _compareItems.removeAt(existingIndex);
      notifyListeners();
      return CompareToggleResult.removed;
    }
    if (_compareItems.length >= maxCompareItems) {
      return CompareToggleResult.maxReached;
    }
    if (!canAddWithoutConflict(rawItem.categorySlug)) {
      return CompareToggleResult.conflict;
    }
    _compareItems.add(
      CompareTrayItem(
        slug: normalized,
        name: rawItem.name,
        imageUrl: rawItem.imageUrl,
        categorySlug: rawItem.categorySlug.trim().toLowerCase(),
        categoryName: rawItem.categoryName,
        priceEgp: rawItem.priceEgp,
      ),
    );
    notifyListeners();
    return CompareToggleResult.added;
  }

  void replaceCompareWith(CompareTrayItem rawItem) {
    final normalized = rawItem.slug.trim().toLowerCase();
    if (normalized.isEmpty) return;
    _compareItems
      ..clear()
      ..add(
        CompareTrayItem(
          slug: normalized,
          name: rawItem.name,
          imageUrl: rawItem.imageUrl,
          categorySlug: rawItem.categorySlug.trim().toLowerCase(),
          categoryName: rawItem.categoryName,
          priceEgp: rawItem.priceEgp,
        ),
      );
    notifyListeners();
  }

  void removeCompareSlug(String slug) {
    final normalized = slug.trim().toLowerCase();
    final before = _compareItems.length;
    _compareItems.removeWhere((item) => item.slug == normalized);
    if (_compareItems.length != before) {
      notifyListeners();
    }
  }

  void clearCompare() {
    if (_compareItems.isEmpty) return;
    _compareItems.clear();
    notifyListeners();
  }

  void toggleTheme() {
    _themeMode = _themeMode == ThemeMode.light ? ThemeMode.dark : ThemeMode.light;
    notifyListeners();
  }

  void toggleLocale() {
    _locale = isArabic ? const Locale('en') : const Locale('ar');
    notifyListeners();
  }

  void setNavIndex(int index) {
    _navIndex = index;
    notifyListeners();
  }

  void setSelectedCategorySlug(String slug) {
    if (_selectedCategorySlug == slug) return;
    _selectedCategorySlug = slug;
    notifyListeners();
  }

  void openCategory(String slug) {
    _selectedCategorySlug = slug;
    _navIndex = 1;
    notifyListeners();
  }

  void setSearchQuery(String query) {
    _searchQuery = query;
    notifyListeners();
  }

  void addRecentSearch(String query) {
    final trimmed = query.trim();
    if (trimmed.isEmpty) return;
    _recentSearches.removeWhere((item) => item.toLowerCase() == trimmed.toLowerCase());
    _recentSearches.insert(0, trimmed);
    if (_recentSearches.length > 6) {
      _recentSearches.removeRange(6, _recentSearches.length);
    }
    notifyListeners();
  }

  void removeRecentSearch(String query) {
    if (_recentSearches.remove(query)) {
      notifyListeners();
    }
  }

  void clearRecentSearches() {
    if (_recentSearches.isEmpty) return;
    _recentSearches.clear();
    notifyListeners();
  }

  void addToCart() {
    _cartCount++;
    notifyListeners();
  }

  void setSession(UserSession? next) {
    _session = next;
    if (next == null) {
      unawaited(_sessionStorage.clearSession());
    } else {
      unawaited(_sessionStorage.writeSession(next));
    }
    notifyListeners();
  }
}
