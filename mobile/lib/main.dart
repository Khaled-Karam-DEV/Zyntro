import 'dart:async';
import 'dart:ui';
import 'package:flutter/material.dart';
import 'core/network/zyntro_api_client.dart';
import 'core/routing/deep_link_router.dart';
import 'core/state/app_state.dart';
import 'core/storage/secure_session_storage.dart';
import 'core/theme/zyntro_theme.dart';
import 'features/auth/auth_screen.dart';
import 'features/cart/cart_screen.dart';
import 'features/categories/categories_screen.dart';
import 'features/comparison/presentation/comparison_screen.dart';
import 'features/home/home_screen.dart';
import 'features/orders/order_detail_screen.dart';
import 'features/products/product_detail_screen.dart';
import 'features/search/search_screen.dart';
import 'shared/widgets/theme_reveal_overlay.dart';

void main() {
  runApp(const ZyntroApp());
}

class ZyntroApp extends StatefulWidget {
  const ZyntroApp({super.key, this.apiClient, this.sessionStorage});

  final ZyntroApiClient? apiClient;
  final SessionStorage? sessionStorage;

  @override
  State<ZyntroApp> createState() => _ZyntroAppState();
}

class _ZyntroAppState extends State<ZyntroApp> {
  late final AppState _appState;
  final ThemeRevealController _revealController = ThemeRevealController();

