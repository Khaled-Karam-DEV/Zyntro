import { SearchSortOption } from "@/lib/api";

export interface SearchFilterState {
  q: string;
  category: string | null;
  brands: string[];
  minPrice: number | null;
  maxPrice: number | null;
  inStock: boolean;
  discounted: boolean;
  minRating: number | null;
  specValues: Record<string, string[]>;
  specMin: Record<string, number>;
  specMax: Record<string, number>;
  sort: SearchSortOption;
  page: number;
}

export interface SearchUrlOptions {
  categoryParamName?: "category" | "dept";
  defaultSort?: SearchSortOption;
}

const VALID_SORTS = new Set<SearchSortOption>([
  "relevance",
  "featured",
  "price_asc",
  "price_desc",
  "rating_desc",
  "newest",
]);

type QueryReadable = Pick<URLSearchParams, "get" | "getAll" | "keys">;

function splitAndDedupe(rawValues: string[], maxItems?: number): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of rawValues) {
    for (const part of raw.split(",")) {
      const clean = part.trim();
      if (!clean || seen.has(clean)) continue;
      seen.add(clean);
      out.push(clean);
      if (maxItems !== undefined && out.length >= maxItems) {
        return out;
      }
    }
  }
  return out;
}

function parseFiniteNumber(raw: string | null, minAllowed?: number, maxAllowed?: number): number | null {
  if (!raw || !raw.trim()) return null;
  const num = Number(raw.trim());
  if (!Number.isFinite(num)) return null;
  if (minAllowed !== undefined && num < minAllowed) return null;
  if (maxAllowed !== undefined && num > maxAllowed) return null;
  return num;
}

export function getDefaultSort(q: string, override?: SearchSortOption): SearchSortOption {
  if (override) return override;
  return q.trim() ? "relevance" : "featured";
}

export function parseSearchUrlParams(
  searchParams: QueryReadable,
  options: SearchUrlOptions = {}
): SearchFilterState {
  const rawQ = searchParams.get("q")?.trim() ?? "";
  const q = rawQ.slice(0, 100);

  const primaryCatKey = options.categoryParamName ?? "category";
  const secondaryCatKey = primaryCatKey === "dept" ? "category" : "dept";
  const rawCat = (searchParams.get(primaryCatKey) ?? searchParams.get(secondaryCatKey) ?? "").trim();
  const category = rawCat && rawCat.toLowerCase() !== "all" ? rawCat : null;

  const brands = splitAndDedupe(searchParams.getAll("brand"), 20);
  const minPrice = parseFiniteNumber(searchParams.get("minPrice"), 0);
  const maxPrice = parseFiniteNumber(searchParams.get("maxPrice"), 0);
  const inStock = searchParams.get("inStock") === "true";
  const discounted = searchParams.get("discounted") === "true";
  const minRating = parseFiniteNumber(searchParams.get("minRating"), 1, 5);

  const specValues: Record<string, string[]> = {};
  const specMin: Record<string, number> = {};
  const specMax: Record<string, number> = {};

  const seenKeys = Array.from(new Set(searchParams.keys()));
  for (const key of seenKeys) {
    if (key.startsWith("spec.")) {
      const specKey = key.slice(5).trim();
      if (!specKey) continue;
      const values = splitAndDedupe(searchParams.getAll(key), 20);
      if (values.length > 0) {
        specValues[specKey] = values;
      }
    } else if (key.startsWith("specMin.")) {
      const specKey = key.slice(8).trim();
      if (!specKey) continue;
      const num = parseFiniteNumber(searchParams.get(key));
      if (num !== null) {
        specMin[specKey] = num;
      }
    } else if (key.startsWith("specMax.")) {
      const specKey = key.slice(8).trim();
      if (!specKey) continue;
      const num = parseFiniteNumber(searchParams.get(key));
      if (num !== null) {
        specMax[specKey] = num;
      }
    }
  }

  const rawSort = (searchParams.get("sort") ?? "").trim() as SearchSortOption;
  const fallbackSort = getDefaultSort(q, options.defaultSort);
  let sort: SearchSortOption = VALID_SORTS.has(rawSort) ? rawSort : fallbackSort;
  if (!q && sort === "relevance") {
    sort = options.defaultSort ?? "featured";
  }

  const rawPage = parseFiniteNumber(searchParams.get("page"), 0, 500);
  const page = rawPage !== null ? Math.floor(rawPage) : 0;

  return {
    q,
    category,
    brands,
    minPrice,
    maxPrice,
    inStock,
    discounted,
    minRating,
    specValues,
    specMin,
    specMax,
    sort,
    page,
  };
}

