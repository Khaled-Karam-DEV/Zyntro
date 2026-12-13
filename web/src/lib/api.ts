export interface ApiEnvelope<T> {
  success: boolean;
  data?: T;
  errorCode?: string;
  message?: string;
  timestamp: string;
}

export interface UserSummary {
  id: string;
  email: string;
  phone: string | null;
  fullName: string;
  role: string;
  emailVerified: boolean;
  phoneVerified: boolean;
}

export interface AuthPayload {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  accessTokenExpiresAt: string;
  user: UserSummary;
}

export interface UserProfile extends UserSummary {
  createdAt: string;
}

export interface HeroBannerItem {
  id: string;
  title: string;
  subtitle: string;
  imageUrl: string;
  ctaLabel: string;
  ctaLink: string;
  endsAt: string | null;
  isDefault: boolean;
}

export interface MegaMenuNode {
  id: string;
  slug: string;
  name: string;
  iconKey: string;
  itemCount: number;
  children: MegaMenuNode[];
}

export interface FlashDealItem {
  id: string;
  categorySlug: string;
  title: string;
  brand: string;
  specSummary: string;
  iconKey: string;
  originalPrice: number;
  dealPrice: number;
  monthlyInstallment: number;
  rating: number;
  discountPercent: number;
  endsAt: string;
}

export interface HomepageData {
  serverTime: string;
  locale: string;
  banners: HeroBannerItem[];
  megaMenu: MegaMenuNode[];
  flashDeals: FlashDealItem[];
}

export interface PagedResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}

export type SpecFieldType = "TEXT" | "NUMBER" | "BOOLEAN" | "ENUM" | "MULTI_ENUM";

export interface CatalogCategoryNode {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  iconKey: string;
  imageUrl: string | null;
  level: number;
  specTemplateId: string | null;
  productCount: number;
  sortOrder: number;
  children: CatalogCategoryNode[];
}

export interface CatalogSpecOption {
  value: string;
  label: string;
  deprecated: boolean;
}

export interface CatalogSpecField {
  key: string;
  label: string;
  group: string;
  dataType: SpecFieldType;
  unit: string | null;
  required: boolean;
  filterable: boolean;
  comparable: boolean;
  allowedValues: CatalogSpecOption[];
  minValue: number | null;
  maxValue: number | null;
  sortOrder: number;
}

export interface CatalogSpecTemplate {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  schemaVersion: number;
  fields: CatalogSpecField[];
}

export interface CatalogBrand {
  id: string;
  slug: string;
  name: string;
  logoUrl: string | null;
  countryOfOrigin: string | null;
  officialWarranty: string | null;
  categorySlugs: string[];
  featured: boolean;
  sortOrder: number;
}

export interface CatalogCategoryDetail {
  id: string;
  slug: string;
  canonicalSlug: string;
  parentId: string | null;
  level: number;
  name: string;
  description: string | null;
  iconKey: string;
  imageUrl: string | null;
  productCount: number;
  resolvedSpecTemplate: CatalogSpecTemplate | null;
  inheritedFromCategorySlug: string | null;
  brands: CatalogBrand[];
  children: CatalogCategoryNode[];
}

export interface AdminCatalogCategory {
  id: string;
  slug: string;
  previousSlugs: string[];
  parentId: string | null;
  ancestors: string[];
  level: number;
  nameEn: string;
  nameAr: string;
  descriptionEn: string | null;
  descriptionAr: string | null;
  iconKey: string;
  imageUrl: string | null;
  specTemplateId: string | null;
  productCount: number;
  sortOrder: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  version: number | null;
}

export interface AdminCatalogBrand {
  id: string;
  slug: string;
  nameEn: string;
  nameAr: string;
  logoUrl: string | null;
  countryOfOrigin: string | null;
  officialWarrantyEn: string | null;
  officialWarrantyAr: string | null;
  categorySlugs: string[];
  productCount: number;
  featured: boolean;
  sortOrder: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  version: number | null;
}

export interface AdminSpecOptionInput {
  value: string;
  labelEn: string;
  labelAr: string;
  deprecated: boolean;
}

export interface AdminSpecFieldInput {
  key: string;
  labelEn: string;
  labelAr: string;
  groupEn: string;
  groupAr: string;
  dataType: SpecFieldType;
  unitEn: string | null;
  unitAr: string | null;
  required: boolean;
  filterable: boolean;
  comparable: boolean;
  allowedValues: AdminSpecOptionInput[];
  minValue: number | null;
  maxValue: number | null;
  sortOrder: number;
}

export interface AdminSpecTemplate {
  id: string;
  slug: string;
  nameEn: string;
  nameAr: string;
  descriptionEn: string | null;
  descriptionAr: string | null;
  schemaVersion: number;
  active: boolean;
  fields: AdminSpecFieldInput[];
  createdAt: string;
  updatedAt: string;
  version: number | null;
}

export interface SpecValidationResult {
  valid: boolean;
  categorySlug: string;
  specTemplateSlug: string;
  schemaVersion: number;
  inheritedFromCategorySlug: string | null;
  fieldErrors: Record<string, string>;
  warnings: string[];
}

