# Zyntro — Bilingual Omnichannel Electronics E-Commerce Platform

[![Five left and a hundred buyers, the site turning to Arabic, and the checkout race](media/preview.webp)](https://github.com/Khaled-Karam-DEV/Zyntro/raw/main/media/zyntro-promo.mp4)

*Click the picture to download the 75-second film, with sound.*

[![Live Demo](https://img.shields.io/badge/Live%20Demo-Vercel-100400?logo=vercel&logoColor=white)](https://zyntro-store.vercel.app)
[![Backend](https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F?logo=springboot&logoColor=white)](backend/)
[![Web](https://img.shields.io/badge/Next.js-15.5.31-000000?logo=nextdotjs&logoColor=white)](web/)
[![Mobile](https://img.shields.io/badge/Flutter-3.44.2-02569B?logo=flutter&logoColor=white)](mobile/)
[![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)](backend/)

**Zyntro** is a production-styled, full-stack **bilingual (English & Arabic RTL)** electronics and home appliances e-commerce platform spanning three surfaces — **Web Storefront & Admin Studio**, **Flutter Mobile App (iOS / Android)**, and a **Spring Boot modular monolith REST API** backed by polyglot persistence (**PostgreSQL**, **MongoDB**, **Redis**, **Typesense**, and **S3/MinIO**).

> **Live Demo (Static Frontend Mode on Vercel):** https://zyntro-store.vercel.app  
> **Flutter Web Demo (Demo Data):** https://zyntro-store.vercel.app/mobile-demo/index.html  
> **Android Demo APK:** [GitHub Releases](https://github.com/Khaled-Karam-DEV/Zyntro/releases)  
> Powered by pre-exported JSON snapshots and local demo media — **no live backend server is attached to the deployed demo**. Browse all **160 seeded products**, switch instantly between **English (LTR)** and **Arabic (RTL)** (preserving Western digits `0-9`), filter/search products, compare specs side-by-side, estimate Egypt delivery windows & installments, and test the cart (`ZYNTRO10` demo coupon for 10% off).  
> *(Authentication, real checkout transactions, and admin mutations run against the full local Docker + Spring Boot stack.)*

---

## Documentation Index

| Document | Contents |
| :--- | :--- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | System architecture, polyglot sync, checkout concurrency, dual-surface auth/OAuth2, Vercel demo mode, and domain ER Mermaid diagrams |
| [docs/API_REFERENCE.md](docs/API_REFERENCE.md) | Complete `/api/v1` REST API reference across all 15 modules, auth headers, `ApiResponse<T>` envelope, and rate limits |
| [docs/DATA_MODEL.md](docs/DATA_MODEL.md) | PostgreSQL Flyway migrations (`V1`–`V10`), MongoDB collections, Redis key namespaces/TTLs/locks, and Typesense search schema |
| [docs/LOCAL_SETUP.md](docs/LOCAL_SETUP.md) | Local Docker Compose, Spring Boot, Next.js, Flutter setup, test suites, Playwright E2E, and k6 load testing |
| [docs/release/LAUNCH_RUNBOOK.md](docs/release/LAUNCH_RUNBOOK.md) | Production cutover checklist, secret rotation, OAuth setup, and mobile store publishing |

---

## High-Level System Architecture

```mermaid
flowchart LR
    subgraph Clients["Client Surfaces"]
        WEB["Next.js 15 Web & Admin Studio"]
        MOB["Flutter Mobile App (iOS / Android)"]
    end

    subgraph API["Spring Boot 3.5.16 REST API"]
        SEC["Security Filter Chain (JWT + HttpOnly Cookies + RBAC)"]
        MOD["20 Domain Packages / 31 REST Controllers"]
    end

    subgraph Data["Polyglot Data & Infra"]
        PG[("PostgreSQL 16 (ACID Core)")]
        MG[("MongoDB 7 (Catalog & 160 Products)")]
        RD[("Redis 7 (Cache, Locks, Rate Limits)")]
        TS[("Typesense 27.1 (Faceted Search)")]
        S3[("Silo / MinIO (S3 Media)")]
        MP["Mailpit (Local SMTP)"]
    end

    WEB <-->|"REST JSON + Cookie CSRF"| SEC
    MOB <-->|"REST JSON + Bearer JWT"| SEC
    SEC --> MOD
    MOD --> PG
    MOD --> MG
    MOD --> RD
    MOD --> TS
    MOD --> S3
    MOD --> MP
```

---

## Tech Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| **Backend API** | Java, Maven, Spring Boot, Spring Security, JJWT, AWS SDK v2 S3 | Java `17`, Spring Boot `3.5.16`, `jjwt 0.13.0`, `s3 2.61.2` |
| **Relational DB** | PostgreSQL + Flyway + JPA/Hibernate (`ddl-auto: validate`) | `postgres:16-alpine` (`V1`–`V10`) |
| **Document DB** | MongoDB + Spring Data MongoDB (`@Version` optimistic locking) | `mongo:7` (`zyntro_catalog`) |
| **Cache & Locks** | Redis (AOF, Lua rate limiters, distributed mutex locks) | `redis:7-alpine` |
| **Search Engine** | Typesense (blue/green collection aliases + typed spec facets) | `typesense/typesense:27.1` |
| **Object Storage** | Silo / MinIO locally (Cloudflare R2 / AWS S3 in production) | `pgsty/silo` (`zyntro-media` bucket) |
| **Web & Admin** | Next.js App Router, React, TypeScript, Tailwind CSS, Lucide | Next `^15.5.31`, React `^19.0.0`, TS `^5.7.3`, Tailwind `^4.0.9` |
| **Mobile App** | Flutter, Dart, `http`, `flutter_secure_storage`, Google/Apple OAuth | Flutter `3.44.2`, Dart `^3.12.2` |
| **Monitoring & QA** | Prometheus, Grafana, Playwright E2E, k6 Load Testing, GitHub Actions | `grafana/k6:0.55.0`, `@playwright/test ^1.66.1` |

---

## Key Engineering Highlights

- **Bilingual EN/AR (RTL) Native Architecture:** Full layout mirroring with CSS/Flutter logical properties (`ps-`/`pe-`, `EdgeInsetsDirectional`), **Western/Latin digits (`0-9`)** enforced everywhere, and technical tokens (`16 GB RAM`, `5G`, `120 Hz`, `SM-S928B`) wrapped in `dir="ltr"`.
- **Polyglot Persistence with Clear Boundaries:** Strict ACID truth in PostgreSQL (users, auth tokens, inventory, orders, payments, reviews, audit logs) paired with flexible MongoDB catalog schemas (`spec_templates`, variants, 160 seeded electronics items).
- **Concurrency-Safe Checkout:** Mandatory `Idempotency-Key`, sorted-SKU Redis/PostgreSQL locking, `CHECK (available_qty >= 0)`, optimistic locking (`@Version`), `409 CART_PRICE_CHANGED` protection, and 15-minute payment reservations with a Redis-locked reaper job.
- **Typesense Smart Search:** Blue/green zero-downtime alias swaps (`zyntro_products`), collision-free typed spec prefixes (`spec_num_*`, `spec_enum_*`, `spec_multi_*`, `spec_bool_*`), 27 EN/AR synonyms, Arabic normalization, numeric typo protection, and transparent MongoDB fallback.
- **Hardened Media Upload Pipeline:** Image bomb guard (`4096×4096` / `16 MP`), magic-byte + AVIF `ftyp` validation, JPEG/PNG re-encoding, metadata stripping, and 24-hour orphan media cleanup.
- **Security & Dual-Surface Auth:** `HttpOnly` cookie auth with `X-Requested-With: XMLHttpRequest` CSRF validation on Web, coalesced `Bearer` JWT refresh + `flutter_secure_storage` on Mobile, Google/Apple RS256 JWKS OAuth2 token exchange, brute-force lockouts, and append-only redacted `admin_audit_logs`.
- **Zyntro Retail Design System:** Espresso ink (`#100400`), Zyntro orange (`#FF531C`), warm stone image stages (`#F5F2F0`), `DM Sans` + `Archivo` + `Noto Sans Arabic`, dark mode support, and custom Zyntro brand lockups.

---

## Verified Quality & Load-Test Results

> **Note:** Both k6 load tests below ran **locally** against the Docker Compose + Spring Boot stack (`application-loadtest.yml`), not against the static Vercel demo.

| Check | Result |
| :--- | :--- |
| **Backend Tests (`mvn test`)** | `225 / 225` passing across `71` test classes |
| **Web Lint & Build (`npm.cmd run lint && build`)** | `0` ESLint warnings/errors, `33 / 33` routes compiled |
| **Playwright E2E (`web/e2e/`)** | `4 / 4` passing (storefront, RTL/SEO, admin studio) |
| **Flutter Analysis & Tests** | `0` analyzer issues, `41 / 41` tests passing across `9` suites |
| **k6 Hot-Read Spike (`300 req/s`)** | `7,554 / 7,554` HTTP `200`, `300.37 req/s`, `p(95) = 60.34 ms`, `0` 5xx errors |
| **k6 100-VU Checkout Stampede (`5` units in stock)** | Exact `5` orders succeeded, `95` rejected cleanly, `0` negative stock, `0` 5xx errors |

---

## Repository Structure

```text
.
├── backend/                 # Spring Boot 3.5.16 REST API (20 domain packages, Flyway V1–V10)
├── web/                     # Next.js 15 storefront, 9-route /admin/* studio & static Vercel demo mode
├── mobile/                  # Flutter 3.44.2 mobile app (iOS / Android, 13 feature modules)
├── infra/                   # Docker Compose stacks (local infra + Prometheus/Grafana monitoring)
├── scripts/
│   ├── ops/                 # Backup, restore & rolling-deploy scripts (.sh & .ps1)
│   └── load-test/           # k6 hot-read spike & 100-VU checkout stampede scripts
├── docs/                    # Architecture diagrams, API reference, data model, setup & launch runbook
└── .github/workflows/       # CI and manual/tag-triggered CD pipelines
```

---

## Quick Start

For full step-by-step instructions, see [docs/LOCAL_SETUP.md](docs/LOCAL_SETUP.md).

```powershell
# 1. Start the 6 local infrastructure containers
docker compose -f infra/docker-compose.yml up -d

# 2. Run the Spring Boot API (:8080)
cd backend; mvn spring-boot:run

# 3. Run the Next.js Web Storefront & Admin Studio (:3000)
cd web; npm.cmd install; npm.cmd run dev

# 4. Run the Flutter Mobile App
cd mobile; flutter pub get; flutter run
```
