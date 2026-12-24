import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';

bool get isFlutterWidgetTest =>
    kDebugMode && WidgetsBinding.instance.runtimeType.toString().contains('Test');

enum HardwareKind {
  smartphone,
  laptop,
  tv,
  appliance,
  audio,
  gaming,
  smartwatch,
  speaker,
}

HardwareKind hardwareKindFromIconKey(String iconKey) {
  return switch (iconKey.toLowerCase()) {
    'laptop' => HardwareKind.laptop,
    'tv' => HardwareKind.tv,
    'appliance' => HardwareKind.appliance,
    'audio' => HardwareKind.audio,
    'gaming' => HardwareKind.gaming,
    'smartwatch' => HardwareKind.smartwatch,
    'speaker' => HardwareKind.speaker,
    _ => HardwareKind.smartphone,
  };
}

HardwareKind hardwareKindFromCategorySlug(String slug) {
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

class CategoryModel {
  const CategoryModel({
    required this.id,
    required this.nameEn,
    required this.nameAr,
    required this.count,
    required this.kind,
  });

  final String id;
  final String nameEn;
  final String nameAr;
  final int count;
  final HardwareKind kind;
}

class ProductModel {
  const ProductModel({
    required this.id,
    required this.titleEn,
    required this.titleAr,
    required this.brand,
    required this.specChip,
    required this.priceEgp,
    this.oldPriceEgp,
    required this.monthlyInstallmentEgp,
    required this.rating,
    this.badgeEn,
    this.badgeAr,
    required this.kind,
    this.slug,
    this.imageUrl,
    this.reviewCount = 0,
    this.inStock = true,
    this.hasVariants = false,
    this.hasWarranty = false,
    this.categorySlug,
    this.categoryName,
  });

  final String id;
  final String titleEn;
  final String titleAr;
  final String brand;
  final String specChip;
  final int priceEgp;
  final int? oldPriceEgp;
  final int monthlyInstallmentEgp;
  final double rating;
  final String? badgeEn;
  final String? badgeAr;
  final HardwareKind kind;
  final String? slug;
  final String? imageUrl;
  final int reviewCount;
  final bool inStock;
  final bool hasVariants;
  final bool hasWarranty;
  final String? categorySlug;
  final String? categoryName;
}

const mockCategories = [
  CategoryModel(
    id: 'phones',
    nameEn: 'Smartphones',
    nameAr: 'الهواتف الذكية',
    count: 20,
    kind: HardwareKind.smartphone,
  ),
  CategoryModel(
    id: 'smartwatches',
    nameEn: 'Smartwatches',
    nameAr: 'ساعات ذكية',
    count: 20,
    kind: HardwareKind.smartwatch,
  ),
  CategoryModel(
    id: 'laptops',
    nameEn: 'Laptops',
    nameAr: 'لابتوب',
    count: 20,
    kind: HardwareKind.laptop,
  ),
  CategoryModel(
    id: 'tvs',
    nameEn: '4K OLED TVs',
    nameAr: 'شاشات 4K',
    count: 20,
    kind: HardwareKind.tv,
  ),
  CategoryModel(
    id: 'appliances',
    nameEn: 'Appliances',
    nameAr: 'أجهزة منزلية',
    count: 40,
    kind: HardwareKind.appliance,
  ),
  CategoryModel(
    id: 'audio',
    nameEn: 'Audio',
    nameAr: 'صوتيات',
    count: 20,
    kind: HardwareKind.audio,
  ),
  CategoryModel(
    id: 'gaming',
    nameEn: 'Gaming',
    nameAr: 'الألعاب',
    count: 20,
    kind: HardwareKind.gaming,
  ),
];

/// Folder with the demo product photos (source: `mobile/web/demo-products`).
/// Set only for the public web demo; without it, the offline catalog shows icons.
const String _demoPhotosUrl = String.fromEnvironment('DEMO_PHOTOS_URL');
const bool _hasDemoPhotos = _demoPhotosUrl != '';

const mockProducts = [
  ProductModel(
    id: 'deal-tv-65',
    titleEn: 'LG 65" C4 4K OLED Evo Smart TV',
    titleAr: 'تلفزيون إل جي 65 بوصة 4K OLED',
    brand: 'LG',
    specChip: '120Hz · Dolby Vision',
    priceEgp: 64999,
    oldPriceEgp: 79999,
    monthlyInstallmentEgp: 1805,
    rating: 4.9,
    badgeEn: '19% off',
    badgeAr: 'خصم 19%',
    kind: HardwareKind.tv,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/lg-oled-c4-65.jpg' : null,
  ),
  ProductModel(
    id: 'deal-ps5',
    titleEn: 'PlayStation 5 Slim 1TB Console',
    titleAr: 'بلايستيشن 5 سليم 1 تيرابايت',
    brand: 'Sony',
    specChip: '4K HDR · Ultra SSD',
    priceEgp: 29499,
    oldPriceEgp: 34500,
    monthlyInstallmentEgp: 820,
    rating: 4.9,
    badgeEn: 'Popular',
    badgeAr: 'الأكثر طلباً',
    kind: HardwareKind.gaming,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/playstation-5-slim.jpg' : null,
  ),
  ProductModel(
    id: 'prod-phone',
    titleEn: 'Galaxy S26 Ultra 512GB Titanium',
    titleAr: 'جالاكسي S26 ألترا 512 جيجا',
    brand: 'Samsung',
    specChip: '200MP · Snapdragon 8',
    priceEgp: 59999,
    oldPriceEgp: 65000,
    monthlyInstallmentEgp: 1667,
    rating: 4.9,
    badgeEn: '8% off',
    badgeAr: 'خصم 8%',
    kind: HardwareKind.smartphone,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/galaxy-s26-ultra.jpg' : null,
  ),
  ProductModel(
    id: 'prod-earbuds',
    titleEn: 'AirPods Pro 2 USB-C ANC',
    titleAr: 'إيربودز برو 2 عزل ضوضاء',
    brand: 'Apple',
    specChip: 'Adaptive Audio · 30h',
    priceEgp: 11499,
    oldPriceEgp: 13200,
    monthlyInstallmentEgp: 320,
    rating: 4.9,
    badgeEn: 'Popular',
    badgeAr: 'الأكثر طلباً',
    kind: HardwareKind.audio,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/airpods-pro-2.jpg' : null,
  ),
  ProductModel(
    id: 'deal-macbook',
    titleEn: 'MacBook Air 15" M3 16GB/512GB',
    titleAr: 'ماك بوك إير 15 بوصة M3',
    brand: 'Apple',
    specChip: '18h Battery · Liquid Retina',
    priceEgp: 68500,
    oldPriceEgp: 74900,
    monthlyInstallmentEgp: 1903,
    rating: 5.0,
    badgeEn: 'New',
    badgeAr: 'جديد',
    kind: HardwareKind.laptop,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/macbook-air-15.jpg' : null,
  ),
  ProductModel(
    id: 'prod-watch',
    titleEn: 'Galaxy Watch Ultra Titanium',
    titleAr: 'ساعة جالاكسي ألترا تيتانيوم',
    brand: 'Samsung',
    specChip: '100m Water · Dual GPS',
    priceEgp: 24999,
    oldPriceEgp: 28500,
    monthlyInstallmentEgp: 695,
    rating: 4.8,
    badgeEn: 'New',
    badgeAr: 'جديد',
    kind: HardwareKind.smartwatch,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/galaxy-watch-ultra.jpg' : null,
  ),
  ProductModel(
    id: 'deal-fridge',
    titleEn: 'Samsung Bespoke 580L Inverter Fridge',
    titleAr: 'ثلاجة سامسونج إنفرتر 580 لتر',
    brand: 'Samsung',
    specChip: 'No-Frost · A++ energy',
    priceEgp: 42900,
    oldPriceEgp: 49500,
    monthlyInstallmentEgp: 1192,
    rating: 4.8,
    badgeEn: '-13%',
    badgeAr: '-13%',
    kind: HardwareKind.appliance,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/samsung-bespoke-fridge.jpg' : null,
  ),
  ProductModel(
    id: 'prod-speaker',
    titleEn: 'Sonos Era 300 Spatial Wi-Fi Speaker',
    titleAr: 'مكبر صوت سونوس Era 300 ذكي',
    brand: 'Sonos',
    specChip: 'Dolby Atmos · Wi-Fi 6',
    priceEgp: 21500,
    monthlyInstallmentEgp: 598,
    rating: 4.7,
    kind: HardwareKind.speaker,
    imageUrl: _hasDemoPhotos ? '$_demoPhotosUrl/sonos-era-300.jpg' : null,
  ),
];
