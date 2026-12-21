# Zyntro — REST API Reference (`/api/v1`)

Back to [README](../README.md) | [Architecture](ARCHITECTURE.md) | [Data Model](DATA_MODEL.md) | [Local Setup](LOCAL_SETUP.md)

All API routes are served by Spring Boot on `http://localhost:8080` locally (or your configured HTTPS origin in production).

---

## 1. Response Envelope

Every REST endpoint returns the global `ApiResponse<T>` JSON envelope:

```json
{
  "success": true,
  "data": {},
  "errorCode": null,
  "message": null,
  "timestamp": "2026-12-21T20:00:00Z"
}
```

List endpoints wrap items inside `PagedResponse<T>`:

```json
{
  "items": [],
  "page": 0,
  "size": 12,
  "totalItems": 160,
  "totalPages": 14,
  "hasNext": true,
  "hasPrevious": false
}
```

---

## 2. Authentication, Headers & Protection

| Surface / Mechanism | Required Headers | Notes |
| :--- | :--- | :--- |
| **Web (Cookie Auth)** | `X-Auth-Mode: cookie` on login/refresh; `X-Requested-With: XMLHttpRequest` on all mutating calls | Uses `HttpOnly` cookies; CSRF header enforced server-side |
| **Mobile / CLI (Bearer JWT)** | `Authorization: Bearer <accessToken>` | Short-lived access JWT + rotating refresh token |
| **Guest Cart** | `X-Guest-Cart-Token` or `zyntro_guest_cart` cookie | Automatically merged into user cart on login/OAuth exchange |
| **Order Checkout** | `Idempotency-Key: <unique-uuid>` | Mandatory; replays return original order safely |
| **Prometheus Metrics** | `Authorization: Bearer <PROMETHEUS_SCRAPE_TOKEN>` or `SUPER_ADMIN` | Constant-time token comparison on `/actuator/prometheus` |
| **Request Tracing** | Optional `X-Request-Id` | Echoed on responses and injected into structured MDC logs |

### Rate Limits (Redis-Backed)
- **Login brute force:** 5 failures → 15-minute lockout (`auth:login:attempts:{key}`).
- **OTP / Email verification:** 60s resend cooldown, max 3 per 15m window, plus IP cap.
- **Search / Suggest:** `120/min` (search) & `180/min` (suggest) per IP.
- **Cart mutations:** `60/min` per IP (fail-open if Redis is unavailable).
- **Payment webhooks:** `120/min` per IP (fail-open if Redis is unavailable).

---

## 3. Endpoint Map by Module

| Module | Public / Customer Endpoints | Admin Endpoints (`CATALOG_MANAGER` / `SUPPORT` / `SUPER_ADMIN`) |
| :--- | :--- | :--- |
| **Health & Metrics** | `GET /api/v1/health`, `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` | `GET /actuator/prometheus`, `GET /api/v1/admin/system/health` (`SUPER_ADMIN`) |
| **Auth & OAuth2** | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/logout-all`, `GET /auth/oauth/providers`, `POST /auth/oauth/exchange` | — |
| **Verification** | `POST /auth/email/verify`, `/auth/email/resend`, `/auth/password/forgot`, `/auth/password/reset`, `/auth/otp/login/send`, `/auth/otp/login/verify`, `/verification/phone/send`, `/verification/phone/verify`, `/verification/email/resend` | — |
| **Users & Addresses** | `GET/PATCH/DELETE /users/me`, `POST /users/me/change-password`; `GET/POST /users/me/addresses`, `PUT/DELETE /users/me/addresses/{id}`, `PATCH /users/me/addresses/{id}/default` | — |
| **Storefront** | `GET /homepage`, `GET /mega-menu`, `GET /deals/flash`, `GET /categories/{slug}/items` | `GET/POST/PUT/DELETE /admin/banners`, `/admin/deals`, `POST/PUT/DELETE /admin/mega-menu` |
| **Catalog** | `GET /catalog/categories/tree`, `/catalog/categories/{slug}`, `/catalog/brands`, `/catalog/spec-templates`, `/catalog/spec-templates/{slug}` | `GET/POST/PUT/DELETE /admin/catalog/categories` (+ `PATCH /{id}/move`, `PATCH /{id}/active`, `POST /{id}/validate-specs`), `/admin/catalog/brands`, `/admin/catalog/spec-templates` |
| **Products & Media** | `GET /products`, `GET /products/compare`, `GET /products/{slug}` | `GET/POST /admin/products`, `GET/PUT/DELETE /admin/products/{id}`, `PATCH /admin/products/{id}/status`, `POST /admin/media/upload`, `POST /admin/media/presign` |
| **Reviews** | `GET/POST /products/{slug}/reviews`, `PUT/DELETE /products/{slug}/reviews/me` | `GET /admin/reviews`, `PATCH /admin/reviews/{id}/verify`, `PATCH /admin/reviews/{id}/moderation`, `POST /admin/reviews/reconcile/{productId}` |
| **Smart Search** | `GET /search` (facets + dynamic specs), `GET /search/suggest` (typeahead) | `GET /admin/search/status`, `POST /admin/search/reindex` |
| **Delivery** | `GET /delivery/zones`, `/delivery/zones/nearest`, `/delivery/estimate`, `/delivery/pickup-stores`, `/delivery/branches` | — |
| **Cart** | `GET /cart`, `POST /cart/items`, `PATCH/DELETE /cart/items/{sku}`, `DELETE /cart`, `POST/DELETE /cart/coupon`, `POST /cart/merge` | — |
| **Wishlist** | `GET /wishlist`, `POST/DELETE /wishlist/{productId}`, `POST /wishlist/{productId}/move-to-cart` | — |
| **Coupons** | *(applied via `POST /cart/coupon`)* | `GET/POST /admin/coupons`, `PUT /admin/coupons/{id}`, `PATCH /admin/coupons/{id}/active` |
| **Orders** | `POST /orders/checkout`, `GET /orders`, `GET /orders/{id}`, `POST /orders/{id}/cancel`, `POST /orders/{id}/pay`, `GET /orders/{id}/payment-status` | `GET /admin/orders`, `GET /admin/orders/{id}`, `PATCH /admin/orders/{id}/status` (`SUPER_ADMIN` / `SUPPORT`) |
| **Payments & Installments** | `GET /products/{slug}/installments`, `/products/{slug}/offers`, `/payments/installments/calculate`, `/payments/sandbox/sessions/{sessionId}`, `POST /payments/sandbox/sessions/{sessionId}/complete`, `POST /payments/webhooks/{provider}` *(HMAC)* | `GET/POST/PUT /admin/installment-plans`, `PATCH /admin/installment-plans/{id}/active` (`SUPER_ADMIN`) |
| **Admin Ops & Audit** | — | `GET /admin/audit-logs`, `GET /admin/analytics/overview`, `GET /admin/users`, `PATCH /admin/users/{id}/role` (`SUPER_ADMIN`); `GET /admin/inventory/low-stock`, `PATCH /admin/inventory/{sku}` (`SUPER_ADMIN` / `CATALOG_MANAGER`) |

> **Localization Parameter:** Public read endpoints accept `?locale=en` or `?locale=ar`.
