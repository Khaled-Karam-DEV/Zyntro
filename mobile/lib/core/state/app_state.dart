import 'package:flutter/material.dart';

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

class AppState extends ChangeNotifier {
  ThemeMode _themeMode = ThemeMode.light;
  Locale _locale = const Locale('en');
  int _cartCount = 2;
  int _navIndex = 0;
  String _selectedCategorySlug = 'all';
  String _searchQuery = '';
  UserSession? _session;

  ThemeMode get themeMode => _themeMode;
  bool get isDark => _themeMode == ThemeMode.dark;
  Locale get locale => _locale;
  bool get isArabic => _locale.languageCode == 'ar';
  int get cartCount => _cartCount;
  int get navIndex => _navIndex;
  String get selectedCategorySlug => _selectedCategorySlug;
  String get searchQuery => _searchQuery;
  UserSession? get session => _session;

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

  void addToCart() {
    _cartCount++;
    notifyListeners();
  }

  void setSession(UserSession? next) {
    _session = next;
    notifyListeners();
  }
}
