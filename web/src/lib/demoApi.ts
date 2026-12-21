import {
  ApiClientError,
  type ApiEnvelope,
  type CartItemDto,
  type CartPayload,
  type CatalogBrand,
  type CatalogCategoryDetail,
  type CatalogCategoryNode,
  type ComparedProduct,
  type ComparisonSpecGroup,
  type DeliveryBranch,
  type DeliveryEstimate,
  type DeliveryZone,
  type DeliveryZonesResponse,
  type FacetOption,
  type FulfillmentType,
  type HomepageData,
  type InstallmentCalculationResponseDto,
  type MegaMenuNode,
  type OAuthProviders,
  type PagedResponse,
  type PickupStore,
  type PickupStoresResponse,
  type ProductCard,
  type ProductComparisonResponse,
  type ProductDetail,
  type ProductReviewsPage,
  type ProductSellerOffersResponseDto,
  type SearchResponse,
  type SearchSuggestResponse,
  type WishlistItemDto,
} from "./api";

type Locale = "en" | "ar";

interface StoredCartItem {
  sku: string;
  quantity: number;
}

interface StoredCart {
  items: StoredCartItem[];
  couponCode: string | null;
}

interface StoredWishlistItem {
  productId: string;
  sku: string;
  addedAt: string;
}

const DEMO_CART_KEY = "zyntro_demo_cart_v1";
const DEMO_WISHLIST_KEY = "zyntro_demo_wishlist_v1";
const DEMO_COUPON_CODE = "ZYNTRO10";
const DEMO_MUTATION_MESSAGE =
  "Live portfolio demo — full checkout, auth & admin run locally with Spring Boot, PostgreSQL, MongoDB, Redis & Typesense.";
const HEAVY_CATEGORY_SLUGS = new Set(["refrigerators", "microwaves", "tvs", "appliances"]);

const dataCache = new Map<string, Promise<unknown>>();

function ok<T>(data: T): ApiEnvelope<T> {
  return {
    success: true,
    data,
    timestamp: new Date().toISOString(),
  };
}

function normalizeLocale(raw: string | null | undefined): Locale {
  return raw === "ar" ? "ar" : "en";
}

function loadDemoJson<T>(filename: string): Promise<T> {
  const cached = dataCache.get(filename);
  if (cached) return cached as Promise<T>;
  const promise = fetch(`/demo-data/${filename}`).then(async (res) => {
    if (!res.ok) {
      dataCache.delete(filename);
      throw new ApiClientError(res.status, "DEMO_DATA_MISSING", `Failed to load ${filename}`);
    }
    return (await res.json()) as T;
  });
  dataCache.set(filename, promise);
  return promise;
}

