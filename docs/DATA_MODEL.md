# Zyntro — Data Model (PostgreSQL, MongoDB, Redis & Typesense)

Back to [README](../README.md) | [Architecture](ARCHITECTURE.md) | [API Reference](API_REFERENCE.md) | [Local Setup](LOCAL_SETUP.md)

Zyntro separates strict transactional truth (**PostgreSQL**) from flexible bilingual product specifications (**MongoDB**), low-latency coordination (**Redis**), and faceted search (**Typesense**).

---

## 1. PostgreSQL Schema (`zyntro`, Flyway `V1`–`V10`)

Managed strictly via Flyway migrations (`backend/src/main/resources/db/migration/`), with Hibernate `ddl-auto: validate`.

| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| **`V1__init_schema.sql`** | Extensions & baseline | Core schema setup |
| **`V2__create_users_and_addresses.sql`** | `users`, `user_oauth_links`, `refresh_tokens`, `addresses` | Identity (UUID PK, E.164 phone, soft-delete PII), OAuth links, rotating hashed refresh tokens, saved address book |
| **`V3__create_verification_tokens.sql`** | `verification_tokens` | Single-use hashed email verification & password reset tokens (30m TTL) |
| **`V4__create_homepage_and_megamenu.sql`** | `hero_banners`, `mega_menu_nodes`, `flash_deals` | Storefront CMS with `is_default` fallback banner, 3-level mega-menu, `DECIMAL(12,2)` flash deals |
| **`V5__create_product_reviews.sql`** | `product_reviews` | Ratings (1–5), verified purchase flag, moderation status, unique active review per `(product_id, user_id)` |
| **`V6__promote_smartwatches_department.sql`** | Data migration | Promotes `smartwatches` to a Level 1 root department (`1..7` root ordering) |
| **`V7__create_delivery_zones_and_store_branches.sql`** | `governorates` (19), `delivery_zones` (40), `store_branches` (12) | Egypt shipping fees, ETAs, heavy appliance surcharges, pickup branches, nullable `addresses.zone_id` FK |
| **`V8__create_inventory_cart_coupons_orders.sql`** | `sku_inventory`, `wishlists`, `coupons`, `coupon_redemptions`, `orders`, `order_items`, `order_status_history` | Authoritative SKU stock (`CHECK (available_qty >= 0)`, `@Version`), idempotent orders (`(user_id, idempotency_key)` unique), immutable address snapshots |
| **`V9__create_payments_installments_offers.sql`** | `payment_transactions`, `payment_webhook_events`, `installment_plans` (14), `product_seller_offers` (40) | Online payment reservations, HMAC webhook idempotency (`(provider, provider_event_id)`), bank/BNPL installment plans, partner offers |
| **`V10__create_admin_audit_logs.sql`** | `admin_audit_logs` | Append-only JSONB before/after snapshots with recursive sensitive-key redaction + 4 query indexes |

---

## 2. MongoDB Collections (`zyntro_catalog`)

Every mutable document uses `@Version` optimistic locking and UUID string `_id` keys.

| Collection | Key Fields & Constraints |
| :--- | :--- |
| **`categories`** | `slug` (unique), `previousSlugs[]`, `parentId`, `ancestors[]`, `level` (`1..3`), `specTemplateId`, `active`, bilingual `name`/`description`, `imageUrl` (24 categories, 7 root departments) |
| **`brands`** | `slug` (unique), bilingual `name`, `logoUrl`, `featured`, `active` (10 seeded brands) |
| **`spec_templates`** | `slug` (unique), `schemaVersion`, `fields[]` (`key`, `dataType`, bilingual labels/groups/units, `minValue`/`maxValue`, `allowedValues[]`, `filterable`, `comparable`) (8 templates) |
| **`products`** | `slug` (unique), `previousSlugs[]`, `categoryId`, `brandId`, `status` (`DRAFT` \| `PUBLISHED` \| `ARCHIVED`), bilingual copy, `gallery[]`, `variants[]` (unique `sku`, `BigDecimal` prices), `specs`, `keyFeatures[]`, nullable `warranty`, denormalized `ratingSummary` (160 seeded items) |

---

## 3. Redis Key Namespaces (`redis:7-alpine`)

| Key Pattern | Owner | Purpose & TTL |
| :--- | :--- | :--- |
| `auth:login:attempts:{key}` | `RedisLoginAttemptService` | Brute-force lockout (`5` failures → `15m`) |
| `auth:blacklist:{jti}` | `RedisTokenBlacklistService` | Revoked JWT `jti` until natural expiry |
| `auth:user:valid_after:{userId}` | `RedisTokenBlacklistService` | User-wide `logout-all` / password-change cutoff |
| `verification:otp:{PURPOSE}:{phoneE164}` | `RedisOtpStore` | Hashed 6-digit OTP (`5m` TTL, max `5` guesses) |
| `verification:rl:cooldown:*` / `window:*` / `ip:*` | `RedisVerificationRateLimiter` | Atomic Lua cooldown + window + IP limits |
| `zyntro:homepage:v1:{locale}` | `RedisStorefrontCacheService` | Homepage JSON (`5m` max TTL, capped at next deal boundary ±15s jitter) |
| `zyntro:megamenu:v1:{locale}` | `RedisStorefrontCacheService` | 3-level mega-menu JSON (`15m` TTL) |
| `zyntro:catalog:v1:gen` & `:{gen}:{suffix}` | `RedisCatalogCacheService` | O(1) atomic generation-key cache invalidation (`10m` TTL) |
| `zyntro:delivery:v1:{zones\|branches}:{locale}` | `RedisDeliveryCacheService` | Egypt zones & branches cache (`30m` TTL) |
| `zyntro:payment:v1:plans:{locale}` | `InstallmentCalculatorService` | Active installment plans cache (`30m` TTL) |
| `zyntro:cart:user:{userId}` / `:guest:{token}` | `RedisCartStore` | User cart (`30d` TTL) & guest cart (`14d` TTL) |
| `zyntro:rl:review:{userId}` / `:search:{type}:{ip}` / `:cart:{ip}` / `:webhook:{ip}` | Rate limiters | Per-user / per-IP request throttling |
| `zyntro:lock:*` | Distributed locks | Short-lived mutexes (`homepage`, `orphan-media-cleanup`, `rating-sync`, `search-reindex`, `sku:{sku}`, `expired-payment-reaper`) |

---

## 4. Typesense Search Index (`zyntro_products`)

- **Blue/Green Alias Swapping:** Alias `zyntro_products` points to timestamped physical collections (`zyntro_products_v{epochMillis}`). Reindex builds the new collection completely, swaps the alias atomically, and deletes older collections.
- **Collision-Free Typed Spec Fields:** Dynamic attributes are prefixed by data type: `spec_num_{key}`, `spec_enum_{key}`, `spec_multi_{key}`, `spec_bool_{key}`.
- **Bilingual Search Quality:** 27 EN/AR electronics synonyms, Arabic character normalization (`أ/إ/آ→ا`, `ة→ه`, `ى→ي`, tatweel removal), and `num_typos = 0` on numeric/model tokens (`512`, `S26`, `55`).
