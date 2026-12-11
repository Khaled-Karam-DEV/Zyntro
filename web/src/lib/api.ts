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
  expiresAt: string;
  user: UserSummary;
}

export interface UserProfile extends UserSummary {
  createdAt: string;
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
  options: RequestInit & { token?: string } = {}
): Promise<ApiEnvelope<T>> {
  const { token, headers, ...rest } = options;
  const response = await fetch(`${API_BASE}${path}`, {
    ...rest,
    headers: {
      "Content-Type": "application/json",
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
    request<AuthPayload>("/api/v1/auth/register", { method: "POST", body: JSON.stringify(body) }),

  login: (body: { email: string; password: string }) =>
    request<AuthPayload>("/api/v1/auth/login", { method: "POST", body: JSON.stringify(body) }),

  logout: (token: string) => request<void>("/api/v1/auth/logout", { method: "POST", token }),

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
      body: JSON.stringify({ phone, code }),
    }),

  getProfile: (token: string) => request<UserProfile>("/api/v1/users/me", { token }),

  sendPhoneVerificationOtp: (token: string, phone: string) =>
    request<void>("/api/v1/verification/phone/send", {
      method: "POST",
      token,
      body: JSON.stringify({ phone }),
    }),

  verifyPhoneOtp: (token: string, phone: string, code: string) =>
    request<UserProfile>("/api/v1/verification/phone/verify", {
      method: "POST",
      token,
      body: JSON.stringify({ phone, code }),
    }),
};
