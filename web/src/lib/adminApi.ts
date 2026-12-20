import {
  FlashDealItem,
  HeroBannerItem,
  OrderDetailDto,
  OrderStatus,
  OrderSummaryDto,
  PagedResponse,
  request,
} from "./api";

export type StaffRole = "CUSTOMER" | "SUPPORT" | "CATALOG_MANAGER" | "SUPER_ADMIN";

export interface AdminAuditLogDto {
  id: string;
  actorUserId: string | null;
  actorEmail: string | null;
  actorRole: string | null;
  action: string;
  entityType: string;
  entityId: string | null;
  beforeSnapshot: Record<string, unknown> | null;
  afterSnapshot: Record<string, unknown> | null;
  ipAddress: string | null;
  createdAt: string;
}

export interface AdminDailyMetricDto {
  date: string;
  orderCount: number;
  gmvEgp: number;
}

export interface AdminTopSkuDto {
  sku: string;
  productTitleEn: string;
  productTitleAr: string;
  unitsSold: number;
  revenueEgp: number;
}

export interface AdminAnalyticsOverviewDto {
  days: number;
  totalGmvEgp: number;
  totalOrders: number;
  pendingConfirmationOrders: number;
  awaitingPaymentOrders: number;
  deliveredOrders: number;
  cancelledOrders: number;
  paidOnlineOrders: number;
  lowStockSkuCount: number;
  activeCustomersCount: number;
  dailySeries: AdminDailyMetricDto[];
  topSkus: AdminTopSkuDto[];
}

export interface AdminInventorySkuDto {
  sku: string;
  productId: string | null;
  productTitleEn: string;
  productTitleAr: string;
  availableQty: number;
  reservedQty: number;
  version: number;
  updatedAt: string;
}

export interface AdminUserDto {
  id: string;
  email: string;
  fullName: string;
  phoneE164: string | null;
  role: StaffRole;
  emailVerified: boolean;
  phoneVerified: boolean;
  active: boolean;
  createdAt: string;
}

export type CouponDiscountType = "PERCENTAGE" | "FIXED";