function safeReadStorage<T>(key: string, fallback: T): T {
  if (typeof window === "undefined") return fallback;
  try {
    const raw = window.localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

function safeWriteStorage(key: string, value: unknown): void {
  if (typeof window === "undefined") return;
  try {
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore storage quota or privacy-mode errors.
  }
}

function parseJsonBody(body: BodyInit | null | undefined): Record<string, unknown> {
  if (typeof body !== "string" || !body) return {};
  try {
    return JSON.parse(body) as Record<string, unknown>;
  } catch {
    return {};
  }
}

function flattenCategories(nodes: CatalogCategoryNode[]): CatalogCategoryNode[] {
  const out: CatalogCategoryNode[] = [];
  for (const node of nodes) {
    out.push(node);
    if (node.children?.length) {
      out.push(...flattenCategories(node.children));
    }
  }
  return out;
}

function findCategoryNode(
  nodes: CatalogCategoryNode[],
  slug: string
): CatalogCategoryNode | null {
  for (const node of nodes) {
    if (node.slug === slug) return node;
    if (node.children?.length) {
      const found = findCategoryNode(node.children, slug);
      if (found) return found;
    }
  }
  return null;
}

function collectCategorySlugs(node: CatalogCategoryNode): Set<string> {
  const out = new Set<string>([node.slug]);
  for (const child of node.children ?? []) {
    for (const s of collectCategorySlugs(child)) out.add(s);
  }
  return out;
}

function findParentSlug(
  nodes: CatalogCategoryNode[],
  targetSlug: string,
  parentSlug: string | null = null
): string | null {
  for (const node of nodes) {
    if (node.slug === targetSlug) return parentSlug;
    if (node.children?.length) {
      const found = findParentSlug(node.children, targetSlug, node.slug);
      if (found !== null) return found;
    }
  }
  return null;
}

function sortProducts(items: ProductCard[], sort: string | null | undefined): ProductCard[] {
  const list = [...items];
  switch (sort) {
    case "price_asc":
      return list.sort((a, b) => a.minPrice - b.minPrice);
    case "price_desc":
      return list.sort((a, b) => b.minPrice - a.minPrice);
    case "rating_desc":
      return list.sort((a, b) => b.averageRating - a.averageRating || b.reviewCount - a.reviewCount);
    case "featured":
      return list.sort((a, b) => Number(b.featured) - Number(a.featured) || b.reviewCount - a.reviewCount);
    case "newest":
    case "relevance":
    default:
      return list;
  }
}

function paginate<T>(items: T[], pageRaw: string | null, sizeRaw: string | null): PagedResponse<T> {
  const size = Math.max(1, Math.min(48, Number(sizeRaw ?? 12) || 12));
  const page = Math.max(0, Number(pageRaw ?? 0) || 0);
  const totalItems = items.length;
  const totalPages = Math.max(1, Math.ceil(totalItems / size));
  const start = page * size;
  return {
    items: items.slice(start, start + size),
    page,
    size,
    totalItems,
    totalPages,
    hasNext: start + size < totalItems,
    hasPrevious: page > 0,
  };
}

function scaleInstallments(
  template: InstallmentCalculationResponseDto,
  amount: number
): InstallmentCalculationResponseDto {
  const safeAmount = Number.isFinite(amount) && amount > 0 ? amount : 0;
  const ratio = safeAmount / 10000;
  const plans = template.plans
    .map((plan) => ({
      ...plan,
      downPayment: Math.round(plan.downPayment * ratio * 100) / 100,
      financedPrincipal: Math.round(plan.financedPrincipal * ratio * 100) / 100,
      adminFee: Math.round(plan.adminFee * ratio * 100) / 100,
      interestTotal: Math.round(plan.interestTotal * ratio * 100) / 100,
      monthlyAmount: Math.round(plan.monthlyAmount * ratio * 100) / 100,
      totalPayable: Math.round(plan.totalPayable * ratio * 100) / 100,
    }))
    .filter((plan) => safeAmount >= plan.minAmount && safeAmount <= plan.maxAmount);

  const eligible = plans.length > 0;
  const lowestMonthly = eligible ? Math.min(...plans.map((p) => p.monthlyAmount)) : null;
  const zeroPlans = plans.filter((p) => p.zeroInterest);
  const lowestZero = zeroPlans.length > 0 ? Math.min(...zeroPlans.map((p) => p.monthlyAmount)) : null;
  const maxZeroMonths = zeroPlans.length > 0 ? Math.max(...zeroPlans.map((p) => p.tenureMonths)) : null;
  const availableTenures = Array.from(new Set(plans.map((p) => p.tenureMonths))).sort((a, b) => a - b);

  return {
    principalAmount: safeAmount,
    currency: template.currency,
    eligible,
    lowestMonthlyAmount: lowestMonthly,
    lowestZeroInterestMonthlyAmount: lowestZero,
    maxZeroInterestMonths: maxZeroMonths,
    availableTenures,
    plans,
  };
}

function findVariantBySku(
  details: Record<string, ProductDetail>,
  sku: string
): { detail: ProductDetail; variant: ProductDetail["variants"][number] } | null {
  for (const detail of Object.values(details)) {
    const variant = detail.variants.find((v) => v.sku === sku);
    if (variant) return { detail, variant };
  }
  return null;
}

function findDetailById(
  details: Record<string, ProductDetail>,
  productId: string
): ProductDetail | null {
  for (const detail of Object.values(details)) {
    if (detail.id === productId) return detail;
  }
  return null;
}

function flattenZones(zonesResp: DeliveryZonesResponse): DeliveryZone[] {
  return zonesResp.governorates.flatMap((g) => g.zones);
}

function pickPrimaryImage(detail: ProductDetail): string | null {
  return (detail.gallery.find((m) => m.primary) ?? detail.gallery[0])?.url ?? null;
}

async function buildCartPayload(
  locale: Locale,
  zoneId?: string | null,
  fulfillmentType: FulfillmentType = "HOME_DELIVERY"
): Promise<CartPayload> {
  const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
  const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
  const zonesResp = await loadDemoJson<DeliveryZonesResponse>(`delivery-zones-${locale}.json`);
  const zones = flattenZones(zonesResp);
  const selectedZone = zones.find((z) => z.id === zoneId) ?? zones[0] ?? null;

  const items: CartItemDto[] = [];
  for (const entry of stored.items) {
    const match = findVariantBySku(details, entry.sku);
    if (!match) continue;
    const { detail, variant } = match;
    const categorySlug = detail.breadcrumbs[0]?.slug ?? "";
    const qty = Math.max(1, Math.min(entry.quantity, Math.max(1, variant.stockQuantity)));
    items.push({
      productId: detail.id,
      productSlug: detail.canonicalSlug,
      sku: variant.sku,
      title: detail.name,
      variantLabel: variant.label,
      imageUrl: pickPrimaryImage(detail),
      brandName: detail.brand.name,
      brandSlug: detail.brand.slug,
      categorySlug,
      unitPrice: variant.price,
      compareAtPrice: variant.compareAtPrice,
      quantity: qty,
      availableQty: variant.stockQuantity,
      lineTotal: variant.price * qty,
      inStock: variant.inStock,
      available: variant.inStock,
      heavyAppliance: HEAVY_CATEGORY_SLUGS.has(categorySlug),
      sellerName: "Zyntro",
      fulfilledByZyntro: true,
    });
  }

  const subtotal = items.reduce((sum, item) => sum + item.lineTotal, 0);
  const totalQuantity = items.reduce((sum, item) => sum + item.quantity, 0);
  const hasHeavyAppliance = items.some((i) => i.heavyAppliance);
  const couponApplied = stored.couponCode?.toUpperCase() === DEMO_COUPON_CODE && subtotal > 0;
  const discountTotal = couponApplied ? Math.round(subtotal * 0.1) : 0;

  let shippingFee = 0;
  let freeShipping = true;
  let amountForFreeShipping: number | null = null;
  let estimatedDeliveryText: string | null = null;

  if (items.length > 0 && fulfillmentType === "HOME_DELIVERY" && selectedZone) {
    const base = selectedZone.baseShippingFee + (hasHeavyAppliance ? selectedZone.heavyApplianceSurcharge : 0);
    const threshold = selectedZone.freeShippingThreshold;
    freeShipping = threshold != null && subtotal >= threshold;
    shippingFee = freeShipping ? 0 : base;
    amountForFreeShipping = !freeShipping && threshold != null ? Math.max(0, threshold - subtotal) : null;
    const extra = hasHeavyAppliance ? selectedZone.heavyExtraDays : 0;
    estimatedDeliveryText =
      locale === "ar"
        ? `التوصيل خلال ${selectedZone.minEtaDays + extra}-${selectedZone.maxEtaDays + extra} أيام`
        : `Estimated ${selectedZone.minEtaDays + extra}-${selectedZone.maxEtaDays + extra} days`;
  } else if (items.length > 0 && fulfillmentType === "STORE_PICKUP") {
    estimatedDeliveryText =
      locale === "ar" ? "جاهز للاستلام خلال ساعتين" : "Ready for pickup in 2 hours";
  }

  return {
    items,
    itemCount: items.length,
    totalQuantity,
    subtotal,
    couponCode: couponApplied ? DEMO_COUPON_CODE : null,
    couponDescription: couponApplied
      ? locale === "ar"
        ? "خصم 10% (كوبون تجريبي)"
        : "10% off (Demo coupon)"
      : null,
    discountTotal,
    fulfillmentType,
    shippingFee,
    freeShipping,
    amountForFreeShipping,
    grandTotal: Math.max(0, subtotal - discountTotal + shippingFee),
    hasHeavyAppliance,
    deliveryAvailable: true,
    deliveryUnavailableReason: null,
    estimatedDeliveryText,
    warnings: [],
  };
}

function buildWishlistPayload(
  details: Record<string, ProductDetail>,
  stored: StoredWishlistItem[]
): WishlistItemDto[] {
  const out: WishlistItemDto[] = [];
  for (const entry of stored) {
    const detail = findDetailById(details, entry.productId);
    if (!detail) continue;
    const variant =
      detail.variants.find((v) => v.sku === entry.sku) ??
      detail.variants.find((v) => v.id === detail.defaultSelectedVariantId) ??
      detail.variants[0];
    if (!variant) continue;
    out.push({
      id: `demo-wl-${entry.productId}`,
      productId: detail.id,
      productSlug: detail.canonicalSlug,
      sku: variant.sku,
      title: detail.name,
      brandName: detail.brand.name,
      imageUrl: pickPrimaryImage(detail),
      price: variant.price,
      compareAtPrice: variant.compareAtPrice,
      availableQty: variant.stockQuantity,
      inStock: variant.inStock,
      addedAt: entry.addedAt,
    });
  }
  return out;
}

function buildDeliveryEstimate(
  zone: DeliveryZone,
  detail: ProductDetail,
  sku: string | null,
  quantity: number,
  locale: Locale
): DeliveryEstimate {
  const variant =
    (sku ? detail.variants.find((v) => v.sku === sku) : undefined) ??
    detail.variants.find((v) => v.id === detail.defaultSelectedVariantId) ??
    detail.variants[0];
  const categorySlug = detail.breadcrumbs[0]?.slug ?? "";
  const heavyAppliance = HEAVY_CATEGORY_SLUGS.has(categorySlug);
  const price = variant?.price ?? 0;
  const itemSubtotal = price * quantity;
  const freeShipping = zone.freeShippingThreshold != null && itemSubtotal >= zone.freeShippingThreshold;
  const shippingFee = freeShipping
    ? 0
    : zone.baseShippingFee + (heavyAppliance ? zone.heavyApplianceSurcharge : 0);
  const extra = heavyAppliance ? zone.heavyExtraDays : 0;
  const minDays = zone.minEtaDays + extra;
  const maxDays = zone.maxEtaDays + extra;
  const earliest = new Date(Date.now() + minDays * 86400000).toISOString().slice(0, 10);
  const latest = new Date(Date.now() + maxDays * 86400000).toISOString().slice(0, 10);

  return {
    zone,
    productSlug: detail.canonicalSlug,
    sku: variant?.sku ?? detail.modelNumber ?? detail.id,
    quantity,
    itemSubtotal,
    inStock: variant?.inStock ?? true,
    heavyAppliance,
    deliveryAvailable: true,
    unavailableReason: null,
    shippingFee,
    baseShippingFee: zone.baseShippingFee,
    heavyApplianceSurcharge: heavyAppliance ? zone.heavyApplianceSurcharge : 0,
    freeShipping,
    freeShippingThreshold: zone.freeShippingThreshold,
    amountForFreeShipping:
      !freeShipping && zone.freeShippingThreshold != null
        ? Math.max(0, zone.freeShippingThreshold - itemSubtotal)
        : null,
    codSupported: zone.codSupported,
    earliestDeliveryDate: earliest,
    latestDeliveryDate: latest,
    estimatedWindowText:
      locale === "ar"
        ? `التوصيل المتوقع خلال ${minDays}-${maxDays} أيام`
        : `Estimated delivery in ${minDays}-${maxDays} days`,
    cutoffTimeCairo: "16:00",
    ordersBeforeCutoff: true,
    handlingNote: heavyAppliance
      ? locale === "ar"
        ? "يشمل توصيل الأجهزة الكبيرة."
        : "Includes scheduled heavy-appliance delivery."
      : null,
    returnPolicy: {
      standardReturnDays: 14,
      defectiveExchangeDays: 30,
      headline: locale === "ar" ? "إرجاع مجاني خلال 14 يوماً" : "14-day free returns",
      summary:
        locale === "ar"
          ? "يمكنك إرجاع المنتجات غير المستخدمة خلال 14 يوماً واستبدال المنتجات المعيبة خلال 30 يوماً."
          : "Unused items can be returned within 14 days; defective units qualify for 30-day replacement.",
      heavyApplianceNote: null,
      faqs: [],
    },
  };
}

function buildCompareResponse(
  slugs: string[],
  details: Record<string, ProductDetail>,
  products: ProductCard[]
): ProductComparisonResponse {
  const compared: ComparedProduct[] = [];
  const droppedSlugs: string[] = [];
  const foundDetails: ProductDetail[] = [];

  for (const slug of slugs) {
    const detail = details[slug];
    if (!detail) {
      droppedSlugs.push(slug);
      continue;
    }
    foundDetails.push(detail);
    const card = products.find((p) => p.slug === detail.canonicalSlug);
    const variantOptionsSummary: Record<string, string[]> = {};
    for (const v of detail.variants) {
      for (const opt of v.options) {
        const list = variantOptionsSummary[opt.name] ?? [];
        if (!list.includes(opt.value)) list.push(opt.value);
        variantOptionsSummary[opt.name] = list;
      }
    }
    compared.push({
      id: detail.id,
      slug: detail.canonicalSlug,
      name: detail.name,
      brandName: detail.brand.name,
      categoryName: detail.breadcrumbs[detail.breadcrumbs.length - 1]?.name ?? card?.categoryName ?? "",
      categorySlug: detail.breadcrumbs[0]?.slug ?? card?.categorySlug ?? "",
      specTemplateId: null,
      modelNumber: detail.modelNumber,
      primaryImageUrl: pickPrimaryImage(detail),
      minPrice: card?.minPrice ?? detail.variants[0]?.price ?? 0,
      maxPrice: card?.maxPrice ?? detail.variants[0]?.price ?? 0,
      compareAtPrice: card?.compareAtPrice ?? null,
      discountPercent: card?.discountPercent ?? null,
      inStock: detail.variants.some((v) => v.inStock),
      averageRating: detail.ratingSummary.averageRating,
      reviewCount: detail.ratingSummary.reviewCount,
      warrantySummary: detail.warranty
        ? `${detail.warranty.durationMonths} mo · ${detail.warranty.provider}`
        : null,
      variantOptionsSummary,
    });
  }

  const groupMap = new Map<string, Map<string, { label: string; unit: string | null }>>();
  for (const detail of foundDetails) {
    for (const group of detail.specGroups) {
      let rowMap = groupMap.get(group.groupName);
      if (!rowMap) {
        rowMap = new Map();
        groupMap.set(group.groupName, rowMap);
      }
      for (const item of group.items) {
        if (!rowMap.has(item.key)) {
          rowMap.set(item.key, { label: item.label, unit: item.unit });
        }
      }
    }
  }

  const specGroups: ComparisonSpecGroup[] = Array.from(groupMap.entries()).map(([groupLabel, rowMap]) => ({
    groupLabel,
    rows: Array.from(rowMap.entries()).map(([key, meta]) => {
      const values = foundDetails.map((detail) => {
        const match = detail.specGroups
          .flatMap((g) => g.items)
          .find((i) => i.key === key);
        if (!match) return { display: "—", raw: null, missing: true };
        return { display: match.displayValue, raw: match.rawValue, missing: false };
      });
      const distinct = new Set(values.map((v) => v.display));
      return {
        key,
        label: meta.label,
        unit: meta.unit,
        dataType: "TEXT",
        hasDifference: distinct.size > 1,
        values,
      };
    }),
  }));

  const categories = new Set(compared.map((p) => p.categorySlug).filter(Boolean));

  return {
    products: compared,
    specGroups,
    categoryMismatchWarning: categories.size > 1,
    droppedSlugs,
    resolvedRedirects: {},
  };
}

function searchProductsLocal(
  products: ProductCard[],
  categories: CatalogCategoryNode[],
  brands: CatalogBrand[],
  params: URLSearchParams
): SearchResponse {
  const startMs = typeof performance !== "undefined" ? performance.now() : 0;
  const q = (params.get("q") ?? "").trim().toLowerCase();
  const categorySlug = params.get("category") ?? "";
  const selectedBrands = params
    .getAll("brand")
    .flatMap((v) => v.split(","))
    .map((v) => v.trim())
    .filter(Boolean);
  const minPrice = params.get("minPrice") ? Number(params.get("minPrice")) : null;
  const maxPrice = params.get("maxPrice") ? Number(params.get("maxPrice")) : null;
  const inStockOnly = params.get("inStock") === "true";
  const discountedOnly = params.get("discounted") === "true";
  const minRating = params.get("minRating") ? Number(params.get("minRating")) : null;
  const sort = params.get("sort") ?? "relevance";

  const catNode = categorySlug && categorySlug !== "all" ? findCategoryNode(categories, categorySlug) : null;
  const allowedCategories = catNode ? collectCategorySlugs(catNode) : null;

  const textFiltered = products.filter((p) => {
    if (!q) return true;
    const haystack = [
      p.name,
      p.brandName,
      p.categoryName,
      p.shortDescription ?? "",
      p.modelNumber ?? "",
      p.slug,
    ]
      .join(" ")
      .toLowerCase();
    return q.split(/\s+/).every((term) => haystack.includes(term));
  });

  const baseForFacets = textFiltered.filter((p) => {
    if (allowedCategories && !allowedCategories.has(p.categorySlug)) return false;
    return true;
  });

  const filtered = sortProducts(
    baseForFacets.filter((p) => {
      if (selectedBrands.length > 0 && !selectedBrands.includes(p.brandSlug)) return false;
      if (minPrice != null && Number.isFinite(minPrice) && p.minPrice < minPrice) return false;
      if (maxPrice != null && Number.isFinite(maxPrice) && p.minPrice > maxPrice) return false;
      if (inStockOnly && !p.inStock) return false;
      if (discountedOnly && !(p.discountPercent && p.discountPercent > 0)) return false;
      if (minRating != null && Number.isFinite(minRating) && p.averageRating < minRating) return false;
      return true;
    }),
    sort
  );

  const paged = paginate(filtered, params.get("page"), params.get("size"));
  const catCounts = new Map<string, number>();
  const brandCounts = new Map<string, number>();
  for (const p of textFiltered) {
    catCounts.set(p.categorySlug, (catCounts.get(p.categorySlug) ?? 0) + 1);
  }
  for (const p of baseForFacets) {
    brandCounts.set(p.brandSlug, (brandCounts.get(p.brandSlug) ?? 0) + 1);
  }

  const allFlatCats = flattenCategories(categories);
  const categoryFacets: FacetOption[] = allFlatCats
    .map((c) => {
      const descendants = collectCategorySlugs(c);
      let count = 0;
      for (const slug of descendants) {
        count += catCounts.get(slug) ?? 0;
      }
      return {
        value: c.slug,
        label: c.name,
        count,
        selected: c.slug === categorySlug,
        level: c.level,
      };
    })
    .filter((f) => f.count > 0 || f.selected);

  const brandFacets: FacetOption[] = brands
    .map((b) => ({
      value: b.slug,
      label: b.name,
      count: brandCounts.get(b.slug) ?? 0,
      selected: selectedBrands.includes(b.slug),
      level: null,
    }))
    .filter((f) => f.count > 0 || f.selected);

  const prices = baseForFacets.map((p) => p.minPrice).filter((n) => Number.isFinite(n));
  const endMs = typeof performance !== "undefined" ? performance.now() : 0;

  return {
    ...paged,
    query: params.get("q") ?? "",
    sort,
    searchTimeMs: Math.max(1, Math.round(endMs - startMs)),
    fallbackUsed: true,
    resolvedCategory: catNode
      ? {
          slug: catNode.slug,
          name: catNode.name,
          parentSlug: findParentSlug(categories, catNode.slug),
          specTemplateName: null,
          inheritedFromCategorySlug: null,
          hasMixedChildTemplates: false,
        }
      : null,
    facets: {
      categories: categoryFacets,
      brands: brandFacets,
      priceRange: {
        min: prices.length > 0 ? Math.min(...prices) : null,
        max: prices.length > 0 ? Math.max(...prices) : null,
        selectedMin: minPrice,
        selectedMax: maxPrice,
      },
      inStockCount: baseForFacets.filter((p) => p.inStock).length,
      discountedCount: baseForFacets.filter((p) => p.discountPercent && p.discountPercent > 0).length,
      specs: [],
    },
  };
}

export async function handleDemoRequest<T>(
  path: string,
  options: RequestInit & { token?: string; authModeCookie?: boolean; skipAuthRetry?: boolean } = {}
): Promise<ApiEnvelope<T>> {
  const url = new URL(path, "https://zyntro-demo.local");
  const pathname = url.pathname;
  const params = url.searchParams;
  const method = (options.method ?? "GET").toUpperCase();
  const locale = normalizeLocale(params.get("locale"));

  // Auth / session probes
  if (pathname === "/api/v1/users/me" && method === "GET") {
    throw new ApiClientError(401, "UNAUTHORIZED", "Demo browsing mode");
  }
  if (pathname === "/api/v1/auth/oauth/providers" && method === "GET") {
    const data: OAuthProviders = {
      googleEnabled: false,
      appleEnabled: false,
      googleClientId: null,
      appleServiceId: null,
    };
    return ok(data) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/auth/refresh" || pathname === "/api/v1/auth/logout") {
    throw new ApiClientError(401, "UNAUTHORIZED", "Demo browsing mode");
  }

  // Homepage & mega menu
  if (pathname === "/api/v1/homepage") {
    const homepage = await loadDemoJson<HomepageData>(`homepage-${locale}.json`);
    return ok(homepage) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/mega-menu") {
    const homepage = await loadDemoJson<HomepageData>(`homepage-${locale}.json`);
    return ok(homepage.megaMenu as MegaMenuNode[]) as ApiEnvelope<T>;
  }

  // Categories & brands
  if (pathname === "/api/v1/catalog/categories/tree") {
    const tree = await loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`);
    return ok(tree) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/catalog/categories/")) {
    const slug = decodeURIComponent(pathname.slice("/api/v1/catalog/categories/".length));
    const [tree, brands] = await Promise.all([
      loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`),
      loadDemoJson<CatalogBrand[]>(`brands-${locale}.json`),
    ]);
    const node = findCategoryNode(tree, slug);
    if (!node) {
      throw new ApiClientError(404, "CATEGORY_NOT_FOUND", "Category not found");
    }
    const detail: CatalogCategoryDetail = {
      id: node.id,
      slug: node.slug,
      canonicalSlug: node.slug,
      parentId: null,
      level: node.level,
      name: node.name,
      description: node.description,
      iconKey: node.iconKey,
      imageUrl: node.imageUrl,
      productCount: node.productCount,
      resolvedSpecTemplate: null,
      inheritedFromCategorySlug: null,
      brands: brands.filter((b) => b.categorySlugs.includes(node.slug)),
      children: node.children,
    };
    return ok(detail) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/catalog/brands") {
    const [brands, tree] = await Promise.all([
      loadDemoJson<CatalogBrand[]>(`brands-${locale}.json`),
      loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`),
    ]);
    const cat = params.get("category");
    if (!cat || cat === "all") return ok(brands) as ApiEnvelope<T>;
    const node = findCategoryNode(tree, cat);
    const allowed = node ? collectCategorySlugs(node) : new Set([cat]);
    const filtered = brands.filter((b) => b.categorySlugs.some((s) => allowed.has(s)));
    return ok(filtered) as ApiEnvelope<T>;
  }

  // Search & suggest
  if (pathname === "/api/v1/search") {
    const [products, tree, brands] = await Promise.all([
      loadDemoJson<ProductCard[]>(`products-${locale}.json`),
      loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`),
      loadDemoJson<CatalogBrand[]>(`brands-${locale}.json`),
    ]);
    return ok(searchProductsLocal(products, tree, brands, params)) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/search/suggest") {
    const [products, tree, brands] = await Promise.all([
      loadDemoJson<ProductCard[]>(`products-${locale}.json`),
      loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`),
      loadDemoJson<CatalogBrand[]>(`brands-${locale}.json`),
    ]);
    const q = (params.get("q") ?? "").trim().toLowerCase();
    const limit = Math.max(1, Math.min(12, Number(params.get("limit") ?? 6) || 6));
    const matchedProducts = products
      .filter((p) => !q || `${p.name} ${p.brandName} ${p.categoryName}`.toLowerCase().includes(q))
      .slice(0, limit)
      .map((p) => ({
        id: p.id,
        slug: p.slug,
        name: p.name,
        brandName: p.brandName,
        categoryName: p.categoryName,
        primaryImageUrl: p.primaryImageUrl,
        minPrice: p.minPrice,
        discountPercent: p.discountPercent,
        inStock: p.inStock,
      }));
    const matchedCats = flattenCategories(tree)
      .filter((c) => q && c.name.toLowerCase().includes(q))
      .slice(0, 4)
      .map((c) => ({ slug: c.slug, name: c.name, productCount: c.productCount }));
    const matchedBrands = brands
      .filter((b) => q && b.name.toLowerCase().includes(q))
      .slice(0, 4)
      .map((b) => ({ slug: b.slug, name: b.name, productCount: 0 }));
    const data: SearchSuggestResponse = {
      query: params.get("q") ?? "",
      products: matchedProducts,
      categories: matchedCats,
      brands: matchedBrands,
      fallbackUsed: true,
    };
    return ok(data) as ApiEnvelope<T>;
  }

  // Products list, compare, detail, reviews, installments, offers
  if (pathname === "/api/v1/products" && method === "GET") {
    const [products, tree] = await Promise.all([
      loadDemoJson<ProductCard[]>(`products-${locale}.json`),
      loadDemoJson<CatalogCategoryNode[]>(`categories-${locale}.json`),
    ]);
    const cat = params.get("category");
    const brand = params.get("brand");
    const featured = params.get("featured");
    const discounted = params.get("discounted");
    const sort = params.get("sort");
    const node = cat && cat !== "all" ? findCategoryNode(tree, cat) : null;
    const allowedCats = node ? collectCategorySlugs(node) : null;

    const filtered = sortProducts(
      products.filter((p) => {
        if (allowedCats && !allowedCats.has(p.categorySlug)) return false;
        if (brand && p.brandSlug !== brand) return false;
        if (featured === "true" && !p.featured) return false;
        if (discounted === "true" && !(p.discountPercent && p.discountPercent > 0)) return false;
        return true;
      }),
      sort
    );
    return ok(paginate(filtered, params.get("page"), params.get("size"))) as ApiEnvelope<T>;
  }

  if (pathname === "/api/v1/products/compare" && method === "GET") {
    const slugs = (params.get("slugs") ?? "")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    const [details, products] = await Promise.all([
      loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`),
      loadDemoJson<ProductCard[]>(`products-${locale}.json`),
    ]);
    return ok(buildCompareResponse(slugs, details, products)) as ApiEnvelope<T>;
  }

  if (pathname.startsWith("/api/v1/products/") && method === "GET") {
    const rest = pathname.slice("/api/v1/products/".length);
    const parts = rest.split("/");
    const slug = decodeURIComponent(parts[0] ?? "");
    const sub = parts[1];

    if (!sub) {
      const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
      const detail = details[slug];
      if (!detail) throw new ApiClientError(404, "PRODUCT_NOT_FOUND", "Product not found");
      return ok(detail) as ApiEnvelope<T>;
    }
    if (sub === "reviews") {
      const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
      const detail = details[slug];
      const summary = detail?.ratingSummary ?? {
        averageRating: 0,
        reviewCount: 0,
        verifiedReviewCount: 0,
        distribution: { "1": 0, "2": 0, "3": 0, "4": 0, "5": 0 },
      };
      const page: ProductReviewsPage = {
        summary,
        reviews: paginate([], params.get("page"), params.get("size")),
        myReview: null,
      };
      return ok(page) as ApiEnvelope<T>;
    }
    if (sub === "installments") {
      const [details, template] = await Promise.all([
        loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`),
        loadDemoJson<InstallmentCalculationResponseDto>(`installments-${locale}.json`),
      ]);
      const detail = details[slug];
      const sku = params.get("sku");
      const variant =
        detail && sku
          ? detail.variants.find((v) => v.sku === sku)
          : detail?.variants.find((v) => v.id === detail.defaultSelectedVariantId) ?? detail?.variants[0];
      return ok(scaleInstallments(template, variant?.price ?? 0)) as ApiEnvelope<T>;
    }
    if (sub === "offers") {
      const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
      const detail = details[slug];
      const sku = params.get("sku") ?? detail?.variants[0]?.sku ?? "";
      const data: ProductSellerOffersResponseDto = {
        productId: detail?.id ?? "",
        productSlug: slug,
        baseSku: sku,
        currency: "EGP",
        offerCount: 0,
        lowestOfferPrice: null,
        offers: [],
      };
      return ok(data) as ApiEnvelope<T>;
    }
  }

  // Installments calculator
  if (pathname === "/api/v1/payments/installments/calculate" && method === "GET") {
    const template = await loadDemoJson<InstallmentCalculationResponseDto>(`installments-${locale}.json`);
    const amount = Number(params.get("amount") ?? 0);
    return ok(scaleInstallments(template, amount)) as ApiEnvelope<T>;
  }

  // Delivery
  if (pathname === "/api/v1/delivery/zones" && method === "GET") {
    const zones = await loadDemoJson<DeliveryZonesResponse>(`delivery-zones-${locale}.json`);
    return ok(zones) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/delivery/branches" && method === "GET") {
    const branches = await loadDemoJson<DeliveryBranch[]>(`delivery-branches-${locale}.json`);
    return ok(branches) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/delivery/estimate" && method === "GET") {
    const [zonesResp, details] = await Promise.all([
      loadDemoJson<DeliveryZonesResponse>(`delivery-zones-${locale}.json`),
      loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`),
    ]);
    const zones = flattenZones(zonesResp);
    const zone = zones.find((z) => z.id === params.get("zoneId")) ?? zones[0];
    const detail = details[params.get("productSlug") ?? ""];
    if (!zone || !detail) {
      throw new ApiClientError(404, "NOT_FOUND", "Delivery estimate unavailable");
    }
    const qty = Math.max(1, Number(params.get("quantity") ?? 1) || 1);
    return ok(buildDeliveryEstimate(zone, detail, params.get("sku"), qty, locale)) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/delivery/pickup-stores" && method === "GET") {
    const [branches, details] = await Promise.all([
      loadDemoJson<DeliveryBranch[]>(`delivery-branches-${locale}.json`),
      loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`),
    ]);
    const slug = params.get("productSlug") ?? "";
    const detail = details[slug];
    const gov = params.get("governorateCode");
    const filtered = gov ? branches.filter((b) => b.governorateCode === gov) : branches;
    const stores: PickupStore[] = filtered.map((b) => ({
      id: b.id,
      code: b.code,
      name: b.name,
      governorateCode: b.governorateCode,
      governorateName: b.governorateName,
      zoneId: b.zoneId,
      address: b.address,
      phone: b.phone,
      workingHours: b.workingHours,
      latitude: b.latitude,
      longitude: b.longitude,
      distanceKm: null,
      pickupStatus: "READY_IN_2_HOURS",
      pickupLabel: locale === "ar" ? "جاهز خلال ساعتين" : "Ready in 2 hours",
      pickupFee: 0,
      heavyPickupSupported: b.heavyPickupEnabled,
    }));
    const data: PickupStoresResponse = {
      productSlug: slug,
      sku: params.get("sku") ?? detail?.variants[0]?.sku ?? "",
      heavyAppliance: detail ? HEAVY_CATEGORY_SLUGS.has(detail.breadcrumbs[0]?.slug ?? "") : false,
      readyStoreCount: stores.length,
      totalStoreCount: stores.length,
      stores,
    };
    return ok(data) as ApiEnvelope<T>;
  }

  // Cart (localStorage)
  if (pathname === "/api/v1/cart" && method === "GET") {
    const fulfillment =
      params.get("fulfillmentType") === "STORE_PICKUP" ? "STORE_PICKUP" : "HOME_DELIVERY";
    return ok(await buildCartPayload(locale, params.get("zoneId"), fulfillment)) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/cart" && method === "DELETE") {
    safeWriteStorage(DEMO_CART_KEY, { items: [], couponCode: null });
    return ok(await buildCartPayload(locale)) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/cart/items" && method === "POST") {
    const body = parseJsonBody(options.body);
    const sku = String(body.sku ?? "");
    const qty = Math.max(1, Number(body.quantity ?? 1) || 1);
    const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
    const existing = stored.items.find((i) => i.sku === sku);
    if (existing) existing.quantity += qty;
    else if (sku) stored.items.push({ sku, quantity: qty });
    safeWriteStorage(DEMO_CART_KEY, stored);
    return ok(await buildCartPayload(locale, params.get("zoneId"))) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/cart/items/") && method === "PATCH") {
    const sku = decodeURIComponent(pathname.slice("/api/v1/cart/items/".length));
    const body = parseJsonBody(options.body);
    const qty = Number(body.quantity ?? 1);
    const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
    if (qty <= 0) {
      stored.items = stored.items.filter((i) => i.sku !== sku);
    } else {
      const existing = stored.items.find((i) => i.sku === sku);
      if (existing) existing.quantity = qty;
    }
    safeWriteStorage(DEMO_CART_KEY, stored);
    return ok(await buildCartPayload(locale, params.get("zoneId"))) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/cart/items/") && method === "DELETE") {
    const sku = decodeURIComponent(pathname.slice("/api/v1/cart/items/".length));
    const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
    stored.items = stored.items.filter((i) => i.sku !== sku);
    safeWriteStorage(DEMO_CART_KEY, stored);
    return ok(await buildCartPayload(locale, params.get("zoneId"))) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/cart/coupon" && method === "POST") {
    const body = parseJsonBody(options.body);
    const code = String(body.code ?? "").trim().toUpperCase();
    if (code !== DEMO_COUPON_CODE) {
      throw new ApiClientError(400, "INVALID_COUPON", `Try demo coupon code ${DEMO_COUPON_CODE} for 10% off.`);
    }
    const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
    stored.couponCode = DEMO_COUPON_CODE;
    safeWriteStorage(DEMO_CART_KEY, stored);
    return ok(await buildCartPayload(locale, params.get("zoneId"))) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/cart/coupon" && method === "DELETE") {
    const stored = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
    stored.couponCode = null;
    safeWriteStorage(DEMO_CART_KEY, stored);
    return ok(await buildCartPayload(locale, params.get("zoneId"))) as ApiEnvelope<T>;
  }
  if (pathname === "/api/v1/cart/merge" && method === "POST") {
    return ok(await buildCartPayload(locale)) as ApiEnvelope<T>;
  }

  // Wishlist (localStorage)
  if (pathname === "/api/v1/wishlist" && method === "GET") {
    const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
    const stored = safeReadStorage<StoredWishlistItem[]>(DEMO_WISHLIST_KEY, []);
    return ok(buildWishlistPayload(details, stored)) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/wishlist/") && pathname.endsWith("/move-to-cart") && method === "POST") {
    const productId = decodeURIComponent(
      pathname.slice("/api/v1/wishlist/".length, -"/move-to-cart".length)
    );
    const storedWl = safeReadStorage<StoredWishlistItem[]>(DEMO_WISHLIST_KEY, []);
    const item = storedWl.find((i) => i.productId === productId);
    if (item) {
      const storedCart = safeReadStorage<StoredCart>(DEMO_CART_KEY, { items: [], couponCode: null });
      const existing = storedCart.items.find((i) => i.sku === item.sku);
      if (existing) existing.quantity += 1;
      else storedCart.items.push({ sku: item.sku, quantity: 1 });
      safeWriteStorage(DEMO_CART_KEY, storedCart);
      safeWriteStorage(
        DEMO_WISHLIST_KEY,
        storedWl.filter((i) => i.productId !== productId)
      );
    }
    return ok(await buildCartPayload(locale)) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/wishlist/") && method === "POST") {
    const productId = decodeURIComponent(pathname.slice("/api/v1/wishlist/".length));
    const body = parseJsonBody(options.body);
    const details = await loadDemoJson<Record<string, ProductDetail>>(`product-details-${locale}.json`);
    const detail = findDetailById(details, productId);
    if (!detail) throw new ApiClientError(404, "PRODUCT_NOT_FOUND", "Product not found");
    const sku = String(body.sku ?? detail.variants[0]?.sku ?? "");
    const stored = safeReadStorage<StoredWishlistItem[]>(DEMO_WISHLIST_KEY, []);
    if (!stored.some((i) => i.productId === productId)) {
      stored.push({ productId, sku, addedAt: new Date().toISOString() });
      safeWriteStorage(DEMO_WISHLIST_KEY, stored);
    }
    const created = buildWishlistPayload(details, stored).find((w) => w.productId === productId);
    return ok(created as WishlistItemDto) as ApiEnvelope<T>;
  }
  if (pathname.startsWith("/api/v1/wishlist/") && method === "DELETE") {
    const productId = decodeURIComponent(pathname.slice("/api/v1/wishlist/".length));
    const stored = safeReadStorage<StoredWishlistItem[]>(DEMO_WISHLIST_KEY, []);
    safeWriteStorage(
      DEMO_WISHLIST_KEY,
      stored.filter((i) => i.productId !== productId)
    );
    return ok(null) as ApiEnvelope<T>;
  }

  // Everything else (auth mutations, checkout, orders, admin, reviews mutations)
  throw new ApiClientError(403, "DEMO_MODE", DEMO_MUTATION_MESSAGE);
}
