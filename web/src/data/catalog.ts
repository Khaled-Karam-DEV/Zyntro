export type IllustrationKind =
  | "smartphone"
  | "laptop"
  | "tv"
  | "appliance"
  | "audio"
  | "gaming"
  | "smartwatch"
  | "speaker";

export interface CategoryItem {
  id: string;
  nameEn: string;
  nameAr: string;
  count: number;
  kind: IllustrationKind;
}

export interface ProductItem {
  id: string;
  titleEn: string;
  titleAr: string;
  brand: string;
  specChip: string;
  priceEgp: number;
  oldPriceEgp?: number;
  monthlyInstallmentEgp: number;
  rating: number;
  discountBadge?: string;
  kind: IllustrationKind;
}

export const categories: CategoryItem[] = [
  { id: "phones", nameEn: "Smartphones", nameAr: "الهواتف الذكية", count: 148, kind: "smartphone" },
  { id: "laptops", nameEn: "Laptops and PCs", nameAr: "لابتوب وكمبيوتر", count: 94, kind: "laptop" },
  { id: "tvs", nameEn: "4K OLED TVs", nameAr: "شاشات 4K OLED", count: 62, kind: "tv" },
  { id: "appliances", nameEn: "Home appliances", nameAr: "الأجهزة المنزلية", count: 185, kind: "appliance" },
  { id: "audio", nameEn: "Audio and earbuds", nameAr: "السماعات والصوتيات", count: 112, kind: "audio" },
  { id: "gaming", nameEn: "Gaming hardware", nameAr: "أجهزة الألعاب", count: 76, kind: "gaming" },
];

export const flashDeals: ProductItem[] = [
  {
    id: "deal-tv-65",
    titleEn: 'LG 65" C4 4K OLED Evo Smart TV',
    titleAr: "تلفزيون إل جي 65 بوصة 4K OLED ذكي",
    brand: "LG",
    specChip: "120Hz · Dolby Vision",
    priceEgp: 64999,
    oldPriceEgp: 79999,
    monthlyInstallmentEgp: 1805,
    rating: 4.9,
    discountBadge: "-19%",
    kind: "tv",
  },
  {
    id: "deal-ps5",
    titleEn: "PlayStation 5 Slim 1TB Console",
    titleAr: "بلايستيشن 5 سليم 1 تيرابايت",
    brand: "Sony",
    specChip: "4K HDR · 1TB NVMe SSD",
    priceEgp: 29499,
    oldPriceEgp: 34500,
    monthlyInstallmentEgp: 820,
    rating: 4.9,
    discountBadge: "-15%",
    kind: "gaming",
  },
  {
    id: "deal-fridge",
    titleEn: "Samsung Bespoke 580L Inverter Fridge",
    titleAr: "ثلاجة سامسونج إنفرتر 580 لتر",
    brand: "Samsung",
    specChip: "No-Frost · A++ energy",
    priceEgp: 42900,
    oldPriceEgp: 49500,
    monthlyInstallmentEgp: 1192,
    rating: 4.8,
    discountBadge: "-13%",
    kind: "appliance",
  },
  {
    id: "deal-macbook",
    titleEn: 'MacBook Air 15" M3 16GB / 512GB',
    titleAr: "ماك بوك إير 15 بوصة شريحة M3",
    brand: "Apple",
    specChip: "18h battery · Liquid Retina",
    priceEgp: 68500,
    oldPriceEgp: 74900,
    monthlyInstallmentEgp: 1903,
    rating: 5.0,
    discountBadge: "-9%",
    kind: "laptop",
  },
];

export const trendingProducts: ProductItem[] = [
  {
    id: "prod-earbuds",
    titleEn: "AirPods Pro 2 USB-C ANC",
    titleAr: "سماعة إيربودز برو 2 عزل ضوضاء",
    brand: "Apple",
    specChip: "Adaptive audio · 30h",
    priceEgp: 11499,
    oldPriceEgp: 13200,
    monthlyInstallmentEgp: 320,
    rating: 4.9,
    discountBadge: "-13%",
    kind: "audio",
  },
  {
    id: "prod-watch",
    titleEn: "Galaxy Watch Ultra Titanium 47mm",
    titleAr: "ساعة جالاكسي ألترا تيتانيوم",
    brand: "Samsung",
    specChip: "100m water · Dual GPS",
    priceEgp: 24999,
    oldPriceEgp: 28500,
    monthlyInstallmentEgp: 695,
    rating: 4.8,
    discountBadge: "-12%",
    kind: "smartwatch",
  },
  {
    id: "prod-phone",
    titleEn: "Galaxy S25 Ultra 512GB Titanium",
    titleAr: "هاتف جالاكسي S25 ألترا 512 جيجا",
    brand: "Samsung",
    specChip: "200MP · 512GB storage",
    priceEgp: 59999,
    oldPriceEgp: 65000,
    monthlyInstallmentEgp: 1667,
    rating: 4.9,
    discountBadge: "-8%",
    kind: "smartphone",
  },
  {
    id: "prod-speaker",
    titleEn: "Sonos Era 300 Spatial Wi-Fi Speaker",
    titleAr: "مكبر صوت سونوس Era 300 ذكي",
    brand: "Sonos",
    specChip: "Dolby Atmos · Wi-Fi 6",
    priceEgp: 21500,
    monthlyInstallmentEgp: 598,
    rating: 4.7,
    kind: "speaker",
  },
  {
    id: "prod-laptop-asus",
    titleEn: "ASUS ROG Zephyrus G16 RTX 4070",
    titleAr: "لابتوب أسوس ROG G16 للألعاب",
    brand: "ASUS",
    specChip: "240Hz OLED · 32GB RAM",
    priceEgp: 89900,
    oldPriceEgp: 97000,
    monthlyInstallmentEgp: 2498,
    rating: 4.9,
    discountBadge: "-7%",
    kind: "laptop",
  },
  {
    id: "prod-microwave",
    titleEn: "Tornado 36L Digital Grill Microwave",
    titleAr: "ميكروويف تورنيدو ديجيتال 36 لتر",
    brand: "Tornado",
    specChip: "1000W · Inverter grill",
    priceEgp: 8799,
    oldPriceEgp: 9999,
    monthlyInstallmentEgp: 245,
    rating: 4.6,
    discountBadge: "-12%",
    kind: "appliance",
  },
];