  @override
  void initState() {
    super.initState();
    _appState = AppState(
      sessionStorage: widget.sessionStorage ??
          (widget.apiClient == null ? FlutterSecureSessionStorage() : MemorySessionStorage()),
    );
    unawaited(_appState.hydrateFromStorage());
  }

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

class _ZyntroShellState extends State<_ZyntroShell> with WidgetsBindingObserver {
  final Set<int> _visitedTabs = <int>{0};
  late String _lastLocale;
  int _deliverySyncSeq = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _lastLocale = widget.appState.locale.languageCode;
    _loadCategoryCompareGroups();
    _syncDeliveryZoneForLocale();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      unawaited(_handleColdStartDeepLink());
    });
  }

  Future<void> _handleColdStartDeepLink() async {
    await widget.appState.hydrationComplete;
    if (!mounted) return;
    _handleIncomingRoute(PlatformDispatcher.instance.defaultRouteName);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  Future<bool> didPushRouteInformation(RouteInformation routeInformation) async {
    return _handleIncomingRoute(routeInformation.uri.toString());
  }

  bool _handleIncomingRoute(String? rawRoute) {
    final target = DeepLinkRouter.parse(rawRoute);
    if (target == null || !mounted) return false;
    switch (target.kind) {
      case DeepLinkKind.product:
        Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => ProductDetailScreen(
              slug: target.value,
              appState: widget.appState,
              apiClient: widget.apiClient,
            ),
          ),
        );
        return true;
      case DeepLinkKind.search:
        widget.appState.setSearchQuery(target.value);
        Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => SearchScreen(
              appState: widget.appState,
              apiClient: widget.apiClient,
            ),
          ),
        );
        return true;
      case DeepLinkKind.order:
        if (widget.appState.session == null) {
          widget.appState.setNavIndex(3);
          return true;
        }
        Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => OrderDetailScreen(
              appState: widget.appState,
              orderId: target.value,
              apiClient: widget.apiClient,
            ),
          ),
        );
        return true;
    }
  }

  @override
  void didUpdateWidget(covariant _ZyntroShell oldWidget) {
    super.didUpdateWidget(oldWidget);
    final currentLocale = widget.appState.locale.languageCode;
    if (currentLocale != _lastLocale) {
      _lastLocale = currentLocale;
      _syncDeliveryZoneForLocale();
    }
  }

  Future<void> _syncDeliveryZoneForLocale() async {
    final seq = ++_deliverySyncSeq;
    final locale = widget.appState.locale.languageCode;
    final ownsClient = widget.apiClient == null;
    final api = widget.apiClient ?? ZyntroApiClient();
    try {
      final zones = await api.fetchDeliveryZones(locale: locale);
      if (!mounted || seq != _deliverySyncSeq) return;
      final current = widget.appState.deliveryZone;
      final match = zones.resolveDefaultZone(
        preferredZoneId: current?.zoneId,
        preferredZoneCode: current?.zoneCode,
      );
      if (match != null) {
        widget.appState.setDeliveryZone(
          DeliveryZoneSelection(
            zoneId: match.id,
            governorateCode: match.governorateCode,
            governorateName: match.governorateName,
            zoneCode: match.code,
            zoneName: match.name,
            isExplicit: current?.isExplicit ?? false,
          ),
        );
      }
    } catch (_) {
      // Keep default display label gracefully when offline.
    } finally {
      if (ownsClient) {
        api.close();
      }
    }
  }

  Future<void> _loadCategoryCompareGroups() async {
    final ownsClient = widget.apiClient == null;
    final api = widget.apiClient ?? ZyntroApiClient();
    try {
      final tree = await api.fetchCategoryTree(widget.appState.isArabic ? 'ar' : 'en');
      final map = <String, CompareCategoryGroup>{};
      void walk(
        List<CategoryTreeNodeModel> nodes,
        String? parentTpl,
        String? parentOwnerName,
      ) {
        for (final node in nodes) {
          final slug = node.slug.trim().toLowerCase();
          final ownTpl = (node.specTemplateId != null && node.specTemplateId!.trim().isNotEmpty)
              ? node.specTemplateId!.trim()
              : null;
          final effectiveTpl = ownTpl ?? parentTpl;
          final ownerName = ownTpl != null ? node.name : (parentOwnerName ?? node.name);
          if (slug.isNotEmpty) {
            map[slug] = CompareCategoryGroup(
              groupKey: effectiveTpl != null ? 'tpl:$effectiveTpl' : 'cat:$slug',
              groupLabel: ownerName.isNotEmpty ? ownerName : slug,
            );
          }
          if (node.children.isNotEmpty) {
            walk(node.children, effectiveTpl, ownerName);
          }
        }
      }

      walk(tree, null, null);
      if (mounted && map.isNotEmpty) {
        widget.appState.setCategoryCompareGroups(map);
      }
    } catch (_) {
      // Keep deterministic fallback groups when offline.
    } finally {
      if (ownsClient) {
        api.close();
      }
    }
  }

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
        _visitedTabs.contains(2)
            ? CartScreen(appState: widget.appState, apiClient: widget.apiClient)
            : const SizedBox.shrink(),
        _visitedTabs.contains(3)
            ? AuthScreen(appState: widget.appState, apiClient: widget.apiClient)
            : const SizedBox.shrink(),
      ],
    );

    return Scaffold(
      extendBody: true,
      body: SafeArea(bottom: false, child: body),
      bottomNavigationBar: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (widget.appState.compareItems.isNotEmpty)
            Padding(
              padding: const EdgeInsetsDirectional.fromSTEB(16, 0, 16, 8),
              child: _FloatingComparePill(
                count: widget.appState.compareItems.length,
                isArabic: isAr,
                onOpen: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(
                    builder: (_) => ComparisonScreen(
                      appState: widget.appState,
                      apiClient: widget.apiClient,
                    ),
                  ),
                ),
                onClear: widget.appState.clearCompare,
              ),
            ),
          _FloatingBottomNavBar(
            selectedIndex: idx,
            cartCount: widget.appState.cartCount,
            isArabic: isAr,
            onSelected: widget.appState.setNavIndex,
          ),
        ],
      ),
    );
  }
}

class _FloatingComparePill extends StatelessWidget {
  const _FloatingComparePill({
    required this.count,
    required this.isArabic,
    required this.onOpen,
    required this.onClear,
  });

  final int count;
  final bool isArabic;
  final VoidCallback onOpen;
  final VoidCallback onClear;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    return Material(
      color: accent,
      borderRadius: BorderRadius.circular(20),
      elevation: 0,
      child: InkWell(
        onTap: onOpen,
        borderRadius: BorderRadius.circular(20),
        child: Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(14, 8, 8, 8),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.compare_arrows_rounded, size: 17, color: Colors.white),
              const SizedBox(width: 8),
              Text(
                isArabic ? 'مقارنة ($count/4)' : 'Compare ($count/4)',
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 12.5,
                  fontWeight: FontWeight.w700,
                  fontFeatures: [FontFeature.tabularFigures()],
                ),
              ),
              const SizedBox(width: 6),
              InkWell(
                onTap: onClear,
                borderRadius: BorderRadius.circular(12),
                child: const Padding(
                  padding: EdgeInsets.all(3),
                  child: Icon(Icons.close_rounded, size: 15, color: Colors.white70),
                ),
              ),
            ],
          ),
        ),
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
            border: Border.all(
              color: isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder,
            ),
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
