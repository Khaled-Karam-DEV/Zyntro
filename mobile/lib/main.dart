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

class _ZyntroShell extends StatefulWidget {
  const _ZyntroShell({
    required this.appState,
    required this.onToggleTheme,
    this.apiClient,
  });

  final AppState appState;
  final ValueChanged<Offset> onToggleTheme;
  final ZyntroApiClient? apiClient;

  @override
  State<_ZyntroShell> createState() => _ZyntroShellState();
}

class _ZyntroShellState extends State<_ZyntroShell> {
  final Set<int> _visitedTabs = <int>{0};

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final idx = widget.appState.navIndex;
    _visitedTabs.add(idx);

    final body = IndexedStack(
      index: idx,
      children: [
        HomeScreen(
          appState: widget.appState,
          onToggleTheme: widget.onToggleTheme,
          apiClient: widget.apiClient,
        ),
        _visitedTabs.contains(1)
            ? CategoriesScreen(
                appState: widget.appState,
                apiClient: widget.apiClient,
              )
            : const SizedBox.shrink(),
        Center(
          child: Padding(
            padding: const EdgeInsetsDirectional.fromSTEB(24, 24, 24, 100),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(Icons.shopping_bag_rounded, size: 52, color: ZyntroColors.primary),
                const SizedBox(height: 12),
                Text(
                  isAr
                      ? 'لديك ${widget.appState.cartCount} منتجات في السلة'
                      : '${widget.appState.cartCount} items in your cart',
                  style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
                ),
                const SizedBox(height: 12),
                ElevatedButton(
                  onPressed: () => widget.appState.setNavIndex(0),
                  child: Text(isAr ? 'متابعة التسوق' : 'Continue Shopping'),
                ),
              ],
            ),
          ),
        ),
        _visitedTabs.contains(3)
            ? AuthScreen(appState: widget.appState, apiClient: widget.apiClient)
            : const SizedBox.shrink(),
      ],
    );

    return Scaffold(
      extendBody: true,
      body: SafeArea(bottom: false, child: body),
      bottomNavigationBar: _FloatingBottomNavBar(
        selectedIndex: idx,
        cartCount: widget.appState.cartCount,
        isArabic: isAr,
        onSelected: widget.appState.setNavIndex,
      ),
    );
  }
}

class _FloatingBottomNavBar extends StatelessWidget {
  const _FloatingBottomNavBar({
    required this.selectedIndex,
    required this.cartCount,
    required this.isArabic,
    required this.onSelected,
  });

  final int selectedIndex;
  final int cartCount;
  final bool isArabic;
  final ValueChanged<int> onSelected;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final selectedColor = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final unselectedColor = isDark ? Colors.white : ZyntroColors.lightMuted;

    final tabs = [
      (
        icon: Icons.home_outlined,
        selectedIcon: Icons.home_rounded,
        label: isArabic ? 'الرئيسية' : 'Home',
        badge: 0,
      ),
      (
        icon: Icons.grid_view_outlined,
        selectedIcon: Icons.grid_view_rounded,
        label: isArabic ? 'الأقسام' : 'Categories',
        badge: 0,
      ),
      (
        icon: Icons.shopping_cart_outlined,
        selectedIcon: Icons.shopping_cart_rounded,
        label: isArabic ? 'السلة' : 'Cart',
        badge: cartCount,
      ),
      (
        icon: Icons.person_outline_rounded,
        selectedIcon: Icons.person_rounded,
        label: isArabic ? 'حسابي' : 'Account',
        badge: 0,
      ),
    ];

    return SafeArea(
      top: false,
      child: Padding(
        padding: const EdgeInsetsDirectional.fromSTEB(16, 0, 16, 10),
        child: Container(
          height: 56,
          decoration: BoxDecoration(
            color: isDark ? ZyntroColors.darkSurface : ZyntroColors.lightSurface,
            borderRadius: BorderRadius.circular(24),
            boxShadow: [
              BoxShadow(
                color: Colors.black.withValues(alpha: isDark ? 0.35 : 0.10),
                blurRadius: 18,
                offset: const Offset(0, 6),
              ),
            ],
          ),
          child: Row(
            children: [
              for (var i = 0; i < tabs.length; i++)
                Expanded(
                  child: _FloatingNavTab(
                    icon: selectedIndex == i ? tabs[i].selectedIcon : tabs[i].icon,
                    label: tabs[i].label,
                    selected: selectedIndex == i,
                    color: selectedIndex == i ? selectedColor : unselectedColor,
                    badgeCount: tabs[i].badge,
                    onTap: () => onSelected(i),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class _FloatingNavTab extends StatelessWidget {
  const _FloatingNavTab({
    required this.icon,
    required this.label,
    required this.selected,
    required this.color,
    required this.badgeCount,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final bool selected;
  final Color color;
  final int badgeCount;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final iconWidget = Icon(icon, size: 20, color: color);
    return Semantics(
      button: true,
      selected: selected,
      label: label,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: onTap,
        child: Center(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                badgeCount > 0
                    ? Badge.count(count: badgeCount, child: iconWidget)
                    : iconWidget,
                const SizedBox(height: 2),
                Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 10.5,
                    fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
                    color: color,
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
