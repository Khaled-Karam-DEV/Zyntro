# Zyntro — Production Launch, Secret Rotation & Store Publishing Runbook

## 1. Pre-Launch Technical Gate
- Backend: `mvn test` passes (all JUnit + `@WebMvcTest` suites green).
- Web: `npm.cmd run lint`, `npm.cmd run build`, and `npm.cmd run test:e2e` (Playwright critical journeys + Arabic RTL + SEO JSON-LD + legal/manifest checks) pass 100%.
- Mobile: `flutter analyze` (0 issues) and `flutter test` pass 100%.
- Load Testing: `scripts/load-test/Invoke-ZyntroLoadTest.ps1` (run against `dev,loadtest` profile only) verifies Hot Read Spike `p(95) < 500ms` / `0` 5xx AND 100-VU Checkout Stampede creates exact `5` orders, `0` negative stock, and `0` 5xx.
- Disaster Recovery: Phase 12 encrypted backup & scratch-DB restore verified (`Test-ZyntroBackupRestore.ps1` on Windows / `verify-backup-restore.sh` on Linux VPS).

## 2. Production Environment Lock Checklist (`SPRING_PROFILES_ACTIVE=prod`)
- [ ] **Never** enable `loadtest` or `dev` profiles in production.
- [ ] `COOKIE_SECURE=true` and `ZYNTRO_PAYMENT_SANDBOX_ENABLED=false` (enforced by `application-prod.yml`).
- [ ] `ZYNTRO_CATALOG_SEED_ENABLED=false`, `ZYNTRO_INVENTORY_BOOTSTRAP_ENABLED=false`, `ZYNTRO_SELLER_OFFERS_BOOTSTRAP_ENABLED=false`, `ZYNTRO_MEDIA_BOOTSTRAP_ENABLED=false`, `ZYNTRO_SEARCH_BOOTSTRAP_ENABLED=false`.
- [ ] `ZYNTRO_SMS_PROVIDER` set to real SMS gateway (never `mock`).
- [ ] `CORS_ALLOWED_ORIGINS` strictly set to production HTTPS storefront/admin domains only.
- [ ] `NEXT_PUBLIC_SITE_URL`, `NEXT_PUBLIC_API_URL`, and `NEXT_PUBLIC_MEDIA_URL` set to production HTTPS origins.
- [ ] `ANDROID_PACKAGE_NAME`, `ANDROID_SHA256_CERT_FINGERPRINTS`, `APPLE_TEAM_ID`, and `APPLE_BUNDLE_ID` configured so `/.well-known/assetlinks.json` and `/.well-known/apple-app-site-association` serve live association manifests.

## 3. Secret Rotation Matrix (Mandatory Before Cutover)
Rotate every value that existed in local `.env` or dev defaults:
1. `POSTGRES_PASSWORD` (PostgreSQL `zyntro_user`).
2. `MONGO_PASSWORD` (MongoDB `zyntro_mongo`).
3. `REDIS_PASSWORD` (Redis AOF instance).
4. `TYPESENSE_API_KEY` (Admin + scoped search key).
5. `MINIO_PASSWORD` / Cloudflare R2 Access Key & Secret (`MINIO_INCLUDE_BUCKET_IN_PUBLIC_URL=false` for R2 custom domain).
6. `JWT_SECRET` (rotate via `JWT_SECRET_PREVIOUS` for zero-downtime rollover, then clear previous after 24h).
7. `PAYMOB_API_KEY`, `PAYMOB_SECRET_KEY`, `PAYMOB_HMAC_SECRET` (live credentials only).
8. `PROMETHEUS_SCRAPE_TOKEN` (minimum 32-byte random token).
9. `GOOGLE_OAUTH_ENABLED` / `GOOGLE_OAUTH_CLIENT_IDS` and `APPLE_OAUTH_ENABLED` / `APPLE_OAUTH_CLIENT_IDS` (note: keep both enabled or both disabled on iOS for Apple Guideline 4.8).

## 4. Google Play Store Submission Checklist
- Create upload keystore outside the repo, copy `mobile/android/key.properties.example` to `mobile/android/key.properties` (gitignored), and build signed App Bundle:
  `flutter build appbundle --release --dart-define=API_BASE_URL=https://api.your-domain.com`
- Enable Play App Signing and upload SHA-256 certificate fingerprint to `ANDROID_SHA256_CERT_FINGERPRINTS`.
- Data Safety Form: declare Name, Email, Phone, Physical Address, Purchase History (encrypted in transit, not shared for advertising/tracking), and link live `/privacy` URL plus in-app **Delete account** instructions (`Account → Delete account`).
- Provide dedicated Store Reviewer demo credentials (non-admin `CUSTOMER` account provisioned explicitly in staging/review environment — never hardcoded in prod defaults).

## 5. Apple App Store Connect Submission Checklist
- **Guideline 4.8 (Social Login Parity):** `SocialAuthSection` automatically hides Google Sign-In on iOS unless Sign in with Apple is also enabled in `/api/v1/auth/oauth/providers`. Enable "Sign in with Apple" capability in Xcode + Apple Developer Portal when turning on social login.
- **Guideline 3.1.3(e) (Physical Goods):** Electronics sold for physical delivery use third-party payment gateways / COD (0% Apple IAP).
- **Guideline 5.1.1 (Guest Browsing):** Users can browse, search, compare, estimate delivery, and add to cart without logging in.
- **Guideline 5.1.1(v) (In-App Account Deletion):** Working **Delete account** confirmation dialog inside `Account` tab (`DELETE /api/v1/users/me`).
- **Privacy Manifest:** `mobile/ios/Runner/PrivacyInfo.xcprivacy` included; `ITSAppUsesNonExemptEncryption=false` and `NSLocationWhenInUseUsageDescription` set in `Info.plist`.
- **Associated Domains:** Add `applinks:your-domain.com` capability in Xcode matching `/.well-known/apple-app-site-association`.
- **Reviewer Notes:** Explain Egypt COD checkout flow, provide isolated demo `CUSTOMER` credentials + staging test OTP guidance (if OTP tested), and note that `Delete account` is accessible under `Account → Delete account`.
