import { APIRequestContext } from "@playwright/test";

export const API_URL = (process.env.E2E_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
export const MAILPIT_URL = (process.env.E2E_MAILPIT_URL ?? "http://localhost:8025").replace(/\/$/, "");
export const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL ?? "";
export const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD ?? "";

interface ApiEnvelope<T> {
  success: boolean;
  data?: T;
  errorCode?: string;
  message?: string;
}

export async function fetchFirstProductSlug(request: APIRequestContext): Promise<string> {
  const res = await request.get(`${API_URL}/api/v1/products?page=0&size=5&locale=en`);
  if (!res.ok()) {
    throw new Error(`Failed to fetch products for E2E: HTTP ${res.status()}`);
  }
  const body = (await res.json()) as ApiEnvelope<{
    items: Array<{ slug?: string; canonicalSlug?: string }>;
  }>;
  const first = body.data?.items?.[0];
  const slug = first?.canonicalSlug ?? first?.slug;
  if (!slug) {
    throw new Error("No published products found for E2E run.");
  }
  return slug;
}

export async function loginAdmin(
  request: APIRequestContext
): Promise<{ accessToken: string; email: string }> {
  const res = await request.post(`${API_URL}/api/v1/auth/login`, {
    headers: { "Content-Type": "application/json" },
    data: { email: ADMIN_EMAIL, password: ADMIN_PASSWORD },
  });
  if (!res.ok()) {
    throw new Error(`Admin E2E login failed: HTTP ${res.status()}`);
  }
  const body = (await res.json()) as ApiEnvelope<{ accessToken: string }>;
  if (!body.data?.accessToken) {
    throw new Error("Admin E2E login returned no accessToken.");
  }
  return { accessToken: body.data.accessToken, email: ADMIN_EMAIL };
}

export async function registerAndVerifyTestCustomer(
  request: APIRequestContext
): Promise<{ email: string; password: string; accessToken: string }> {
  const stamp = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
  const email = `e2e.buyer.${stamp}@zyntro.local`;
  const password = `ZyntroE2E!${Math.floor(1000 + Math.random() * 9000)}`;

  const regRes = await request.post(`${API_URL}/api/v1/auth/register`, {
    headers: { "Content-Type": "application/json" },
    data: {
      fullName: "E2E Buyer",
      email,
      password,
      phone: `010${String(Math.floor(10000000 + Math.random() * 89999999))}`,
    },
  });
  if (!regRes.ok()) {
    throw new Error(`Customer E2E register failed: HTTP ${regRes.status()} ${await regRes.text()}`);
  }

  // Wait briefly for Mailpit verification email if verification is required on login.
  let token: string | null = null;
  for (let attempt = 0; attempt < 15 && !token; attempt++) {
    const mpRes = await request.get(`${MAILPIT_URL}/api/v1/search?query=${encodeURIComponent(email)}`);
    if (mpRes.ok()) {
      const searchData = (await mpRes.json()) as {
        messages?: Array<{ ID: string }>;
      };
      const msgId = searchData.messages?.[0]?.ID;
      if (msgId) {
        const msgRes = await request.get(`${MAILPIT_URL}/api/v1/message/${msgId}`);
        if (msgRes.ok()) {
          const msg = (await msgRes.json()) as { Text?: string; HTML?: string };
          const combined = `${msg.Text ?? ""} ${msg.HTML ?? ""}`;
          const match = combined.match(/token=([A-Za-z0-9\-_]+)/);
          if (match) token = match[1];
        }
      }
    }
    if (!token) {
      await new Promise((r) => setTimeout(r, 400));
    }
  }

  if (token) {
    const verifyRes = await request.post(`${API_URL}/api/v1/auth/email/verify`, {
      headers: { "Content-Type": "application/json" },
      data: { token },
    });
    if (!verifyRes.ok()) {
      throw new Error(`Customer E2E email verify failed: HTTP ${verifyRes.status()}`);
    }
  }

  const loginRes = await request.post(`${API_URL}/api/v1/auth/login`, {
    headers: { "Content-Type": "application/json" },
    data: { email, password },
  });
  if (!loginRes.ok()) {
    throw new Error(`Customer E2E login failed: HTTP ${loginRes.status()}`);
  }
  const loginBody = (await loginRes.json()) as ApiEnvelope<{ accessToken: string }>;
  return { email, password, accessToken: loginBody.data?.accessToken ?? "" };
}

export async function deleteTestCustomer(
  request: APIRequestContext,
  accessToken: string
): Promise<void> {
  if (!accessToken) return;
  await request.delete(`${API_URL}/api/v1/users/me`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  }).catch(() => {});
}
