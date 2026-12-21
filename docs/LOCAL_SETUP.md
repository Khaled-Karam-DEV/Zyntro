# Zyntro — Local Setup, Testing & Load Testing

Back to [README](../README.md) | [Architecture](ARCHITECTURE.md) | [API Reference](API_REFERENCE.md) | [Data Model](DATA_MODEL.md)

---

## 1. Prerequisites

- **Docker Desktop** (for PostgreSQL, MongoDB, Redis, Typesense, Silo/MinIO, and Mailpit)
- **Java 17** & **Maven 3.9+**
- **Node.js 20+** & **npm**
- **Flutter 3.44.x** & **Dart 3.12.x** *(optional — for mobile development)*

---

## 2. Environment Variables

Copy `.env.example` (or create `.env` in the repo root) and configure local values — **never commit `.env`**:

```env
POSTGRES_DB=zyntro
POSTGRES_USER=zyntro_user
POSTGRES_PASSWORD=<your-local-db-password>
MONGO_USER=zyntro_mongo
MONGO_PASSWORD=<your-local-mongo-password>
REDIS_PASSWORD=<your-local-redis-password>
TYPESENSE_API_KEY=<your-local-typesense-key>
MINIO_ROOT_USER=zyntro_minio
MINIO_ROOT_PASSWORD=<your-local-minio-password>
JWT_SECRET=<min-256-bit-random-secret>
COOKIE_SECURE=false
ZYNTRO_SMS_PROVIDER=mock
```

For `web/.env.local` (live backend mode):
```env
NEXT_PUBLIC_API_URL=http://localhost:8080
```

For **static Vercel Demo Mode** (no Docker or backend required):
```env
NEXT_PUBLIC_DEMO_MODE=true
```

---

## 3. Running Locally (All 3 Surfaces)

### 1. Start Infrastructure Containers (Docker)
```powershell
docker compose -f infra/docker-compose.yml up -d
```

| Service | Local URL / Port | Purpose |
| :--- | :--- | :--- |
| PostgreSQL 16 | `localhost:5432` | Core ACID database (`zyntro`) |
| MongoDB 7 | `localhost:27018` | Catalog document DB (`zyntro_catalog`) |
| Redis 7 | `localhost:6379` | Caches, locks, OTPs, rate limits |
| Typesense 27.1 | `http://localhost:8108` | Smart search & facets (`zyntro_products`) |
| Silo / MinIO | `http://localhost:9000` (API) / `:9001` (UI) | S3 media bucket (`zyntro-media`) |
| Mailpit | `http://localhost:8025` (UI) / `:1025` (SMTP) | Local email inbox (verification/reset links) |

### 2. Start Spring Boot Backend (`:8080`)
```powershell
cd backend
mvn spring-boot:run
```
Verify health: `http://localhost:8080/api/v1/health`

### 3. Start Next.js Web Storefront & Admin Studio (`:3000`)
```powershell
cd web
npm.cmd install
npm.cmd run dev
```
- Storefront: `http://localhost:3000`
- Admin Studio: `http://localhost:3000/admin` (requires `CATALOG_MANAGER` / `SUPER_ADMIN` role)

### 4. Run Flutter Mobile App
```powershell
cd mobile
flutter pub get
flutter run
```
*(Android emulator automatically rewrites `localhost:9000` media URLs to `10.0.2.2:9000`. Override API base URL with `--dart-define=ZYNTRO_API_BASE_URL=...`.)*

---

## 4. Verification, Tests & E2E

### Backend Unit & Slice Tests
```powershell
cd backend
mvn test
```
*Last verified:* `225 / 225` passing across `71` test classes.

### Web Lint, Production Build & Playwright E2E
```powershell
cd web
npm.cmd run lint
npm.cmd run build
npx.cmd playwright test
```
*Last verified:* `0` ESLint warnings/errors, `33 / 33` routes built, `4 / 4` Playwright E2E specs passing.

### Flutter Static Analysis & Tests
```powershell
cd mobile
flutter analyze
flutter test
```
*Last verified:* `0` analyzer issues, `41 / 41` tests passing across `9` suites.

---

## 5. k6 Load Testing

Scripts live under `scripts/load-test/` (`hot-read-spike.js`, `checkout-stampede.js`, `Invoke-ZyntroLoadTest.ps1`, `run-load-test.sh`).

Run against a local non-production instance running the `loadtest` Spring profile:
```powershell
.\scripts\load-test\Invoke-ZyntroLoadTest.ps1
```

*Last verified results:*
- **Hot-Read Spike (`300 req/s`):** `7,554 / 7,554` HTTP `200`, `p(95) = 60.34 ms`, `0` 5xx errors.
- **100-VU Checkout Stampede (`5` units in stock):** exact `5` orders created, `95` rejected cleanly, `0` negative stock, `0` 5xx errors.
