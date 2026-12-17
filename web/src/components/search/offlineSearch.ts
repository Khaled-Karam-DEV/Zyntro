import {
  categories,
  categorySlugToIllustrationKind,
  filterProductsByQuery,
  flashDeals,
  IllustrationKind,
  ProductItem,
  trendingProducts,
} from "@/data/catalog";
import { CatalogBrand, FacetOption, SearchFacets } from "@/lib/api";
import { Locale } from "@/lib/i18n";
import { SearchFilterState } from "./searchUrlParams";

const KIND_MAP: Record<string, IllustrationKind[]> = {
  phones: ["smartphone", "smartwatch"],
  laptops: ["laptop"],
  tvs: ["tv"],
  appliances: ["appliance"],
  audio: ["audio", "speaker"],
  gaming: ["gaming"],
};

function toSlug(name: string): string {
  return name.trim().toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
}

function resolveAllowedKinds(slug: string | null): IllustrationKind[] | null {
  if (!slug || slug === "all") return null;
  if (KIND_MAP[slug]) return KIND_MAP[slug];
  for (const cat of categories) {
    if (cat.id === slug || cat.subcategories.some((sub) => sub.slug === slug)) {
      return KIND_MAP[cat.id] ?? [categorySlugToIllustrationKind(slug)];
    }
  }
  return [categorySlugToIllustrationKind(slug)];
}

export interface OfflineSearchResult {
  items: ProductItem[];
  totalItems: number;
  totalPages: number;
  facets: SearchFacets;
}

export function runOfflineSearch(
  state: SearchFilterState,
  locale: Locale,
  pageSize: number,
  knownBrands: CatalogBrand[] = []
): OfflineSearchResult {
  const combined = [...flashDeals, ...trendingProducts].map((item) => ({
    ...item,
    title: locale === "ar" ? item.titleAr : item.titleEn,
  }));

  const allowedKinds = resolveAllowedKinds(state.category);
  const byCategory = allowedKinds
    ? combined.filter((item) => allowedKinds.includes(item.kind))
    : combined;

  const byQuery = state.q.trim() ? filterProductsByQuery(byCategory, state.q) : byCategory;

  const prices = byQuery.map((item) => item.priceEgp);
  const minBound = prices.length > 0 ? Math.min(...prices) : null;
  const maxBound = prices.length > 0 ? Math.max(...prices) : null;

  const brandMap = new Map<string, { label: string; count: number }>();
  for (const b of knownBrands) {
    brandMap.set(b.slug, { label: b.name, count: 0 });
  }
  for (const item of byQuery) {
    const slug = toSlug(item.brand);
    const existing = brandMap.get(slug);
    if (existing) {
      existing.count += 1;
    } else {
      brandMap.set(slug, { label: item.brand, count: 1 });
    }
  }

  const brandOptions: FacetOption[] = Array.from(brandMap.entries())
    .filter(([slug, meta]) => meta.count > 0 || state.brands.includes(slug))
    .map(([slug, meta]) => ({
      value: slug,
      label: meta.label,
      count: meta.count,
      selected: state.brands.includes(slug),
      level: null,
    }));

  const categoryOptions: FacetOption[] = categories.map((cat) => {
    const kinds = KIND_MAP[cat.id] ?? [];
    const count = combined.filter((p) => kinds.includes(p.kind)).length;
    return {
      value: cat.id,
      label: locale === "ar" ? cat.nameAr : cat.nameEn,
      count,
      selected: state.category === cat.id,
      level: 1,
    };
  });

  const filtered = byQuery.filter((item) => {
    const brandSlug = toSlug(item.brand);
    if (state.brands.length > 0 && !state.brands.includes(brandSlug)) {
      return false;
    }
    if (state.minPrice !== null && item.priceEgp < state.minPrice) {
      return false;
    }
    if (state.maxPrice !== null && item.priceEgp > state.maxPrice) {
      return false;
    }
    if (state.inStock && item.inStock === false) {
      return false;
    }
    if (state.discounted && !item.discountBadge) {
      return false;
    }
    if (state.minRating !== null && item.rating < state.minRating) {
      return false;
    }
    return true;
  });

  const sorted = [...filtered];
  if (state.sort === "price_asc") {
    sorted.sort((a, b) => a.priceEgp - b.priceEgp);
  } else if (state.sort === "price_desc") {
    sorted.sort((a, b) => b.priceEgp - a.priceEgp);
  } else if (state.sort === "rating_desc") {
    sorted.sort((a, b) => b.rating - a.rating);
  }

  const totalItems = sorted.length;
  const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));
  const clampedPage = Math.min(state.page, totalPages - 1);
  const start = Math.max(0, clampedPage) * pageSize;

  return {
    items: sorted.slice(start, start + pageSize),
    totalItems,
    totalPages,
    facets: {
      categories: categoryOptions,
      brands: brandOptions,
      priceRange: {
        min: minBound,
        max: maxBound,
        selectedMin: state.minPrice,
        selectedMax: state.maxPrice,
      },
      inStockCount: byQuery.filter((i) => i.inStock !== false).length,
      discountedCount: byQuery.filter((i) => Boolean(i.discountBadge)).length,
      specs: [],
    },
  };
}