export interface AdminCouponDto {
  id: string;
  code: string;
  descriptionEn: string;
  descriptionAr: string;
  discountType: CouponDiscountType;
  discountValue: number;
  minOrderSubtotal: number | null;
  maxDiscountAmount: number | null;
  categorySlug: string | null;
  brandSlug: string | null;
  startsAt: string | null;
  expiresAt: string | null;
  usageLimit: number | null;
  perUserLimit: number | null;
  usedCount: number;
  active: boolean;
  version: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface AdminCouponRequest {
  code: string;
  descriptionEn: string;
  descriptionAr: string;
  discountType: CouponDiscountType;
  discountValue: number;
  minOrderSubtotal?: number | null;
  maxDiscountAmount?: number | null;
  categorySlug?: string | null;
  brandSlug?: string | null;
  startsAt?: string | null;
  expiresAt?: string | null;
  usageLimit?: number | null;
  perUserLimit?: number | null;
  active: boolean;
  version?: number | null;
}

export interface AdminInstallmentPlanDto {
  id: string;
  planCode: string;
  providerCode: string;
  providerNameEn: string;
  providerNameAr: string;
  providerType: "BANK" | "BNPL";
  months: number;
  interestRatePercent: number;
  adminFeePercent: number;
  downPaymentPercent: number;
  minOrderAmountEgp: number;
  maxOrderAmountEgp: number | null;
  featured: boolean;
  active: boolean;
  sortOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminInstallmentPlanRequest {
  planCode?: string | null;
  providerCode: string;
  providerNameEn: string;
  providerNameAr: string;
  providerType?: "BANK" | "BNPL";
  months: number;
  interestRatePercent: number;
  adminFeePercent: number;
  downPaymentPercent?: number;
  minOrderAmountEgp: number;
  maxOrderAmountEgp?: number | null;
  featured?: boolean;
  active: boolean;
  sortOrder: number;
}

export interface AdminHeroBannerDto {
  id: string;
  titleEn: string;
  titleAr: string;
  subtitleEn: string;
  subtitleAr: string;
  imageUrl: string;
  ctaLabelEn: string;
  ctaLabelAr: string;
  ctaLink: string;
  startsAt: string | null;
  endsAt: string | null;
  sortOrder: number;
  defaultBanner: boolean;
  active: boolean;
}

export interface HeroBannerRequest {
  titleEn: string;
  titleAr: string;
  subtitleEn: string;
  subtitleAr: string;
  imageUrl: string;
  ctaLabelEn: string;
  ctaLabelAr: string;
  ctaLink: string;
  startsAt?: string | null;
  endsAt?: string | null;
  sortOrder: number;
  defaultBanner: boolean;
  active: boolean;
}

export interface AdminFlashDealDto {
  id: string;
  categorySlug: string;
  titleEn: string;
  titleAr: string;
  brand: string;
  specSummary: string;
  iconKey: string;
  originalPrice: number;
  dealPrice: number;
  monthlyInstallment: number;
  discountPercent: number;
  rating: number;
  startsAt: string;
  endsAt: string;
  sortOrder: number;
  active: boolean;
}

export interface FlashDealRequest {
  categorySlug: string;
  titleEn: string;
  titleAr: string;
  brand: string;
  specSummary: string;
  iconKey: string;
  originalPrice: number;
  dealPrice: number;
  monthlyInstallment: number;
  rating: number;
  startsAt: string;
  endsAt: string;
  sortOrder: number;
  active: boolean;
}

export interface AdminComponentHealthDto {
  status: "UP" | "DOWN" | "DISABLED" | string;
  latencyMs: number;
}

export interface AdminSystemHealthDto {
  overallStatus: "UP" | "DEGRADED" | "DOWN" | string;
  version: string;
  activeProfiles: string[];
  uptimeSeconds: number;
  jvmHeapUsedBytes: number;
  jvmHeapMaxBytes: number;
  components: Record<string, AdminComponentHealthDto>;
  checkedAt: string;
}

export const adminApi = {
  getSystemHealth: (options?: { signal?: AbortSignal }) =>
    request<AdminSystemHealthDto>("/api/v1/admin/system/health", {
      signal: options?.signal,
    }),

  getAnalyticsOverview: (days = 30, options?: { signal?: AbortSignal }) =>
    request<AdminAnalyticsOverviewDto>(
      `/api/v1/admin/analytics/overview?days=${encodeURIComponent(String(days))}`,
      { signal: options?.signal }
    ),

  listAuditLogs: (
    params: {
      action?: string;
      entityType?: string;
      actorEmail?: string;
      from?: string;
      to?: string;
      page?: number;
      size?: number;
    },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    if (params.action?.trim()) qs.set("action", params.action.trim());
    if (params.entityType?.trim()) qs.set("entityType", params.entityType.trim());
    if (params.actorEmail?.trim()) qs.set("actorEmail", params.actorEmail.trim());
    if (params.from?.trim()) qs.set("from", params.from.trim());
    if (params.to?.trim()) qs.set("to", params.to.trim());
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    return request<PagedResponse<AdminAuditLogDto>>(
      `/api/v1/admin/audit-logs?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  listOrders: (
    params: { status?: OrderStatus | ""; page?: number; size?: number; locale?: string },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    if (params.status) qs.set("status", params.status);
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    qs.set("locale", params.locale ?? "en");
    return request<PagedResponse<OrderSummaryDto>>(
      `/api/v1/admin/orders?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  getOrder: (id: string, locale: string, options?: { signal?: AbortSignal }) =>
    request<OrderDetailDto>(
      `/api/v1/admin/orders/${encodeURIComponent(id)}?locale=${encodeURIComponent(locale)}`,
      { signal: options?.signal }
    ),

  updateOrderStatus: (id: string, body: { status: OrderStatus; note?: string | null }) =>
    request<OrderDetailDto>(`/api/v1/admin/orders/${encodeURIComponent(id)}/status`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  listLowStockInventory: (
    params: { threshold?: number; page?: number; size?: number },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    qs.set("threshold", String(params.threshold ?? 5));
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    return request<PagedResponse<AdminInventorySkuDto>>(
      `/api/v1/admin/inventory/low-stock?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  adjustInventory: (
    sku: string,
    body: { availableQty: number; version: number; reason: string }
  ) =>
    request<AdminInventorySkuDto>(`/api/v1/admin/inventory/${encodeURIComponent(sku)}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  listUsers: (
    params: { role?: StaffRole | ""; q?: string; page?: number; size?: number },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    if (params.role) qs.set("role", params.role);
    if (params.q?.trim()) qs.set("q", params.q.trim());
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    return request<PagedResponse<AdminUserDto>>(`/api/v1/admin/users?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  updateUserRole: (id: string, body: { role: StaffRole; reason: string }) =>
    request<AdminUserDto>(`/api/v1/admin/users/${encodeURIComponent(id)}/role`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  listCoupons: (options?: { signal?: AbortSignal }) =>
    request<AdminCouponDto[]>("/api/v1/admin/coupons", { signal: options?.signal }),

  createCoupon: (body: AdminCouponRequest) =>
    request<AdminCouponDto>("/api/v1/admin/coupons", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateCoupon: (id: string, body: AdminCouponRequest) =>
    request<AdminCouponDto>(`/api/v1/admin/coupons/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  setCouponActive: (id: string, active: boolean) =>
    request<AdminCouponDto>(`/api/v1/admin/coupons/${encodeURIComponent(id)}/active`, {
      method: "PATCH",
      body: JSON.stringify({ active }),
    }),

  listInstallmentPlans: (options?: { signal?: AbortSignal }) =>
    request<AdminInstallmentPlanDto[]>("/api/v1/admin/installment-plans", {
      signal: options?.signal,
    }),

  createInstallmentPlan: (body: AdminInstallmentPlanRequest) =>
    request<AdminInstallmentPlanDto>("/api/v1/admin/installment-plans", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateInstallmentPlan: (id: string, body: AdminInstallmentPlanRequest) =>
    request<AdminInstallmentPlanDto>(
      `/api/v1/admin/installment-plans/${encodeURIComponent(id)}`,
      {
        method: "PUT",
        body: JSON.stringify(body),
      }
    ),

  setInstallmentPlanActive: (id: string, active: boolean) =>
    request<AdminInstallmentPlanDto>(
      `/api/v1/admin/installment-plans/${encodeURIComponent(id)}/active`,
      {
        method: "PATCH",
        body: JSON.stringify({ active }),
      }
    ),

  listBanners: (options?: { signal?: AbortSignal }) =>
    request<AdminHeroBannerDto[]>("/api/v1/admin/banners", { signal: options?.signal }),

  createBanner: (body: HeroBannerRequest) =>
    request<HeroBannerItem>("/api/v1/admin/banners", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateBanner: (id: string, body: HeroBannerRequest) =>
    request<HeroBannerItem>(`/api/v1/admin/banners/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  deleteBanner: (id: string) =>
    request<void>(`/api/v1/admin/banners/${encodeURIComponent(id)}`, {
      method: "DELETE",
    }),

  listDeals: (options?: { signal?: AbortSignal }) =>
    request<AdminFlashDealDto[]>("/api/v1/admin/deals", { signal: options?.signal }),

  createDeal: (body: FlashDealRequest) =>
    request<FlashDealItem>("/api/v1/admin/deals", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateDeal: (id: string, body: FlashDealRequest) =>
    request<FlashDealItem>(`/api/v1/admin/deals/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  deleteDeal: (id: string) =>
    request<void>(`/api/v1/admin/deals/${encodeURIComponent(id)}`, {
      method: "DELETE",
    }),
};
