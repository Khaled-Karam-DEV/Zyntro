const VALID_SPEC_KEY = /^[a-zA-Z0-9_-]{1,64}$/;
const FORBIDDEN_SPEC_KEYS = new Set(["__proto__", "constructor", "prototype", "toString", "valueOf"]);

export const MAX_BRAND_FILTERS = 20;
export const MAX_SPEC_FILTERS = 15;
export const MAX_SPEC_VALUES_PER_FILTER = 20;
export const MAX_FILTER_NUMBER = 1_000_000_000;
export const MAX_RAW_PARAM_LENGTH = 512;

export function isSafeSpecKey(key: string): boolean {
  if (!VALID_SPEC_KEY.test(key) || FORBIDDEN_SPEC_KEYS.has(key)) {
    return false;
  }
  return !(key in Object.prototype);
}

export interface SearchQuerySerializeInput {
  q?: string;
  category?: string | null;
  brands?: string[];
  minPrice?: number | null;
  maxPrice?: number | null;
  inStock?: boolean;
  discounted?: boolean;
  minRating?: number | null;
  specValues?: Record<string, string[]>;
  specMin?: Record<string, number>;
  specMax?: Record<string, number>;
}

export function appendSearchFilterParams(
  qs: URLSearchParams,
  input: SearchQuerySerializeInput,
  categoryParamName: "category" | "dept" = "category"
): URLSearchParams {
  const trimmedQ = input.q?.trim().slice(0, 100) ?? "";
  if (trimmedQ) {
    qs.set("q", trimmedQ);
  }
  const cat = input.category?.trim();
  if (cat && cat !== "all") {
    qs.set(categoryParamName, cat);
  }
  for (const brand of (input.brands ?? []).slice(0, MAX_BRAND_FILTERS)) {
    const clean = brand.trim();
    if (clean) {
      qs.append("brand", clean);
    }
  }
  if (
    input.minPrice !== null &&
    input.minPrice !== undefined &&
    Number.isFinite(input.minPrice) &&
    input.minPrice >= 0 &&
    input.minPrice <= MAX_FILTER_NUMBER
  ) {
    qs.set("minPrice", String(input.minPrice));
  }
  if (
    input.maxPrice !== null &&
    input.maxPrice !== undefined &&
    Number.isFinite(input.maxPrice) &&
    input.maxPrice >= 0 &&
    input.maxPrice <= MAX_FILTER_NUMBER
  ) {
    qs.set("maxPrice", String(input.maxPrice));
  }
  if (input.inStock) {
    qs.set("inStock", "true");
  }
  if (input.discounted) {
    qs.set("discounted", "true");
  }
  if (
    input.minRating !== null &&
    input.minRating !== undefined &&
    Number.isFinite(input.minRating) &&
    input.minRating >= 1 &&
    input.minRating <= 5
  ) {
    qs.set("minRating", String(input.minRating));
  }

  const serializedSpecKeys = new Set<string>();
  const specValues = input.specValues ?? {};
  for (const key of Object.keys(specValues).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const values = specValues[key];
    if (!values || values.length === 0) continue;
    let appended = false;
    for (const val of values.slice(0, MAX_SPEC_VALUES_PER_FILTER)) {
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

  const specMin = input.specMin ?? {};
  for (const key of Object.keys(specMin).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const num = specMin[key];
    if (Number.isFinite(num) && Math.abs(num) <= MAX_FILTER_NUMBER) {
      serializedSpecKeys.add(key);
      qs.set(`specMin.${key}`, String(num));
    }
  }

  const specMax = input.specMax ?? {};
  for (const key of Object.keys(specMax).sort()) {
    if (!isSafeSpecKey(key)) continue;
    if (!serializedSpecKeys.has(key) && serializedSpecKeys.size >= MAX_SPEC_FILTERS) continue;
    const num = specMax[key];
    if (Number.isFinite(num) && Math.abs(num) <= MAX_FILTER_NUMBER) {
      serializedSpecKeys.add(key);
      qs.set(`specMax.${key}`, String(num));
    }
  }

  return qs;
}
