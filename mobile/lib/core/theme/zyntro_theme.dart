import 'package:flutter/material.dart';

class ZyntroColors {
  ZyntroColors._();

  static const Color primary = Color(0xFF1D4ED8);
  static const Color primaryDark = Color(0xFF3B82F6);
  static const Color darkButtonBg = Color(0xFFEEF0F5);
  static const Color darkButtonFg = Color(0xFF0F1116);
  static const Color hotRed = Color(0xFFDC2626);

  static const Color lightCanvas = Color(0xFFF5F7FA);
  static const Color lightSurface = Color(0xFFFFFFFF);
  static const Color lightRaised = Color(0xFFECEFF4);
  static const Color lightBorder = Color.fromRGBO(15, 17, 22, 0.08);
  static const Color lightText = Color(0xFF0F1116);
  static const Color lightMuted = Color(0xFF5B6270);

  static const Color darkCanvas = Color(0xFF0F1116);
  static const Color darkSurface = Color(0xFF17191F);
  static const Color darkRaised = Color(0xFF1E212A);
  static const Color darkBorder = Color.fromRGBO(255, 255, 255, 0.08);
  static const Color darkText = Color(0xFFEEF0F5);
  static const Color darkMuted = Color(0xFF8B93A5);

  static const Color utilityDark = Color(0xFF0F1116);
}

class ZyntroRadii {
  ZyntroRadii._();

  static const double hero = 16.0;
  static const double panel = 16.0;
  static const double category = 14.0;
  static const double card = 14.0;
  static const double media = 12.0;
  static const double button = 12.0;
  static const double input = 12.0;
  static const double badge = 8.0;
}

class ZyntroTheme {
  ZyntroTheme._();

  static ThemeData light() {
    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.light,
      scaffoldBackgroundColor: ZyntroColors.lightCanvas,
      colorScheme: const ColorScheme.light(
        primary: ZyntroColors.primary,
        secondary: ZyntroColors.primary,
        surface: ZyntroColors.lightSurface,
        onSurface: ZyntroColors.lightText,
      ),
      cardColor: ZyntroColors.lightSurface,
      dividerColor: ZyntroColors.lightBorder,
      appBarTheme: const AppBarTheme(
        backgroundColor: ZyntroColors.lightSurface,
        foregroundColor: ZyntroColors.lightText,
        elevation: 0,
        scrolledUnderElevation: 0,
        surfaceTintColor: Colors.transparent,
      ),
      cardTheme: CardThemeData(
        color: ZyntroColors.lightSurface,
        elevation: 0,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: ZyntroColors.lightSurface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
        ),
      ),
      navigationBarTheme: const NavigationBarThemeData(
        backgroundColor: ZyntroColors.lightSurface,
        indicatorColor: ZyntroColors.lightRaised,
        surfaceTintColor: Colors.transparent,
      ),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor: ZyntroColors.primary,
          foregroundColor: Colors.white,
          elevation: 0,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: ZyntroColors.lightText,
          backgroundColor: ZyntroColors.lightRaised,
          side: BorderSide.none,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: ZyntroColors.lightRaised,
        contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 12),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: BorderSide.none,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: BorderSide.none,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.primary, width: 1.5),
        ),
      ),
    );
  }

  static ThemeData dark() {
    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      scaffoldBackgroundColor: ZyntroColors.darkCanvas,
      colorScheme: const ColorScheme.dark(
        primary: ZyntroColors.primaryDark,
        secondary: ZyntroColors.primaryDark,
        surface: ZyntroColors.darkSurface,
        onSurface: ZyntroColors.darkText,
      ),
      cardColor: ZyntroColors.darkSurface,
      dividerColor: ZyntroColors.darkBorder,
      appBarTheme: const AppBarTheme(
        backgroundColor: ZyntroColors.darkSurface,
        foregroundColor: ZyntroColors.darkText,
        elevation: 0,
        scrolledUnderElevation: 0,
        surfaceTintColor: Colors.transparent,
      ),
      cardTheme: CardThemeData(
        color: ZyntroColors.darkSurface,
        elevation: 0,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.card),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: ZyntroColors.darkSurface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
        ),
      ),
      navigationBarTheme: const NavigationBarThemeData(
        backgroundColor: ZyntroColors.darkSurface,
        indicatorColor: ZyntroColors.darkRaised,
        surfaceTintColor: Colors.transparent,
      ),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor: ZyntroColors.darkButtonBg,
          foregroundColor: ZyntroColors.darkButtonFg,
          elevation: 0,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: ZyntroColors.darkText,
          backgroundColor: ZyntroColors.darkRaised,
          side: BorderSide.none,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: ZyntroColors.darkRaised,
        contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 14, vertical: 12),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: BorderSide.none,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: BorderSide.none,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.primaryDark, width: 1.5),
        ),
      ),
    );
  }
}
