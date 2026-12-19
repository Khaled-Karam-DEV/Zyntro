import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class WishlistScreen extends StatefulWidget {
  const WishlistScreen({
    super.key,
    required this.appState,
    this.apiClient,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<WishlistScreen> createState() => _WishlistScreenState();
}

class _WishlistScreenState extends State<WishlistScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  List<WishlistItemModel> _items = const [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _load();
  }

  @override
  void dispose() {
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _load() async {
    if (widget.appState.session == null) {
      if (mounted) setState(() => _loading = false);
      return;
    }
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final items = await _api.fetchWishlist(widget.appState);
      if (!mounted) return;
      setState(() => _items = items);
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _error = e.message);
    } catch (_) {
      if (!mounted) return;
      setState(() => _error = widget.appState.isArabic ? 'تعذر تحميل المفضلة.' : 'Unable to load wishlist.');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _moveToCart(WishlistItemModel item) async {
    try {
      await _api.moveWishlistToCart(widget.appState, item.productId);
      if (!mounted) return;
      setState(() => _items = _items.where((i) => i.productId != item.productId).toList());
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(widget.appState.isArabic ? 'تم النقل إلى السلة' : 'Moved to cart'),
        ),
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  Future<void> _remove(WishlistItemModel item) async {
    try {
      await _api.removeWishlistItem(widget.appState, item.productId);
      if (!mounted) return;
      setState(() => _items = _items.where((i) => i.productId != item.productId).toList());
    } catch (_) {}
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    return Scaffold(
      appBar: AppBar(title: Text(isAr ? 'المفضلة' : 'Wishlist')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : widget.appState.session == null
              ? Center(
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(
                      isAr ? 'سجّل الدخول لعرض المفضلة.' : 'Sign in to view your wishlist.',
                      textAlign: TextAlign.center,
                    ),
                  ),
                )
              : _error != null
                  ? Center(child: Text(_error!))
                  : _items.isEmpty
                      ? Center(
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              const Icon(Icons.favorite_border_rounded, size: 52, color: ZyntroColors.primary),
                              const SizedBox(height: 12),
                              Text(
                                isAr ? 'قائمة المفضلة فارغة' : 'Your wishlist is empty',
                                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
                              ),
                            ],
                          ),
                        )
                      : RefreshIndicator(
                          onRefresh: _load,
                          child: ListView.separated(
                            padding: const EdgeInsets.all(16),
                            itemCount: _items.length,
                            separatorBuilder: (_, _) => const SizedBox(height: 10),
                            itemBuilder: (_, idx) {
                              final item = _items[idx];
                              final url = _api.resolveMediaUrl(item.imageUrl);
                              return Container(
                                padding: const EdgeInsets.all(12),
                                decoration: BoxDecoration(
                                  color: Theme.of(context).cardColor,
                                  borderRadius: BorderRadius.circular(ZyntroRadii.card),
                                ),
                                child: Row(
                                  children: [
                                    Container(
                                      width: 68,
                                      height: 68,
                                      decoration: BoxDecoration(
                                        color: Theme.of(context).colorScheme.surfaceContainerHighest,
                                        borderRadius: BorderRadius.circular(10),
                                      ),
                                      clipBehavior: Clip.antiAlias,
                                      child: url != null
                                          ? Image.network(url, fit: BoxFit.contain, cacheWidth: 160)
                                          : const Icon(Icons.devices_rounded),
                                    ),
                                    const SizedBox(width: 12),
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            item.brandName,
                                            style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w600),
                                          ),
                                          Text(
                                            item.title,
                                            maxLines: 2,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(fontSize: 13.5, fontWeight: FontWeight.w700),
                                          ),
                                          const SizedBox(height: 4),
                                          Directionality(
                                            textDirection: TextDirection.ltr,
                                            child: Text(
                                              '${formatEgp(item.price)} ${isAr ? "ج.م" : "EGP"}',
                                              style: const TextStyle(
                                                fontSize: 13.5,
                                                fontWeight: FontWeight.w800,
                                                color: ZyntroColors.primary,
                                              ),
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                    Column(
                                      children: [
                                        IconButton(
                                          onPressed: () => _remove(item),
                                          icon: const Icon(Icons.delete_outline_rounded, size: 20),
                                        ),
                                        ElevatedButton(
                                          onPressed: item.inStock ? () => _moveToCart(item) : null,
                                          style: ElevatedButton.styleFrom(
                                            minimumSize: const Size(0, 32),
                                            padding: const EdgeInsets.symmetric(horizontal: 10),
                                          ),
                                          child: Text(
                                            isAr ? 'للسلة' : 'Move',
                                            style: const TextStyle(fontSize: 11.5),
                                          ),
                                        ),
                                      ],
                                    ),
                                  ],
                                ),
                              );
                            },
                          ),
                        ),
    );
  }
}
