import 'package:flutter/material.dart';

class ZyntroColors {
  ZyntroColors._();

  // Zyntro Retail Design System Palette
  static const Color primary = Color(0xFFFF531C);
  static const Color primaryHover = Color(0xFFFF6F36);
  static const Color primaryDark = Color(0xFFFF531C);
  static const Color darkButtonBg = Color(0xFFFF531C);
  static const Color darkButtonFg = Colors.white;
  static const Color hotRed = Color(0xFFC22025);

  static const Color accentSoftLight = Color(0xFFFFF5F1);
  static const Color accentGradFromLight = Color(0xFFFFF6F0);
  static const Color accentGradToLight = Color(0xFFFFEBDE);

  static const Color accentSoftDark = Color(0xFF2A1811);
  static const Color accentGradFromDark = Color(0xFF2A1811);
  static const Color accentGradToDark = Color(0xFF22130D);

  static const Color lightCanvas = Color(0xFFFFFFFF);
  static const Color lightSurface = Color(0xFFFFFFFF);
  static const Color lightRaised = Color(0xFFF5F2F0);
  static const Color lightBorder = Color(0xFFE2DDD9);
  static const Color lightStrongBorder = Color(0xFFCBC6C4);
  static const Color lightText = Color(0xFF100400);
  static const Color lightSecondary = Color(0xFF615E5B);
  static const Color lightMuted = Color(0xFF777370);
  static const Color disabledIcon = Color(0xFFACA7A5);
  static const Color heroMutedText = Color(0xFFD6CEC9);

  static const Color darkCanvas = Color(0xFF100400);
  static const Color darkSurface = Color(0xFF180D09);
  static const Color darkRaised = Color(0xFF241813);
  static const Color darkBorder = Color.fromRGBO(226, 221, 217, 0.14);
  static const Color darkText = Color(0xFFFCFBFA);
  static const Color darkMuted = Color(0xFFACA7A5);

  static const Color utilityDark = Color(0xFF100400);
}

class ZyntroRadii {
  ZyntroRadii._();

  static const double hero = 24.0;
  static const double panel = 20.0;
  static const double category = 12.0;
  static const double card = 20.0;
  static const double media = 16.0;
  static const double button = 999.0;
  static const double input = 999.0;
  static const double badge = 999.0;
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
          side: const BorderSide(color: ZyntroColors.lightRaised),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: ZyntroColors.lightSurface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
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
          backgroundColor: ZyntroColors.lightSurface,
          side: const BorderSide(color: ZyntroColors.lightStrongBorder),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: ZyntroColors.lightSurface,
        contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 16, vertical: 12),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.lightBorder),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.lightBorder),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.lightText, width: 1.5),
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
          side: const BorderSide(color: ZyntroColors.darkBorder),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: ZyntroColors.darkSurface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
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
          backgroundColor: ZyntroColors.darkSurface,
          side: const BorderSide(color: ZyntroColors.darkBorder),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: ZyntroColors.darkRaised,
        contentPadding: const EdgeInsetsDirectional.symmetric(horizontal: 16, vertical: 12),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.darkBorder),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.darkBorder),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(ZyntroRadii.input),
          borderSide: const BorderSide(color: ZyntroColors.primaryDark, width: 1.5),
        ),
      ),
    );
  }
}
