import 'package:flutter/material.dart';
import 'core/network/zyntro_api_client.dart';
import 'core/state/app_state.dart';
import 'core/theme/zyntro_theme.dart';
import 'features/auth/auth_screen.dart';
import 'features/categories/categories_screen.dart';
import 'features/home/home_screen.dart';
import 'shared/widgets/theme_reveal_overlay.dart';

void main() {
  runApp(const ZyntroApp());
}

class ZyntroApp extends StatefulWidget {
  const ZyntroApp({super.key, this.apiClient});

  final ZyntroApiClient? apiClient;

  @override
  State<ZyntroApp> createState() => _ZyntroAppState();
}

class _ZyntroAppState extends State<ZyntroApp> {
  final AppState _appState = AppState();
  final ThemeRevealController _revealController = ThemeRevealController();

  @override
  void dispose() {
    _appState.dispose();
    super.dispose();
  }

  void _handleThemeToggle(Offset origin) {
    _revealController.toggleTheme(
      origin: origin,
      isCurrentlyDark: _appState.isDark,
      onSwitch: _appState.toggleTheme,
    );
  }

  @override
  Widget build(BuildContext context) {
    return ThemeRevealOverlay(
      controller: _revealController,
      child: ListenableBuilder(
        listenable: _appState,
        builder: (context, _) {
          return MaterialApp(
            title: 'ZYNTRO Mobile',
            debugShowCheckedModeBanner: false,
            theme: ZyntroTheme.light(),
            darkTheme: ZyntroTheme.dark(),
            themeMode: _appState.themeMode,
            home: Directionality(
              textDirection: _appState.isArabic ? TextDirection.rtl : TextDirection.ltr,
              child: _ZyntroShell(
                appState: _appState,
                onToggleTheme: _handleThemeToggle,
                apiClient: widget.apiClient,
              ),
            ),
          );
        },
      ),
    );
  }
}

class _ZyntroShell extends StatelessWidget {
  const _ZyntroShell({
    required this.appState,
    required this.onToggleTheme,
    this.apiClient,
  });

  final AppState appState;
  final ValueChanged<Offset> onToggleTheme;
  final ZyntroApiClient? apiClient;

  @override
  Widget build(BuildContext context) {
    final isAr = appState.isArabic;
    final idx = appState.navIndex;

    final body = IndexedStack(
      index: idx,
      children: [
        HomeScreen(
          appState: appState,
          onToggleTheme: onToggleTheme,
        ),
        CategoriesScreen(
          appState: appState,
          apiClient: apiClient,
        ),
        Center(
          child: Padding(
            padding: const EdgeInsetsDirectional.all(24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(Icons.shopping_bag_rounded, size: 52, color: ZyntroColors.primary),
                const SizedBox(height: 12),
                Text(
                  isAr
                      ? 'لديك ${appState.cartCount} منتجات في السلة'
                      : '${appState.cartCount} items in your cart',
                  style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
                ),
                const SizedBox(height: 12),
                ElevatedButton(
                  onPressed: () => appState.setNavIndex(0),
                  child: Text(isAr ? 'متابعة التسوق' : 'Continue Shopping'),
                ),
              ],
            ),
          ),
        ),
        AuthScreen(appState: appState),
      ],
    );

    return Scaffold(
      body: SafeArea(bottom: false, child: body),
      bottomNavigationBar: NavigationBar(
        selectedIndex: idx,
        onDestinationSelected: appState.setNavIndex,
        destinations: [
          NavigationDestination(
            icon: const Icon(Icons.home_outlined),
            selectedIcon: const Icon(Icons.home_rounded),
            label: isAr ? 'الرئيسية' : 'Home',
          ),
          NavigationDestination(
            icon: const Icon(Icons.grid_view_outlined),
            selectedIcon: const Icon(Icons.grid_view_rounded),
            label: isAr ? 'الأقسام' : 'Categories',
          ),
          NavigationDestination(
            icon: Badge.count(count: appState.cartCount, child: const Icon(Icons.shopping_cart_outlined)),
            selectedIcon: Badge.count(count: appState.cartCount, child: const Icon(Icons.shopping_cart_rounded)),
            label: isAr ? 'السلة' : 'Cart',
          ),
          NavigationDestination(
            icon: const Icon(Icons.person_outline_rounded),
            selectedIcon: const Icon(Icons.person_rounded),
            label: isAr ? 'حسابي' : 'Account',
          ),
        ],
      ),
    );
  }
}