export function serializeSearchUrlParams(
  state: SearchFilterState,
  options: SearchUrlOptions = {}
): URLSearchParams {
  const qs = new URLSearchParams();
  const categoryKey = options.categoryParamName ?? "category";

  const trimmedQ = state.q.trim().slice(0, 100);
  if (trimmedQ) {
    qs.set("q", trimmedQ);
  }
  if (state.category && state.category !== "all") {
    qs.set(categoryKey, state.category);
  }
  for (const brand of state.brands.slice(0, 20)) {
    const clean = brand.trim();
    if (clean) qs.append("brand", clean);
  }
  if (state.minPrice !== null && Number.isFinite(state.minPrice) && state.minPrice >= 0) {
    qs.set("minPrice", String(state.minPrice));
  }
  if (state.maxPrice !== null && Number.isFinite(state.maxPrice) && state.maxPrice >= 0) {
    qs.set("maxPrice", String(state.maxPrice));
  }
  if (state.inStock) {
    qs.set("inStock", "true");
  }
  if (state.discounted) {
    qs.set("discounted", "true");
  }
  if (state.minRating !== null && Number.isFinite(state.minRating) && state.minRating >= 1) {
    qs.set("minRating", String(state.minRating));
  }

  for (const key of Object.keys(state.specValues).sort()) {
    const values = state.specValues[key];
    if (!values || values.length === 0) continue;
    for (const val of values.slice(0, 20)) {
      const clean = val.trim();
      if (clean) qs.append(`spec.${key}`, clean);
    }
  }
  for (const key of Object.keys(state.specMin).sort()) {
    const num = state.specMin[key];
    if (Number.isFinite(num)) {
      qs.set(`specMin.${key}`, String(num));
    }
  }
  for (const key of Object.keys(state.specMax).sort()) {
    const num = state.specMax[key];
    if (Number.isFinite(num)) {
      qs.set(`specMax.${key}`, String(num));
    }
  }

  const implicitDefault = getDefaultSort(trimmedQ, options.defaultSort);
  if (state.sort && state.sort !== implicitDefault) {
    qs.set("sort", state.sort);
  }
  if (state.page > 0) {
    qs.set("page", String(Math.min(500, Math.floor(state.page))));
  }

  return qs;
}

export function buildSearchHref(
  partial: Partial<SearchFilterState>,
  basePath = "/search",
  options: SearchUrlOptions = {}
): string {
  const fullState: SearchFilterState = {
    q: partial.q ?? "",
    category: partial.category ?? null,
    brands: partial.brands ?? [],
    minPrice: partial.minPrice ?? null,
    maxPrice: partial.maxPrice ?? null,
    inStock: partial.inStock ?? false,
    discounted: partial.discounted ?? false,
    minRating: partial.minRating ?? null,
    specValues: partial.specValues ?? {},
    specMin: partial.specMin ?? {},
    specMax: partial.specMax ?? {},
    sort: partial.sort ?? getDefaultSort(partial.q ?? "", options.defaultSort),
    page: partial.page ?? 0,
  };
  const qs = serializeSearchUrlParams(fullState, options);
  const str = qs.toString();
  return str ? `${basePath}?${str}` : basePath;
}

export function countActiveFilters(
  state: SearchFilterState,
  includeCategory = true
): number {
  let count = 0;
  if (includeCategory && state.category) count += 1;
  count += state.brands.length;
  if (state.minPrice !== null || state.maxPrice !== null) count += 1;
  if (state.inStock) count += 1;
  if (state.discounted) count += 1;
  if (state.minRating !== null) count += 1;

  for (const values of Object.values(state.specValues)) {
    count += values.length;
  }

  const numericSpecKeys = new Set([
    ...Object.keys(state.specMin),
    ...Object.keys(state.specMax),
  ]);
  count += numericSpecKeys.size;
  return count;
}

export function clearAllFilters(
  state: SearchFilterState,
  options: { preserveCategory?: boolean; preserveQuery?: boolean; defaultSort?: SearchSortOption } = {}
): SearchFilterState {
  const nextQ = options.preserveQuery ? state.q : "";
  const nextCategory = options.preserveCategory ? state.category : null;
  return {
    q: nextQ,
    category: nextCategory,
    brands: [],
    minPrice: null,
    maxPrice: null,
    inStock: false,
    discounted: false,
    minRating: null,
    specValues: {},
    specMin: {},
    specMax: {},
    sort: getDefaultSort(nextQ, options.defaultSort),
    page: 0,
  };
}
