import type { FlashDealItem, MegaMenuNode, ProductCard } from "@/lib/api";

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
  subcategories: { slug: string; nameEn: string; nameAr: string }[];
}

export interface ProductItem {
  id: string;
  slug?: string;
  title?: string;
  titleEn: string;
  titleAr: string;
  brand: string;
  specChip: string;
  priceEgp: number;
  oldPriceEgp?: number;
  monthlyInstallmentEgp: number;
  rating: number;
  reviewCount?: number;
  discountBadge?: string;
  imageUrl?: string | null;
  inStock?: boolean;
  hasVariants?: boolean;
  hasWarranty?: boolean;
  kind: IllustrationKind;
}

const VALID_KINDS: Set<string> = new Set([
  "smartphone",
  "laptop",
  "tv",
  "appliance",
  "audio",
  "gaming",
  "smartwatch",
  "speaker",
]);

export function toIllustrationKind(iconKey: string): IllustrationKind {
  return VALID_KINDS.has(iconKey) ? (iconKey as IllustrationKind) : "smartphone";
}

export function categorySlugToIllustrationKind(slug: string): IllustrationKind {
  const s = slug.toLowerCase();
  if (s.includes("watch")) return "smartwatch";
  if (s.includes("laptop") || s.includes("ultrabook") || s.includes("apple-silicon")) return "laptop";
  if (s.includes("tv") || s.includes("oled") || s.includes("qled")) return "tv";
  if (s.includes("fridge") || s.includes("refrigerator") || s.includes("microwave") || s.includes("appliance")) {
    return "appliance";
  }
  if (s.includes("speaker")) return "speaker";
  if (s.includes("audio") || s.includes("earbud") || s.includes("anc")) return "audio";
  if (s.includes("ps5") || s.includes("console") || s.includes("controller") || s.includes("gaming")) {
    return "gaming";
  }
  return "smartphone";
}

export function mapProductCardToItem(card: ProductCard): ProductItem {
  return {
    id: card.id,
    slug: card.slug,
    title: card.name,
    titleEn: card.name,
    titleAr: card.name,
    brand: card.brandName,
    specChip: card.shortDescription ?? card.modelNumber ?? card.categoryName,
    priceEgp: card.minPrice,
    oldPriceEgp: card.compareAtPrice && card.compareAtPrice > card.minPrice ? card.compareAtPrice : undefined,
    monthlyInstallmentEgp: Math.max(1, Math.round(card.minPrice / 12)),
    rating: card.averageRating > 0 ? card.averageRating : 4.8,
    reviewCount: card.reviewCount,
    discountBadge: card.discountPercent && card.discountPercent > 0 ? `-${card.discountPercent}%` : undefined,
    imageUrl: card.primaryImageUrl,
    inStock: card.inStock,
    hasVariants: card.hasVariants,
    hasWarranty: card.hasWarranty,
    kind: categorySlugToIllustrationKind(card.categorySlug),
  };
}

export function mapDealToProduct(deal: FlashDealItem): ProductItem {
  return {
    id: deal.id,
    title: deal.title,
    titleEn: deal.title,
    titleAr: deal.title,
    brand: deal.brand,
    specChip: deal.specSummary,
    priceEgp: deal.dealPrice,
    oldPriceEgp: deal.originalPrice > deal.dealPrice ? deal.originalPrice : undefined,
    monthlyInstallmentEgp: deal.monthlyInstallment,
    rating: deal.rating,
    discountBadge: deal.discountPercent > 0 ? `-${deal.discountPercent}%` : undefined,
    kind: toIllustrationKind(deal.iconKey),
  };
}

export function buildFallbackMegaMenu(locale: "en" | "ar"): MegaMenuNode[] {
  return categories.map((cat) => ({
    id: cat.id,
    slug: cat.id,
    name: locale === "ar" ? cat.nameAr : cat.nameEn,
    iconKey: cat.kind,
    itemCount: cat.count,
    children: cat.subcategories.map((sub) => ({
      id: sub.slug,
      slug: sub.slug,
      name: locale === "ar" ? sub.nameAr : sub.nameEn,
      iconKey: cat.kind,
      itemCount: Math.max(12, Math.floor(cat.count / 3)),
      children: [],
    })),
  }));
}

