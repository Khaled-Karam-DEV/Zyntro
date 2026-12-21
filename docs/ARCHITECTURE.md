# Zyntro — System Architecture & Diagrams

Back to [README](../README.md) | [API Reference](API_REFERENCE.md) | [Data Model](DATA_MODEL.md) | [Local Setup](LOCAL_SETUP.md)

This document details Zyntro's polyglot architecture, cross-store synchronization, concurrency-safe checkout pipeline, dual-surface authentication, static Vercel demo mode, and core data relationships.

---

## 1. Full Polyglot System Architecture

```mermaid
flowchart LR
    subgraph Clients["Client Surfaces"]
        WEB["Next.js 15 Web & Admin (:3000)"]
        MOB["Flutter Mobile App (iOS / Android)"]
        PROM["Prometheus (:9090) & Grafana (:3002)"]
    end

    subgraph API["Spring Boot 3.5.16 Modular Monolith (:8080)"]
        OBS["RequestCorrelationFilter & ZyntroMetrics"]
        SEC["SecurityConfig + JwtAuthenticationFilter + RBAC"]
        MOD["Domain Modules (auth, user, storefront, catalog, product, review, search, media, delivery, inventory, cart, wishlist, coupon, order, payment, admin)"]
    end

    subgraph Stores["Polyglot Data & Infrastructure"]
        PG[("PostgreSQL 16 (:5432)\nACID Users, Tokens, Addresses,\nStorefront, Reviews, Delivery,\nSKU Inventory, Orders, Payments, Audit")]
        MG[("MongoDB 7 (:27018)\nCategories, Brands, Spec Templates,\n160 Bilingual Products")]
        RD[("Redis 7 (:6379)\nGeneration Caches, Rate Limits,\nOTP Store, Blacklist, Mutex Locks")]
        TS[("Typesense 27.1 (:8108)\nzyntro_products Alias,\nTyped Spec Facets & Synonyms")]
        S3[("Silo / MinIO (:9000)\nzyntro-media Bucket")]
        MP["Mailpit (:1025 / :8025)"]
    end

    WEB <-->|"REST JSON + HttpOnly Cookie + X-Requested-With"| OBS
    MOB <-->|"REST JSON + Bearer JWT + Coalesced Refresh"| OBS
    PROM -->|"Bearer Scrape Token (/actuator/prometheus)"| OBS
    OBS --> SEC
    SEC --> MOD
    MOD --> PG
    MOD --> MG
    MOD --> RD
    MOD --> TS
    MOD --> S3
    MOD --> MP
    WEB -.->|"Admin Presigned PUT & Image GET"| S3
    MOB -.->|"Image GET (10.0.2.2 rewrite on AVD)"| S3
```

### Module Responsibilities (`backend/src/main/java/com/zyntro/api/`)
- **`auth`, `user`, `verification`, `notification`**: JWT rotation, `HttpOnly` cookies, Google/Apple OAuth2 JWKS verification, OTP/email verification, soft-delete PII anonymization, multi-address book.
- **`storefront`, `catalog`, `product`, `review`, `media`**: Hero banners, flash deals, 3-level mega-menu, dynamic `spec_templates`, 160 seeded products, stateless 1..4 product comparison, verified reviews, sanitized S3 media uploads.
- **`search`**: Custom Java HTTP Typesense client with blue/green alias swaps, typed spec facets, EN/AR synonyms, numeric typo guard, and MongoDB fallback.
- **`delivery`, `inventory`, `cart`, `wishlist`, `coupon`, `order`, `payment`**: Egypt governorate/zone ETA engine, authoritative PostgreSQL SKU stock, Redis cart, coupons, idempotent checkout, Sandbox/Paymob webhooks, 15m payment reservation reaper, installment plans & seller offers.
- **`admin`, `observability`**: Append-only redacted audit logs, GMV analytics, low-stock adjustments, user role management with `LAST_SUPER_ADMIN` guard, bounded store health probes, and Micrometer metrics.

---

## 2. Checkout Concurrency, Idempotency & Inventory Lock Flow

Verified under k6 load testing (`100` concurrent VUs competing for `5` units in stock → exact `5` orders created, `95` cleanly rejected, `0` negative stock, `0` 5xx errors).

