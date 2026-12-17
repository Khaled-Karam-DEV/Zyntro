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

const VALID_SPEC_KEY = /^[a-zA-Z0-9_-]{1,64}$/;
const FORBIDDEN_SPEC_KEYS = new Set(["__proto__", "constructor", "prototype", "toString", "valueOf"]);
const MAX_SPEC_FILTERS = 15;
const MAX_FILTER_NUMBER = 1_000_000_000;
const MAX_RAW_PARAM_LENGTH = 512;

export function isSafeSpecKey(key: string): boolean {
  if (!VALID_SPEC_KEY.test(key) || FORBIDDEN_SPEC_KEYS.has(key)) {
    return false;
  }
  return !(key in Object.prototype);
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
    const bounded = raw.length > MAX_RAW_PARAM_LENGTH ? raw.slice(0, MAX_RAW_PARAM_LENGTH) : raw;
    for (const part of bounded.split(",")) {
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
  const minPrice = parseFiniteNumber(searchParams.get("minPrice"), 0, MAX_FILTER_NUMBER);
  const maxPrice = parseFiniteNumber(searchParams.get("maxPrice"), 0, MAX_FILTER_NUMBER);
  const inStock = searchParams.get("inStock") === "true";
  const discounted = searchParams.get("discounted") === "true";
  const minRating = parseFiniteNumber(searchParams.get("minRating"), 1, 5);

  const specValues: Record<string, string[]> = {};
  const specMin: Record<string, number> = {};
  const specMax: Record<string, number> = {};

  const seenKeys = Array.from(new Set(searchParams.keys()));
  const distinctSpecKeys = new Set<string>();
  for (const key of seenKeys) {
    if (key.startsWith("spec.")) {
      const specKey = key.slice(5).trim();
      if (!isSafeSpecKey(specKey)) continue;
      if (!distinctSpecKeys.has(specKey) && distinctSpecKeys.size >= MAX_SPEC_FILTERS) continue;
      const values = splitAndDedupe(searchParams.getAll(key), 20);
      if (values.length > 0) {
        distinctSpecKeys.add(specKey);
        specValues[specKey] = values;
      }
    } else if (key.startsWith("specMin.")) {
      const specKey = key.slice(8).trim();
      if (!isSafeSpecKey(specKey)) continue;
      if (!distinctSpecKeys.has(specKey) && distinctSpecKeys.size >= MAX_SPEC_FILTERS) continue;
      const num = parseFiniteNumber(searchParams.get(key), -MAX_FILTER_NUMBER, MAX_FILTER_NUMBER);
      if (num !== null) {
        distinctSpecKeys.add(specKey);
        specMin[specKey] = num;
      }
    } else if (key.startsWith("specMax.")) {
      const specKey = key.slice(8).trim();
      if (!isSafeSpecKey(specKey)) continue;
      if (!distinctSpecKeys.has(specKey) && distinctSpecKeys.size >= MAX_SPEC_FILTERS) continue;
      const num = parseFiniteNumber(searchParams.get(key), -MAX_FILTER_NUMBER, MAX_FILTER_NUMBER);
      if (num !== null) {
        distinctSpecKeys.add(specKey);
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
  if (
    state.minPrice !== null &&
    Number.isFinite(state.minPrice) &&
    state.minPrice >= 0 &&
    state.minPrice <= MAX_FILTER_NUMBER
  ) {
    qs.set("minPrice", String(state.minPrice));
  }
  if (
    state.maxPrice !== null &&
    Number.isFinite(state.maxPrice) &&
    state.maxPrice >= 0 &&
    state.maxPrice <= MAX_FILTER_NUMBER
  ) {
    qs.set("maxPrice", String(state.maxPrice));
  }
  if (state.inStock) {
    qs.set("inStock", "true");
  }
  if (state.discounted) {
    qs.set("discounted", "true");
  }
  if (state.minRating !== null && Number.isFinite(state.minRating) && state.minRating >= 1 && state.minRating <= 5) {
    qs.set("minRating", String(state.minRating));
  }

  const serializedSpecKeys = new Set<string>();
  for (const key of Object.keys(state.specValues).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const values = state.specValues[key];
    if (!values || values.length === 0) continue;
    let appended = false;
    for (const val of values.slice(0, 20)) {
      const clean = val.trim();
      if (clean) {
        qs.append(`spec.${key}`, clean);
        appended = true;
      }
    }
    if (appended) {
      serializedSpecKeys.add(key);
    }
  }
  for (const key of Object.keys(state.specMin).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const num = state.specMin[key];
    if (Number.isFinite(num) && Math.abs(num) <= MAX_FILTER_NUMBER) {
      serializedSpecKeys.add(key);
      qs.set(`specMin.${key}`, String(num));
    }
  }
  for (const key of Object.keys(state.specMax).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const num = state.specMax[key];
    if (Number.isFinite(num) && Math.abs(num) <= MAX_FILTER_NUMBER) {
      serializedSpecKeys.add(key);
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