export function filterProductsByQuery(items: ProductItem[], query: string): ProductItem[] {
  const q = query.trim().toLowerCase();
  if (!q) return items;
  return items.filter((item) => {
    const titleMatch = item.title ? item.title.toLowerCase().includes(q) : false;
    return (
      titleMatch ||
      item.titleEn.toLowerCase().includes(q) ||
      item.titleAr.toLowerCase().includes(q) ||
      item.brand.toLowerCase().includes(q) ||
      item.specChip.toLowerCase().includes(q)
    );
  });
}

export const categories: CategoryItem[] = [
  {
    id: "phones",
    nameEn: "Smartphones",
    nameAr: "الهواتف الذكية",
    count: 40,
    kind: "smartphone",
    subcategories: [
      { slug: "flagship-phones", nameEn: "Flagship phones", nameAr: "هواتف رائدة" },
      { slug: "5g-flagships", nameEn: "5G Android and iOS", nameAr: "هواتف 5G" },
      { slug: "smartwatches", nameEn: "Smartwatches", nameAr: "ساعات ذكية" },
    ],
  },
  {
    id: "laptops",
    nameEn: "Laptops and PCs",
    nameAr: "لابتوب وكمبيوتر",
    count: 20,
    kind: "laptop",
    subcategories: [
      { slug: "ultrabooks", nameEn: "Ultrabooks", nameAr: "ألترابوك" },
      { slug: "apple-silicon", nameEn: "M-series notebooks", nameAr: "أجهزة M-series" },
      { slug: "gaming-laptops", nameEn: "Gaming laptops", nameAr: "لابتوب للألعاب" },
    ],
  },
  {
    id: "tvs",
    nameEn: "4K OLED TVs",
    nameAr: "شاشات 4K OLED",
    count: 20,
    kind: "tv",
    subcategories: [
      { slug: "oled-tvs", nameEn: "OLED TVs", nameAr: "شاشات OLED" },
      { slug: "65-inch-oled", nameEn: "65-inch 120Hz OLED", nameAr: "شاشات 65 بوصة 120Hz" },
      { slug: "qled-tvs", nameEn: "QLED and Mini-LED", nameAr: "شاشات QLED" },
    ],
  },
  {
    id: "appliances",
    nameEn: "Home appliances",
    nameAr: "الأجهزة المنزلية",
    count: 40,
    kind: "appliance",
    subcategories: [
      { slug: "refrigerators", nameEn: "Refrigerators", nameAr: "ثلاجات" },
      { slug: "inverter-fridges", nameEn: "Inverter no-frost", nameAr: "ثلاجات إنفرتر نوفروست" },
      { slug: "microwaves", nameEn: "Microwaves and ovens", nameAr: "ميكروويف وأفران" },
    ],
  },
  {
    id: "audio",
    nameEn: "Audio and earbuds",
    nameAr: "السماعات والصوتيات",
    count: 20,
    kind: "audio",
    subcategories: [
      { slug: "wireless-earbuds", nameEn: "Wireless earbuds", nameAr: "سماعات لاسلكية" },
      { slug: "anc-earbuds", nameEn: "Active noise cancelling", nameAr: "عزل ضوضاء نشط" },
      { slug: "smart-speakers", nameEn: "Smart speakers", nameAr: "مكبرات صوت ذكية" },
    ],
  },
  {
    id: "gaming",
    nameEn: "Gaming hardware",
    nameAr: "أجهزة الألعاب",
    count: 20,
    kind: "gaming",
    subcategories: [
      { slug: "consoles", nameEn: "Consoles", nameAr: "منصات ألعاب" },
      { slug: "ps5-bundles", nameEn: "PS5 consoles and bundles", nameAr: "بلايستيشن 5" },
      { slug: "controllers", nameEn: "Controllers and gear", nameAr: "أذرع تحكم وإكسسوارات" },
    ],
  },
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