```mermaid
sequenceDiagram
    autonumber
    actor C as Customer (Web / Mobile)
    participant API as OrderCheckoutService
    participant RD as Redis (Lock & Cart)
    participant PG as PostgreSQL (ACID)
    participant EV as AFTER_COMMIT Listener
    participant MG as MongoDB & Typesense

    C->>API: POST /api/v1/orders/checkout (Idempotency-Key)
    API->>PG: Check existing order by (user_id, idempotency_key)
    alt Replay found
        PG-->>API: Existing order snapshot
        API-->>C: 200 OK (idempotent replay)
    end
    API->>RD: Load cart SKUs & acquire sorted-SKU locks
    API->>PG: BEGIN TX — SELECT sku_inventory FOR UPDATE (sorted SKU order)
    API->>PG: Re-price items & validate coupon (lock-first usage counter)
    alt Price changed vs expectedGrandTotal
        API-->>C: 409 CART_PRICE_CHANGED
    else Insufficient stock
        API-->>C: 409 OUT_OF_STOCK
    end
    API->>PG: Decrement available_qty (CHECK >= 0) & INSERT order + items + history
    PG-->>API: COMMIT
    API->>RD: Release sorted-SKU locks
    API->>EV: Publish OrderPlaced / InventoryChanged events
    EV->>RD: Clear customer cart (COD / paid)
    EV->>MG: Sync MongoDB variant stock & reindex Typesense
    API-->>C: 201 Created (OrderDetailDto)
```

For `CARD` and `INSTALLMENT` checkouts, orders enter `AWAITING_PAYMENT` with a 15-minute `reservation_expires_at`. A Redis-locked scheduled job (`ExpiredPaymentReaperJob`, every 60s, batch 50) expires unpaid reservations and restores PostgreSQL inventory automatically.

---

## 3. Cross-Store Sync & Resilience Pipeline

```mermaid
flowchart TD
    subgraph Reviews["PostgreSQL -> MongoDB Rating Sync"]
        R1["Review Write Commits (PostgreSQL)"] --> R2["AFTER_COMMIT Event"]
        R2 --> R3["Redis Lock: zyntro:lock:rating-sync:productId"]
        R3 --> R4["Recompute Avg & Distribution from PostgreSQL"]
        R4 --> R5["Update ProductDocument.ratingSummary (MongoDB)"]
    end

    subgraph Search["MongoDB -> Typesense Search Sync"]
        S1["Catalog / Product / Brand / Category Event"] --> S2["CatalogSearchSyncListener"]
        S2 --> S3["SearchSyncService Upsert / Delete"]
        S3 --> S4["Typesense Alias: zyntro_products"]
        S5["Admin Reindex"] --> S6["Build New zyntro_products_vTimestamp"]
        S6 --> S7["Atomic Alias Swap & Drop Old Collection"]
    end

    subgraph Fallback["Graceful Degradation"]
        Q1["Incoming Search Query"] --> Q2{"Typesense Healthy?"}
        Q2 -->|"Yes"| S4
        Q2 -->|"No / Timeout"| Q3["MongoFallbackSearchService"]
        C1["Storefront / Catalog Read"] --> C2{"Redis Reachable?"}
        C2 -->|"Hit"| C3["Return Cached JSON"]
        C2 -->|"Miss / DataAccessException"| C4["Fallback to PostgreSQL / MongoDB"]
    end
```

---

## 4. Dual-Surface Auth, Cookie CSRF & Mobile OAuth2 JWKS Flow

```mermaid
sequenceDiagram
    autonumber
    participant W as Next.js Web
    participant M as Flutter Mobile
    participant A as Spring Security / AuthController
    participant J as JwksOAuthIdTokenVerifier
    participant RD as Redis (Blacklist & Attempts)
    participant PG as PostgreSQL (users / tokens)

    rect rgb(245, 242, 240)
        Note over W,PG: Web Auth (HttpOnly Cookie + CSRF Header)
        W->>A: POST /api/v1/auth/login (X-Auth-Mode: cookie, X-Requested-With: XMLHttpRequest)
        A->>RD: Check brute-force lockout (5 fails -> 15m)
        A->>PG: Verify BCrypt password & store hashed refresh token
        A-->>W: Set-Cookie (HttpOnly access & refresh) + merge guest cart
        W->>A: Mutating request (Cookie + X-Requested-With: XMLHttpRequest)
        A->>RD: Verify jti not blacklisted & token > valid_after
    end

    rect rgb(255, 246, 240)
        Note over M,PG: Mobile Auth (Bearer JWT + OAuth2 JWKS)
        M->>A: POST /api/v1/auth/oauth/exchange (provider, idToken, nonce)
        A->>J: Fetch HTTPS-only JWKS (256 KB cap, per-URI lock) & verify RS256 + SHA-256 nonce
        J-->>A: Verified claims (sub, email, email_verified)
        A->>PG: Find/create CUSTOMER & link user_oauth_links (409 on conflict)
        A-->>M: Access + Refresh JWTs -> stored in FlutterSecureStorage
    end
```

