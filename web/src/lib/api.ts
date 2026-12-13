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
};