const API_BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export class ApiClientError extends Error {
  status: number;
  errorCode: string;

  constructor(status: number, errorCode: string, message: string) {
    super(message);
    this.status = status;
    this.errorCode = errorCode;
  }
}

async function request<T>(
  path: string,
  options: RequestInit & { token?: string; authModeCookie?: boolean } = {}
): Promise<ApiEnvelope<T>> {
  const { token, authModeCookie, headers, ...rest } = options;
  const method = (rest.method ?? "GET").toUpperCase();
  const isMutating = method !== "GET" && method !== "HEAD" && method !== "OPTIONS";
  const signal =
    rest.signal ??
    (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function"
      ? AbortSignal.timeout(10000)
      : undefined);
  const response = await fetch(`${API_BASE}${path}`, {
    ...rest,
    signal,
    credentials: "include",
    headers: {
      ...(rest.body ? { "Content-Type": "application/json" } : {}),
      ...(isMutating ? { "X-Requested-With": "XMLHttpRequest" } : {}),
      ...(authModeCookie ? { "X-Auth-Mode": "cookie" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(headers ?? {}),
    },
  });

  const payload = (await response.json().catch(() => ({
    success: false,
    errorCode: "NETWORK_ERROR",
    message: "Unable to parse server response.",
    timestamp: new Date().toISOString(),
  }))) as ApiEnvelope<T>;

  if (!response.ok || !payload.success) {
    throw new ApiClientError(
      response.status,
      payload.errorCode ?? "REQUEST_FAILED",
      payload.message ?? "Something went wrong."
    );
  }
  return payload;
}

export const zyntroApi = {
  register: (body: { fullName: string; email: string; phone?: string; password: string }) =>
    request<AuthPayload>("/api/v1/auth/register", {
      method: "POST",
      authModeCookie: true,
      body: JSON.stringify(body),
    }),

  login: (body: { email: string; password: string }) =>
    request<AuthPayload>("/api/v1/auth/login", {
      method: "POST",
      authModeCookie: true,
      body: JSON.stringify(body),
    }),

  refresh: () =>
    request<AuthPayload>("/api/v1/auth/refresh", { method: "POST", authModeCookie: true }),

  logout: (token?: string) => request<void>("/api/v1/auth/logout", { method: "POST", token }),

  verifyEmail: (token: string) =>
    request<void>("/api/v1/auth/email/verify", { method: "POST", body: JSON.stringify({ token }) }),

  resendVerificationEmail: (email: string) =>
    request<void>("/api/v1/auth/email/resend", { method: "POST", body: JSON.stringify({ email }) }),

  forgotPassword: (email: string) =>
    request<void>("/api/v1/auth/password/forgot", { method: "POST", body: JSON.stringify({ email }) }),

  resetPassword: (body: { token: string; newPassword: string }) =>
    request<void>("/api/v1/auth/password/reset", { method: "POST", body: JSON.stringify(body) }),

  sendLoginOtp: (phone: string) =>
    request<void>("/api/v1/auth/otp/login/send", { method: "POST", body: JSON.stringify({ phone }) }),

  verifyLoginOtp: (phone: string, code: string) =>
    request<AuthPayload>("/api/v1/auth/otp/login/verify", {
      method: "POST",
      authModeCookie: true,
      body: JSON.stringify({ phone, code }),
    }),

  getProfile: (token?: string) => request<UserProfile>("/api/v1/users/me", { token }),

  sendPhoneVerificationOtp: (phone: string, token?: string) =>
    request<void>("/api/v1/verification/phone/send", {
      method: "POST",
      token,
      body: JSON.stringify({ phone }),
    }),

  verifyPhoneOtp: (phone: string, code: string, token?: string) =>
    request<UserProfile>("/api/v1/verification/phone/verify", {
      method: "POST",
      token,
      body: JSON.stringify({ phone, code }),
    }),

  getHomepage: (locale: string) =>
    request<HomepageData>(`/api/v1/homepage?locale=${encodeURIComponent(locale)}`),

  getMegaMenu: (locale: string) =>
    request<MegaMenuNode[]>(`/api/v1/mega-menu?locale=${encodeURIComponent(locale)}`),

  getCategoryItems: (slug: string, locale: string, page = 0, size = 12) =>
    request<PagedResponse<FlashDealItem>>(
      `/api/v1/categories/${encodeURIComponent(slug)}/items?locale=${encodeURIComponent(locale)}&page=${page}&size=${size}`
    ),

  getCatalogTree: (locale: string) =>
    request<CatalogCategoryNode[]>(`/api/v1/catalog/categories/tree?locale=${encodeURIComponent(locale)}`),

  getCatalogCategoryDetail: (slug: string, locale: string) =>
    request<CatalogCategoryDetail>(
      `/api/v1/catalog/categories/${encodeURIComponent(slug)}?locale=${encodeURIComponent(locale)}`
    ),

  getCatalogBrands: (category: string | undefined, locale: string) => {
    const query = category && category !== "all"
      ? `category=${encodeURIComponent(category)}&locale=${encodeURIComponent(locale)}`
      : `locale=${encodeURIComponent(locale)}`;
    return request<CatalogBrand[]>(`/api/v1/catalog/brands?${query}`);
  },

  getCatalogSpecTemplates: (locale: string) =>
    request<CatalogSpecTemplate[]>(`/api/v1/catalog/spec-templates?locale=${encodeURIComponent(locale)}`),

  adminListCategories: () => request<AdminCatalogCategory[]>("/api/v1/admin/catalog/categories"),

  adminCreateCategory: (body: {
    slug: string;
    parentId?: string | null;
    nameEn: string;
    nameAr: string;
    descriptionEn?: string | null;
    descriptionAr?: string | null;
    iconKey: string;
    imageUrl?: string | null;
    specTemplateId?: string | null;
    sortOrder: number;
    active: boolean;
  }) =>
    request<AdminCatalogCategory>("/api/v1/admin/catalog/categories", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  adminUpdateCategory: (
    id: string,
    body: {
      slug: string;
      parentId?: string | null;
      nameEn: string;
      nameAr: string;
      descriptionEn?: string | null;
      descriptionAr?: string | null;
      iconKey: string;
      imageUrl?: string | null;
      specTemplateId?: string | null;
      sortOrder: number;
      active: boolean;
      version?: number | null;
    }
  ) =>
    request<AdminCatalogCategory>(`/api/v1/admin/catalog/categories/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  adminMoveCategory: (
    id: string,
    body: { newParentId?: string | null; sortOrder?: number | null; version?: number | null }
  ) =>
    request<AdminCatalogCategory>(`/api/v1/admin/catalog/categories/${encodeURIComponent(id)}/move`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  adminSetCategoryActive: (id: string, active: boolean, cascade = false, version?: number | null) => {
    const versionParam =
      version !== null && version !== undefined ? `&version=${encodeURIComponent(String(version))}` : "";
    return request<AdminCatalogCategory>(
      `/api/v1/admin/catalog/categories/${encodeURIComponent(id)}/active?active=${active}&cascade=${cascade}${versionParam}`,
      { method: "PATCH" }
    );
  },

  adminDeleteCategory: (id: string) =>
    request<void>(`/api/v1/admin/catalog/categories/${encodeURIComponent(id)}`, { method: "DELETE" }),

  adminValidateCategorySpecs: (
    id: string,
    body: { specs: Record<string, unknown>; strict?: boolean }
  ) =>
    request<SpecValidationResult>(
      `/api/v1/admin/catalog/categories/${encodeURIComponent(id)}/validate-specs`,
      { method: "POST", body: JSON.stringify(body) }
    ),

  adminListBrands: () => request<AdminCatalogBrand[]>("/api/v1/admin/catalog/brands"),

  adminCreateBrand: (body: {
    slug: string;
    nameEn: string;
    nameAr: string;
    logoUrl?: string | null;
    countryOfOrigin?: string | null;
    officialWarrantyEn?: string | null;
    officialWarrantyAr?: string | null;
    categorySlugs: string[];
    featured: boolean;
    sortOrder: number;
    active: boolean;
  }) =>
    request<AdminCatalogBrand>("/api/v1/admin/catalog/brands", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  adminUpdateBrand: (
    id: string,
    body: {
      slug: string;
      nameEn: string;
      nameAr: string;
      logoUrl?: string | null;
      countryOfOrigin?: string | null;
      officialWarrantyEn?: string | null;
      officialWarrantyAr?: string | null;
      categorySlugs: string[];
      featured: boolean;
      sortOrder: number;
      active: boolean;
      version?: number | null;
    }
  ) =>
    request<AdminCatalogBrand>(`/api/v1/admin/catalog/brands/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  adminDeleteBrand: (id: string) =>
    request<void>(`/api/v1/admin/catalog/brands/${encodeURIComponent(id)}`, { method: "DELETE" }),

  adminListSpecTemplates: () => request<AdminSpecTemplate[]>("/api/v1/admin/catalog/spec-templates"),

  adminCreateSpecTemplate: (body: {
    slug: string;
    nameEn: string;
    nameAr: string;
    descriptionEn?: string | null;
    descriptionAr?: string | null;
    active: boolean;
    fields: AdminSpecFieldInput[];
  }) =>
    request<AdminSpecTemplate>("/api/v1/admin/catalog/spec-templates", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  adminUpdateSpecTemplate: (
    id: string,
    body: {
      slug: string;
      nameEn: string;
      nameAr: string;
      descriptionEn?: string | null;
      descriptionAr?: string | null;
      active: boolean;
      fields: AdminSpecFieldInput[];
      version?: number | null;
    }
  ) =>
    request<AdminSpecTemplate>(`/api/v1/admin/catalog/spec-templates/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  adminDeleteSpecTemplate: (id: string) =>
    request<void>(`/api/v1/admin/catalog/spec-templates/${encodeURIComponent(id)}`, { method: "DELETE" }),
};