---

## 5. Vercel Static Demo Mode Architecture

The public Vercel deployment runs completely standalone at **$0/mo** without requiring Docker or a hosted Spring Boot cluster.

```mermaid
flowchart LR
    GH["GitHub main Branch"] -->|"Push triggers auto-deploy"| VC["Vercel Build (Root: web, NEXT_PUBLIC_DEMO_MODE=true)"]
    VC --> CDN["Vercel Edge CDN (web-delta-three-q7vnpyvi79.vercel.app)"]

    subgraph Browser["Visitor Browser"]
        UI["Next.js 15 App Router UI (EN / AR RTL)"]
        REQ["request() in web/src/lib/api.ts"]
        DEMO["handleDemoRequest() in web/src/lib/demoApi.ts"]
        LS[("localStorage (Cart, Wishlist, ZYNTRO10 Coupon)")]
    end

    subgraph StaticAssets["Bundled Static Assets"]
        JSON["/demo-data/*.json (160 EN + AR Products, Categories, Brands, Zones)"]
        IMG["/demo-media/** (320 Product Images)"]
    end

    CDN --> UI
    UI --> REQ
    REQ -->|"IS_DEMO_MODE = true"| DEMO
    DEMO --> JSON
    DEMO <--> LS
    UI --> IMG
```

When `NEXT_PUBLIC_DEMO_MODE` is unset or `false`, `request()` routes every call to `NEXT_PUBLIC_API_URL` (the live Spring Boot backend).

---

## 6. Core Polyglot Domain Data Model

```mermaid
erDiagram
    USERS ||--o{ ADDRESSES : has
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ USER_OAUTH_LINKS : links
    USERS ||--o{ ORDERS : places
    USERS ||--o{ PRODUCT_REVIEWS : writes
    USERS ||--o{ WISHLISTS : saves
    GOVERNORATES ||--o{ DELIVERY_ZONES : contains
    GOVERNORATES ||--o{ STORE_BRANCHES : hosts
    ORDERS ||--o{ ORDER_ITEMS : contains
    ORDERS ||--o{ ORDER_STATUS_HISTORY : tracks
    ORDERS ||--o{ PAYMENT_TRANSACTIONS : attempts
    COUPONS ||--o{ COUPON_REDEMPTIONS : records
    ORDERS ||--o| COUPON_REDEMPTIONS : applies
    CATEGORIES ||--o{ PRODUCTS : classifies
    BRANDS ||--o{ PRODUCTS : manufactures
    SPEC_TEMPLATES ||--o{ CATEGORIES : governs
    PRODUCTS ||--o{ SKU_INVENTORY : "tracked by SKU in Postgres"
    PRODUCTS ||--o{ PRODUCT_SELLER_OFFERS : "partner offers in Postgres"
    PRODUCTS ||--o{ PRODUCT_REVIEWS : "rating synced to MongoDB"

    USERS {
        uuid id PK
        string email UK
        string role
        boolean email_verified
        boolean deleted
    }
    ORDERS {
        uuid id PK
        string order_number UK
        uuid user_id FK
        string idempotency_key
        string status
        string payment_status
        decimal grand_total
    }
    SKU_INVENTORY {
        string sku PK
        int available_qty
        long version
    }
    PRODUCTS {
        string id PK
        string slug UK
        string status
        string categoryId FK
        string brandId FK
    }
```

---

## 7. Non-Negotiable Engineering & Bilingual UI Invariants

1. **Money & IDs:** Always `UUID` identifiers and `BigDecimal` (`scale = 2`) / PostgreSQL `DECIMAL(12,2)` — never `float` or `double`.
2. **CSRF Defense:** Every cookie-authenticated mutating request (`POST`, `PUT`, `PATCH`, `DELETE`) must send `X-Requested-With: XMLHttpRequest`.
3. **Optimistic Locking:** Mutable MongoDB documents use `@Version`; admin updates round-trip `version` and handle `409 CONCURRENT_MODIFICATION`.
4. **Visibility Rules:** Public catalog/search queries enforce `status == PUBLISHED`, `brand.active == true`, `category.active == true`, and all ancestor categories active.
5. **Bounded Inputs:** Pagination (`page 0..1000`, `size 1..48`), numeric filters (`0..10_000_000`), and spec counts/lengths are strictly clamped before hitting data stores.
6. **Bilingual EN/AR & RTL:** All numbers render strictly in **Western digits (`0-9`)**, technical tokens/SKUs/units stay wrapped in `dir="ltr"`, and layouts use logical properties (`ps-`/`pe-`, `ms-`/`me-`, `EdgeInsetsDirectional`).
