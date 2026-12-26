import { appendSearchFilterParams } from "./searchQuery";

export interface ApiEnvelope<T> {
  success: boolean;
  data?: T;
  errorCode?: string;
  message?: string;
  timestamp: string;
}

export interface MediaUploadResponse {
  objectKey: string;
  publicUrl: string;
  contentType: string;
  fileSizeBytes: number;
  width: number;
  height: number;
  exifStripped: boolean;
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

export interface OAuthProviders {
  googleEnabled: boolean;
  appleEnabled: boolean;
  googleClientId: string | null;
  appleServiceId: string | null;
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
  productSlug?: string | null;
  primaryImageUrl?: string | null;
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

export type ProductStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";
export type WarrantyType = "MANUFACTURER" | "EXTENDED" | "DISTRIBUTOR";
export type ReviewStatus = "PUBLISHED" | "HIDDEN" | "DELETED";

export interface ProductCard {
  id: string;
  slug: string;
  name: string;
  shortDescription: string | null;
  modelNumber: string | null;
  brandName: string;
  brandSlug: string;
  categoryName: string;
  categorySlug: string;
  primaryImageUrl: string | null;
  minPrice: number;
  maxPrice: number;
  compareAtPrice: number | null;
  discountPercent: number | null;
  inStock: boolean;
  hasVariants: boolean;
  hasWarranty: boolean;
  featured: boolean;
  averageRating: number;
  reviewCount: number;
}

export interface ProductMedia {
  objectKey: string;
  url: string;
  alt: string | null;
  sortOrder: number;
  primary: boolean;
}

export interface VariantOption {
  name: string;
  value: string;
}

export interface ProductVariant {
  id: string;
  sku: string;
  label: string | null;
  options: VariantOption[];
  price: number;
  compareAtPrice: number | null;
  discountPercent: number | null;
  stockQuantity: number;
  inStock: boolean;
  defaultVariant: boolean;
  imageKeys: string[];
}

export interface ProductSpecEntry {
  key: string;
  label: string;
  displayValue: string;
  rawValue: unknown;
  unit: string | null;
  comparable: boolean;
}

export interface ProductSpecGroup {
  groupName: string;
  items: ProductSpecEntry[];
}

export interface ProductKeyFeatureGroup {
  title: string;
  bullets: string[];
}

export interface ProductWarranty {
  durationMonths: number;
  type: WarrantyType;
  provider: string;
  notes: string | null;
}

export interface RatingSummary {
  averageRating: number;
  reviewCount: number;
  verifiedReviewCount: number;
  distribution: Record<string, number>;
}

export interface ProductDetail {
  id: string;
  requestedSlug: string;
  canonicalSlug: string;
  name: string;
  shortDescription: string | null;
  description: string | null;
  modelNumber: string | null;
  brand: { id: string; slug: string; name: string; logoUrl: string | null };
  breadcrumbs: { id: string; slug: string; name: string }[];
  gallery: ProductMedia[];
  variants: ProductVariant[];
  defaultSelectedVariantId: string | null;
  specGroups: ProductSpecGroup[];
  keyFeatures: ProductKeyFeatureGroup[];
  warranty: ProductWarranty | null;
  ratingSummary: RatingSummary;
  createdAt: string;
  updatedAt: string;
}

export interface ProductReview {
  id: string;
  productId: string;
  authorName: string;
  rating: number;
  title: string;
  comment: string;
  verifiedPurchase: boolean;
  ownReview: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProductReviewsPage {
  summary: RatingSummary;
  reviews: PagedResponse<ProductReview>;
  myReview: ProductReview | null;
}

export interface PresignUploadResponse {
  objectKey: string;
  uploadUrl: string;
  publicUrl: string;
  contentType: string;
  fileSizeBytes: number;
  expiresAt: string;
  requiredHeaders: Record<string, string>;
}

export interface AdminProductMediaInput {
  objectKey: string;
  url?: string;
  altEn?: string | null;
  altAr?: string | null;
  sortOrder: number;
  primary: boolean;
}

export interface AdminVariantOptionInput {
  nameEn: string;
  nameAr: string;
  valueEn: string;
  valueAr: string;
}

export interface AdminProductVariantInput {
  id?: string | null;
  sku: string;
  labelEn?: string | null;
  labelAr?: string | null;
  options: AdminVariantOptionInput[];
  price: number;
  compareAtPrice?: number | null;
  stockQuantity: number;
  active: boolean;
  defaultVariant: boolean;
  imageKeys: string[];
}

export interface AdminProductWarrantyInput {
  durationMonths: number;
  type: WarrantyType;
  providerEn: string;
  providerAr: string;
  notesEn?: string | null;
  notesAr?: string | null;
}

export interface AdminProductSummary {
  id: string;
  slug: string;
  nameEn: string;
  nameAr: string;
  modelNumber: string | null;
  categoryId: string;
  categoryNameEn: string;
  brandId: string;
  brandNameEn: string;
  status: ProductStatus;
  featured: boolean;
  primaryImageUrl: string | null;
  minPrice: number;
  maxPrice: number;
  variantCount: number;
  totalStock: number;
  hasWarranty: boolean;
  averageRating: number;
  reviewCount: number;
  updatedAt: string;
  version: number | null;
}

export interface AdminProduct {
  id: string;
  slug: string;
  previousSlugs: string[];
  categoryId: string;
  categoryPathIds: string[];
  brandId: string;
  modelNumber: string | null;
  nameEn: string;
  nameAr: string;
  shortDescriptionEn: string | null;
  shortDescriptionAr: string | null;
  descriptionEn: string | null;
  descriptionAr: string | null;
  status: ProductStatus;
  featured: boolean;
  gallery: AdminProductMediaInput[];
  variants: AdminProductVariantInput[];
  minPrice: number;
  maxPrice: number;
  hasDiscount: boolean;
  inStock: boolean;
  specTemplateId: string | null;
  specTemplateVersion: number | null;
  specs: Record<string, unknown>;
  keyFeatures?: ProductKeyFeatureGroup[];
  warranty: AdminProductWarrantyInput | null;
  ratingSummary: {
    averageRating: number;
    reviewCount: number;
    verifiedReviewCount: number;
  };
  createdAt: string;
  updatedAt: string;
  version: number | null;
}

export interface AdminProductRequest {
  slug: string;
  categoryId: string;
  brandId: string;
  modelNumber?: string | null;
  nameEn: string;
  nameAr: string;
  shortDescriptionEn?: string | null;
  shortDescriptionAr?: string | null;
  descriptionEn?: string | null;
  descriptionAr?: string | null;
  status: ProductStatus;
  featured: boolean;
  gallery: AdminProductMediaInput[];
  variants: AdminProductVariantInput[];
  specs: Record<string, unknown>;
  keyFeatures?: ProductKeyFeatureGroup[];
  warranty: AdminProductWarrantyInput | null;
  version?: number | null;
}

export interface AdminReview {
  id: string;
  productId: string;
  userId: string;
  authorName: string;
  rating: number;
  title: string;
  comment: string;
  verifiedPurchase: boolean;
  status: ReviewStatus;
  createdAt: string;
  updatedAt: string;
}

export type SearchSortOption =
  | "relevance"
  | "featured"
  | "price_asc"
  | "price_desc"
  | "rating_desc"
  | "newest";

export interface FacetOption {
  value: string;
  label: string;
  count: number;
  selected: boolean;
  level: number | null;
}

export interface PriceRangeFacet {
  min: number | null;
  max: number | null;
  selectedMin: number | null;
  selectedMax: number | null;
}

export interface SpecFacet {
  key: string;
  label: string;
  group: string;
  dataType: SpecFieldType;
  unit: string | null;
  options: FacetOption[];
  minValue: number | null;
  maxValue: number | null;
  selectedValues: string[];
  selectedMin: number | null;
  selectedMax: number | null;
}

export interface SearchResolvedCategory {
  slug: string;
  name: string;
  parentSlug: string | null;
  specTemplateName: string | null;
  inheritedFromCategorySlug: string | null;
  hasMixedChildTemplates: boolean;
}

export interface SearchFacets {
  categories: FacetOption[];
  brands: FacetOption[];
  priceRange: PriceRangeFacet;
  inStockCount: number;
  discountedCount: number;
  specs: SpecFacet[];
}

export interface SearchResponse {
  items: ProductCard[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
  query: string;
  sort: string;
  searchTimeMs: number;
  fallbackUsed: boolean;
  resolvedCategory: SearchResolvedCategory | null;
  facets: SearchFacets;
}

export interface SearchProductSuggestion {
  id: string;
  slug: string;
  name: string;
  brandName: string;
  categoryName: string;
  primaryImageUrl: string | null;
  minPrice: number;
  discountPercent: number | null;
  inStock: boolean;
}

export interface SearchCategorySuggestion {
  slug: string;
  name: string;
  productCount: number;
}

export interface SearchBrandSuggestion {
  slug: string;
  name: string;
  productCount: number;
}

export interface SearchSuggestResponse {
  query: string;
  products: SearchProductSuggestion[];
  categories: SearchCategorySuggestion[];
  brands: SearchBrandSuggestion[];
  fallbackUsed: boolean;
}

export interface SearchProductsParams {
  q?: string;
  category?: string;
  brands?: string[];
  minPrice?: number | null;
  maxPrice?: number | null;
  inStock?: boolean;
  discounted?: boolean;
  minRating?: number | null;
  specValues?: Record<string, string[]>;
  specMin?: Record<string, number>;
  specMax?: Record<string, number>;
  sort?: SearchSortOption | string;
  locale: string;
  page?: number;
  size?: number;
}

export interface AdminSearchStatus {
  enabled: boolean;
  healthy: boolean;
  aliasName: string;
  activeCollection: string | null;
  indexedDocuments: number;
  mongoPublishedVisibleCount: number;
  inSync: boolean;
  reindexInProgress: boolean;
  lastReindexedAt: string | null;
  lastReindexDurationMs: number | null;
  synonymCount: number;
}

export interface AdminSearchReindexResult {
  collectionName: string;
  indexedDocuments: number;
  failedDocuments: number;
  synonymsSeeded: number;
  durationMs: number;
  completedAt: string;
}

export interface ComparedProduct {
  id: string;
  slug: string;
  name: string;
  brandName: string;
  categoryName: string;
  categorySlug: string;
  specTemplateId: string | null;
  modelNumber: string | null;
  primaryImageUrl: string | null;
  minPrice: number;
  maxPrice: number;
  compareAtPrice: number | null;
  discountPercent: number | null;
  inStock: boolean;
  averageRating: number;
  reviewCount: number;
  warrantySummary: string | null;
  variantOptionsSummary: Record<string, string[]>;
}

export interface ComparisonSpecValue {
  display: string;
  raw: unknown;
  missing: boolean;
}

export interface ComparisonSpecRow {
  key: string;
  label: string;
  unit: string | null;
  dataType: string;
  hasDifference: boolean;
  values: ComparisonSpecValue[];
}

export interface ComparisonSpecGroup {
  groupLabel: string;
  rows: ComparisonSpecRow[];
}

export interface ProductComparisonResponse {
  products: ComparedProduct[];
  specGroups: ComparisonSpecGroup[];
  categoryMismatchWarning: boolean;
  droppedSlugs: string[];
  resolvedRedirects: Record<string, string>;
}

export type FulfillmentType = "HOME_DELIVERY" | "STORE_PICKUP";
export type PaymentMethod = "COD" | "CARD" | "INSTALLMENT";
export type PaymentStatus =
  | "PENDING"
  | "PAID"
  | "FAILED"
  | "EXPIRED"
  | "REFUND_REQUIRED"
  | "REFUNDED";
export type OrderStatus =
  | "AWAITING_PAYMENT"
  | "PENDING_CONFIRMATION"
  | "CONFIRMED"
  | "PROCESSING"
  | "SHIPPED"
  | "DELIVERED"
  | "CANCELLED"
  | "PAYMENT_EXPIRED"
  | "PAID_OUT_OF_STOCK";

export interface CartItemDto {
  productId: string;
  productSlug: string;
  sku: string;
  title: string;
  variantLabel: string | null;
  imageUrl: string | null;
  brandName: string;
  brandSlug: string;
  categorySlug: string;
  unitPrice: number;
  compareAtPrice: number | null;
  quantity: number;
  availableQty: number;
  lineTotal: number;
  inStock: boolean;
  available: boolean;
  heavyAppliance: boolean;
  sellerName?: string | null;
  fulfilledByZyntro?: boolean;
}

export interface CartWarningDto {
  code: string;
  sku: string | null;
  message: string;
}

export interface CartPayload {
  items: CartItemDto[];
  itemCount: number;
  totalQuantity: number;
  subtotal: number;
  couponCode: string | null;
  couponDescription: string | null;
  discountTotal: number;
  fulfillmentType: FulfillmentType;
  shippingFee: number;
  freeShipping: boolean;
  amountForFreeShipping: number | null;
  grandTotal: number;
  hasHeavyAppliance: boolean;
  deliveryAvailable: boolean;
  deliveryUnavailableReason: string | null;
  estimatedDeliveryText: string | null;
  warnings: CartWarningDto[];
}

export interface WishlistItemDto {
  id: string;
  productId: string;
  productSlug: string;
  sku: string;
  title: string;
  brandName: string;
  imageUrl: string | null;
  price: number;
  compareAtPrice: number | null;
  availableQty: number;
  inStock: boolean;
  addedAt: string;
}

export interface UserAddressRequest {
  label: string;
  recipientName: string;
  phone: string;
  governorate: string;
  governorateCode?: string | null;
  zoneId?: string | null;
  city: string;
  area?: string | null;
  streetAddress: string;
  buildingFloorApt?: string | null;
  isDefault?: boolean;
}

export interface OrderItemDto {
  id: string;
  productId: string;
  productSlug: string;
  sku: string;
  title: string;
  variantLabel: string | null;
  imageUrl: string | null;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
  heavyAppliance: boolean;
  sellerName?: string | null;
  fulfilledByZyntro?: boolean;
}

export interface OrderStatusHistoryDto {
  fromStatus: OrderStatus | null;
  toStatus: OrderStatus;
  note: string | null;
  changedByRole: string | null;
  createdAt: string;
}

export interface OrderSummaryDto {
  id: string;
  orderNumber: string;
  status: OrderStatus;
  fulfillmentType: FulfillmentType;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  grandTotal: number;
  currency: string;
  itemCount: number;
  firstItemTitle: string;
  firstItemImage: string | null;
  placedAt: string;
}

export interface OrderDetailDto {
  id: string;
  orderNumber: string;
  userId: string;
  status: OrderStatus;
  fulfillmentType: FulfillmentType;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  subtotal: number;
  discountTotal: number;
  shippingFee: number;
  grandTotal: number;
  currency: string;
  couponCode: string | null;
  hasHeavyAppliance: boolean;
  estimatedDeliveryText: string | null;
  recipientName: string | null;
  recipientPhone: string | null;
  shippingGovernorateCode: string | null;
  shippingGovernorate: string | null;
  shippingZoneId: string | null;
  shippingCity: string | null;
  shippingArea: string | null;
  shippingStreetAddress: string | null;
  shippingBuildingApt: string | null;
  pickupBranchId: string | null;
  pickupBranchCode: string | null;
  pickupBranchName: string | null;
  pickupBranchAddress: string | null;
  notes: string | null;
  cancellationReason: string | null;
  placedAt: string;
  deliveredAt: string | null;
  cancelledAt: string | null;
  cancellable: boolean;
  reservationExpiresAt?: string | null;
  paidAt?: string | null;
  paymentProvider?: string | null;
  installmentPlan?: OrderInstallmentSnapshotDto | null;
  activePaymentSession?: ActivePaymentSessionDto | null;
  items: OrderItemDto[];
  history: OrderStatusHistoryDto[];
}

export interface InstallmentPlanDto {
  planCode: string;
  providerCode: string;
  providerName: string;
  providerType: "BANK" | "BNPL";
  tenureMonths: number;
  zeroInterest: boolean;
  featured: boolean;
  annualInterestRate: number;
  adminFeePct: number;
  downPaymentPct: number;
  downPayment: number;
  financedPrincipal: number;
  adminFee: number;
  interestTotal: number;
  monthlyAmount: number;
  totalPayable: number;
  minAmount: number;
  maxAmount: number;
}

export interface InstallmentCalculationResponseDto {
  principalAmount: number;
  currency: string;
  eligible: boolean;
  lowestMonthlyAmount: number | null;
  lowestZeroInterestMonthlyAmount: number | null;
  maxZeroInterestMonths: number | null;
  availableTenures: number[];
  plans: InstallmentPlanDto[];
}

export interface ProductSellerOfferDto {
  id: string;
  offerSku: string;
  baseSku: string;
  sellerCode: string;
  sellerName: string;
  sellerRating: number;
  sellerReviewCount: number;
  price: number;
  availableQty: number;
  inStock: boolean;
  warrantyMonths: number;
  fulfilledByZyntro: boolean;
}

export interface ProductSellerOffersResponseDto {
  productId: string;
  productSlug: string;
  baseSku: string;
  currency: string;
  offerCount: number;
  lowestOfferPrice: number | null;
  offers: ProductSellerOfferDto[];
}

export interface OrderInstallmentSnapshotDto {
  planCode: string;
  providerCode: string;
  providerName: string;
  providerType: "BANK" | "BNPL";
  tenureMonths: number;
  annualInterestRate: number;
  downPayment: number;
  adminFee: number;
  interestTotal: number;
  monthlyAmount: number;
  totalPayable: number;
}

export interface ActivePaymentSessionDto {
  transactionId: string;
  provider: string;
  sessionId: string;
  checkoutUrl: string;
  amount: number;
  currency: string;
  status: string;
  expiresAt: string;
}

export interface OrderPaymentStatusDto {
  orderId: string;
  orderNumber: string;
  orderStatus: OrderStatus;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  paymentProvider: string | null;
  grandTotal: number;
  currency: string;
  reservationExpiresAt: string | null;
  paidAt: string | null;
  canRetryPayment: boolean;
  latestFailureMessage: string | null;
  installmentPlan: OrderInstallmentSnapshotDto | null;
}

export interface SandboxSessionDetailDto {
  sessionId: string;
  orderId: string;
  orderNumber: string;
  paymentMethod: PaymentMethod;
  installmentProviderName: string | null;
  tenureMonths: number | null;
  monthlyAmount: number | null;
  amount: number;
  currency: string;
  status: string;
  expiresAt: string;
  returnUrl: string;
}

export interface SandboxCompleteResponseDto {
  sessionId: string;
  orderId: string;
  transactionStatus: string;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  returnUrl: string;
}

export interface CheckoutPayload {
  fulfillmentType: FulfillmentType;
  addressId?: string | null;
  pickupBranchId?: string | null;
  paymentMethod: PaymentMethod;
  installmentPlanCode?: string | null;
  couponCode?: string | null;
  expectedGrandTotal: number;
  notes?: string | null;
  clientPlatform?: "WEB" | "MOBILE";
}

export interface UserAddress {
  id: string;
  label: string;
  recipientName: string;
  phone: string;
  governorate: string;
  governorateCode?: string | null;
  zoneId?: string | null;
  city: string;
  area?: string | null;
  streetAddress: string;
  buildingFloorApt?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  isDefault: boolean;
}

export interface DeliveryBranch {
  id: string;
  code: string;
  governorateCode: string;
  governorateName: string;
  region: string;
  zoneId: string;
  address: string;
  name: string;
  phone: string;
  workingHours: string;
  latitude: number;
  longitude: number;
  heavyPickupEnabled: boolean;
  sortOrder: number;
}

export interface DeliveryZone {
  id: string;
  governorateId: string;
  governorateCode: string;
  governorateName: string;
  code: string;
  name: string;
  baseShippingFee: number;
  heavyApplianceSurcharge: number;
  freeShippingThreshold: number | null;
  minEtaDays: number;
  maxEtaDays: number;
  heavyExtraDays: number;
  codSupported: boolean;
  homeDeliverySupported: boolean;
  heavyDeliverySupported: boolean;
  centerLat: number;
  centerLng: number;
}

export interface GovernorateWithZones {
  id: string;
  code: string;
  name: string;
  region: string;
  zones: DeliveryZone[];
}

export interface DeliveryZonesResponse {
  defaultZoneId: string | null;
  defaultGovernorateCode: string | null;
  governorates: GovernorateWithZones[];
}

export interface NearestZoneResult {
  inServiceArea: boolean;
  distanceKm: number | null;
  zone: DeliveryZone | null;
}

export interface ReturnFaq {
  question: string;
  answer: string;
}

export interface ReturnPolicy {
  standardReturnDays: number;
  defectiveExchangeDays: number;
  headline: string;
  summary: string;
  heavyApplianceNote: string | null;
  faqs: ReturnFaq[];
}

export interface DeliveryEstimate {
  zone: DeliveryZone;
  productSlug: string;
  sku: string;
  quantity: number;
  itemSubtotal: number;
  inStock: boolean;
  heavyAppliance: boolean;
  deliveryAvailable: boolean;
  unavailableReason: string | null;
  shippingFee: number | null;
  baseShippingFee: number;
  heavyApplianceSurcharge: number;
  freeShipping: boolean;
  freeShippingThreshold: number | null;
  amountForFreeShipping: number | null;
  codSupported: boolean;
  earliestDeliveryDate: string | null;
  latestDeliveryDate: string | null;
  estimatedWindowText: string | null;
  cutoffTimeCairo: string;
  ordersBeforeCutoff: boolean;
  handlingNote: string | null;
  returnPolicy: ReturnPolicy;
}

export type PickupStatus = "READY_IN_2_HOURS" | "AVAILABLE_IN_2_DAYS" | "OUT_OF_STOCK";

export interface PickupStore {
  id: string;
  code: string;
  name: string;
  governorateCode: string;
  governorateName: string;
  zoneId: string | null;
  address: string;
  phone: string;
  workingHours: string;
  latitude: number;
  longitude: number;
  distanceKm: number | null;
  pickupStatus: PickupStatus;
  pickupLabel: string;
  pickupFee: number;
  heavyPickupSupported: boolean;
}

export interface PickupStoresResponse {
  productSlug: string;
  sku: string;
  heavyAppliance: boolean;
  readyStoreCount: number;
  totalStoreCount: number;
  stores: PickupStore[];
}

export const IS_DEMO_MODE = (process.env.NEXT_PUBLIC_DEMO_MODE ?? "").trim() === "true";
const API_BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
if (
  !IS_DEMO_MODE &&
  typeof window !== "undefined" &&
  process.env.NODE_ENV === "production" &&
  (!process.env.NEXT_PUBLIC_API_URL ||
    (!API_BASE.startsWith("https://") && !API_BASE.startsWith("http://localhost")))
) {
  console.error(
    "[Zyntro API] NEXT_PUBLIC_API_URL is missing or non-HTTPS in production build."
  );
}

export class ApiClientError extends Error {
  status: number;
  errorCode: string;

  constructor(status: number, errorCode: string, message: string) {
    super(message);
    this.status = status;
    this.errorCode = errorCode;
  }
}

export function extractErrorMessage(err: unknown, fallback = "Action failed."): string {
  return err instanceof Error && err.message ? err.message : fallback;
}

let refreshInFlight: Promise<AuthPayload | null> | null = null;
const SKIP_REFRESH_PREFIXES = [
  "/api/v1/auth/login",
  "/api/v1/auth/register",
  "/api/v1/auth/refresh",
  "/api/v1/auth/logout",
  "/api/v1/auth/email/",
  "/api/v1/auth/password/",
  "/api/v1/auth/otp/",
  "/api/v1/auth/oauth/",
];

async function tryRefreshSession(): Promise<AuthPayload | null> {
  if (refreshInFlight) return refreshInFlight;
  refreshInFlight = (async () => {
    try {
      const response = await fetch(`${API_BASE}/api/v1/auth/refresh`, {
        method: "POST",
        credentials: "include",
        headers: {
          "X-Requested-With": "XMLHttpRequest",
          "X-Auth-Mode": "cookie",
        },
      });
      if (!response.ok) return null;
      const payload = (await response.json().catch(() => null)) as ApiEnvelope<AuthPayload> | null;
      return payload?.success && payload.data ? payload.data : null;
    } catch {
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

const homepageCache = new Map<string, { expiresAt: number; promise: Promise<ApiEnvelope<HomepageData>> }>();

export async function request<T>(
  path: string,
  options: RequestInit & { token?: string; authModeCookie?: boolean; skipAuthRetry?: boolean } = {},
  _retried = false
): Promise<ApiEnvelope<T>> {
  if (IS_DEMO_MODE) {
    const { handleDemoRequest } = await import("./demoApi");
    return handleDemoRequest<T>(path, options);
  }
  const { token, authModeCookie, skipAuthRetry, headers, ...rest } = options;
  const method = (rest.method ?? "GET").toUpperCase();
  const isMutating = method !== "GET" && method !== "HEAD" && method !== "OPTIONS";
  const signal =
    rest.signal ??
    (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function"
      ? AbortSignal.timeout(10000)
      : undefined);
  const isFormData = typeof FormData !== "undefined" && rest.body instanceof FormData;
  const response = await fetch(`${API_BASE}${path}`, {
    ...rest,
    signal,
    credentials: "include",
    headers: {
      ...(rest.body && !isFormData ? { "Content-Type": "application/json" } : {}),
      ...(isMutating ? { "X-Requested-With": "XMLHttpRequest" } : {}),
      ...(authModeCookie ? { "X-Auth-Mode": "cookie" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(headers ?? {}),
    },
  });

  if (
    response.status === 401 &&
    !_retried &&
    !skipAuthRetry &&
    !SKIP_REFRESH_PREFIXES.some((prefix) => path.startsWith(prefix))
  ) {
    const refreshed = await tryRefreshSession();
    if (refreshed) {
      return request<T>(
        path,
        {
          ...options,
          token: token ? refreshed.accessToken : undefined,
        },
        true
      );
    }
  }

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

  deleteAccount: (token?: string) =>
    request<void>("/api/v1/users/me", { method: "DELETE", token }),

  getOAuthProviders: () => request<OAuthProviders>("/api/v1/auth/oauth/providers"),

  oauthExchange: (body: {
    provider: "GOOGLE" | "APPLE";
    idToken: string;
    nonce?: string;
    fullName?: string;
  }) =>
    request<AuthPayload>("/api/v1/auth/oauth/exchange", {
      method: "POST",
      authModeCookie: true,
      body: JSON.stringify(body),
    }),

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

  getHomepage: (locale: string) => {
    const cached = homepageCache.get(locale);
    if (cached && cached.expiresAt > Date.now()) {
      return cached.promise;
    }
    const promise = request<HomepageData>(
      `/api/v1/homepage?locale=${encodeURIComponent(locale)}`
    ).catch((err) => {
      homepageCache.delete(locale);
      throw err;
    });
    homepageCache.set(locale, { expiresAt: Date.now() + 5000, promise });
    return promise;
  },

  getMegaMenu: (locale: string) =>
    request<MegaMenuNode[]>(`/api/v1/mega-menu?locale=${encodeURIComponent(locale)}`),

  getCatalogCategoryTree: (locale: string) =>
    request<CatalogCategoryNode[]>(
      `/api/v1/catalog/categories/tree?locale=${encodeURIComponent(locale)}`
    ),

  getCatalogCategoryDetail: (slug: string, locale: string) =>
    request<CatalogCategoryDetail>(
      `/api/v1/catalog/categories/${encodeURIComponent(slug)}?locale=${encodeURIComponent(locale)}`
    ),

  getCatalogBrands: (
    category: string | undefined,
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const query = category && category !== "all"
      ? `category=${encodeURIComponent(category)}&locale=${encodeURIComponent(locale)}`
      : `locale=${encodeURIComponent(locale)}`;
    return request<CatalogBrand[]>(`/api/v1/catalog/brands?${query}`, {
      signal: options?.signal,
    });
  },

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

  listProducts: (params: {
    category?: string;
    brand?: string;
    featured?: boolean;
    discounted?: boolean;
    sort?: string;
    locale: string;
    page?: number;
    size?: number;
  }) => {
    const qs = new URLSearchParams();
    if (params.category && params.category !== "all") qs.set("category", params.category);
    if (params.brand) qs.set("brand", params.brand);
    if (params.featured !== undefined) qs.set("featured", String(params.featured));
    if (params.discounted !== undefined) qs.set("discounted", String(params.discounted));
    if (params.sort) qs.set("sort", params.sort);
    qs.set("locale", params.locale);
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 12));
    return request<PagedResponse<ProductCard>>(`/api/v1/products?${qs.toString()}`);
  },

  getProductDetail: (slug: string, locale: string) =>
    request<ProductDetail>(
      `/api/v1/products/${encodeURIComponent(slug)}?locale=${encodeURIComponent(locale)}`
    ),

  listProductReviews: (
    slug: string,
    params: {
      verifiedOnly?: boolean;
      rating?: number | null;
      sort?: string;
      locale: string;
      page?: number;
      size?: number;
    }
  ) => {
    const qs = new URLSearchParams();
    if (params.verifiedOnly) qs.set("verifiedOnly", "true");
    if (params.rating) qs.set("rating", String(params.rating));
    if (params.sort) qs.set("sort", params.sort);
    qs.set("locale", params.locale);
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 10));
    return request<ProductReviewsPage>(
      `/api/v1/products/${encodeURIComponent(slug)}/reviews?${qs.toString()}`
    );
  },

  createProductReview: (slug: string, body: { rating: number; title: string; comment: string }) =>
    request<ProductReview>(`/api/v1/products/${encodeURIComponent(slug)}/reviews`, {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateOwnProductReview: (slug: string, body: { rating: number; title: string; comment: string }) =>
    request<ProductReview>(`/api/v1/products/${encodeURIComponent(slug)}/reviews/me`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  deleteOwnProductReview: (slug: string) =>
    request<void>(`/api/v1/products/${encodeURIComponent(slug)}/reviews/me`, {
      method: "DELETE",
    }),

  adminPresignMediaUpload: (body: { filename: string; contentType: string; fileSizeBytes: number }) =>
    request<PresignUploadResponse>("/api/v1/admin/media/presign", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  adminUploadMedia: (file: File, options?: { signal?: AbortSignal }) => {
    const formData = new FormData();
    formData.append("file", file);
    const signal =
      options?.signal ??
      (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function"
        ? AbortSignal.timeout(30000)
        : undefined);
    return request<MediaUploadResponse>("/api/v1/admin/media/upload", {
      method: "POST",
      body: formData,
      signal,
    });
  },

  adminListProducts: (params: {
    status?: ProductStatus;
    categoryId?: string;
    brandId?: string;
    query?: string;
    page?: number;
    size?: number;
  }) => {
    const qs = new URLSearchParams();
    if (params.status) qs.set("status", params.status);
    if (params.categoryId) qs.set("categoryId", params.categoryId);
    if (params.brandId) qs.set("brandId", params.brandId);
    if (params.query) qs.set("query", params.query);
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    return request<PagedResponse<AdminProductSummary>>(`/api/v1/admin/products?${qs.toString()}`);
  },

  adminGetProduct: (id: string) =>
    request<AdminProduct>(`/api/v1/admin/products/${encodeURIComponent(id)}`),

  adminCreateProduct: (body: AdminProductRequest) =>
    request<AdminProduct>("/api/v1/admin/products", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  adminUpdateProduct: (id: string, body: AdminProductRequest) =>
    request<AdminProduct>(`/api/v1/admin/products/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  adminUpdateProductStatus: (id: string, status: ProductStatus, version?: number | null) =>
    request<AdminProduct>(`/api/v1/admin/products/${encodeURIComponent(id)}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status, version: version ?? null }),
    }),

  adminDeleteProduct: (id: string) =>
    request<void>(`/api/v1/admin/products/${encodeURIComponent(id)}`, { method: "DELETE" }),

  adminListReviews: (params: {
    productId?: string;
    status?: ReviewStatus;
    verifiedPurchase?: boolean;
    page?: number;
    size?: number;
  }) => {
    const qs = new URLSearchParams();
    if (params.productId) qs.set("productId", params.productId);
    if (params.status) qs.set("status", params.status);
    if (params.verifiedPurchase !== undefined) {
      qs.set("verifiedPurchase", String(params.verifiedPurchase));
    }
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 20));
    return request<PagedResponse<AdminReview>>(`/api/v1/admin/reviews?${qs.toString()}`);
  },

  adminToggleReviewVerify: (id: string, verifiedPurchase: boolean) =>
    request<AdminReview>(`/api/v1/admin/reviews/${encodeURIComponent(id)}/verify`, {
      method: "PATCH",
      body: JSON.stringify({ verifiedPurchase }),
    }),

  adminModerateReview: (id: string, status: ReviewStatus) =>
    request<AdminReview>(`/api/v1/admin/reviews/${encodeURIComponent(id)}/moderation`, {
      method: "PATCH",
      body: JSON.stringify({ status }),
    }),

  searchProducts: (params: SearchProductsParams, options?: { signal?: AbortSignal }) => {
    const qs = appendSearchFilterParams(new URLSearchParams(), params, "category");
    if (params.sort) qs.set("sort", params.sort);
    qs.set("locale", params.locale);
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 12));
    return request<SearchResponse>(`/api/v1/search?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  searchSuggest: (
    params: { q: string; locale: string; limit?: number },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    qs.set("q", params.q.trim().slice(0, 100));
    qs.set("locale", params.locale);
    qs.set("limit", String(params.limit ?? 6));
    return request<SearchSuggestResponse>(`/api/v1/search/suggest?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  adminGetSearchStatus: (options?: { signal?: AbortSignal }) =>
    request<AdminSearchStatus>("/api/v1/admin/search/status", {
      signal: options?.signal,
    }),

  adminReindexSearch: () =>
    request<AdminSearchReindexResult>("/api/v1/admin/search/reindex", {
      method: "POST",
      signal:
        typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function"
          ? AbortSignal.timeout(60000)
          : undefined,
    }),

  compareProducts: (
    slugs: string[],
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    qs.set("slugs", slugs.join(","));
    qs.set("locale", locale);
    return request<ProductComparisonResponse>(`/api/v1/products/compare?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  listAddresses: (options?: { signal?: AbortSignal }) =>
    request<UserAddress[]>("/api/v1/users/me/addresses", {
      signal: options?.signal,
    }),

  createAddress: (body: UserAddressRequest) =>
    request<UserAddress>("/api/v1/users/me/addresses", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateAddress: (id: string, body: UserAddressRequest) =>
    request<UserAddress>(`/api/v1/users/me/addresses/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  deleteAddress: (id: string) =>
    request<null>(`/api/v1/users/me/addresses/${encodeURIComponent(id)}`, {
      method: "DELETE",
    }),

  setDefaultAddress: (id: string) =>
    request<UserAddress>(`/api/v1/users/me/addresses/${encodeURIComponent(id)}/default`, {
      method: "PATCH",
    }),

  getCart: (
    params: {
      locale: string;
      zoneId?: string | null;
      pickupBranchId?: string | null;
      fulfillmentType?: FulfillmentType;
    },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams({ locale: params.locale });
    if (params.zoneId) qs.set("zoneId", params.zoneId);
    if (params.pickupBranchId) qs.set("pickupBranchId", params.pickupBranchId);
    if (params.fulfillmentType) qs.set("fulfillmentType", params.fulfillmentType);
    return request<CartPayload>(`/api/v1/cart?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  addCartItem: (sku: string, quantity: number, locale: string, zoneId?: string | null) => {
    const qs = new URLSearchParams({ locale });
    if (zoneId) qs.set("zoneId", zoneId);
    return request<CartPayload>(`/api/v1/cart/items?${qs.toString()}`, {
      method: "POST",
      body: JSON.stringify({ sku, quantity }),
    });
  },

  updateCartItem: (sku: string, quantity: number, locale: string, zoneId?: string | null) => {
    const qs = new URLSearchParams({ locale });
    if (zoneId) qs.set("zoneId", zoneId);
    return request<CartPayload>(
      `/api/v1/cart/items/${encodeURIComponent(sku)}?${qs.toString()}`,
      {
        method: "PATCH",
        body: JSON.stringify({ quantity }),
      }
    );
  },

  removeCartItem: (sku: string, locale: string, zoneId?: string | null) => {
    const qs = new URLSearchParams({ locale });
    if (zoneId) qs.set("zoneId", zoneId);
    return request<CartPayload>(
      `/api/v1/cart/items/${encodeURIComponent(sku)}?${qs.toString()}`,
      {
        method: "DELETE",
      }
    );
  },

  clearCart: (locale: string) =>
    request<CartPayload>(`/api/v1/cart?locale=${encodeURIComponent(locale)}`, {
      method: "DELETE",
    }),

  applyCartCoupon: (code: string, locale: string, zoneId?: string | null) => {
    const qs = new URLSearchParams({ locale });
    if (zoneId) qs.set("zoneId", zoneId);
    return request<CartPayload>(`/api/v1/cart/coupon?${qs.toString()}`, {
      method: "POST",
      body: JSON.stringify({ code }),
    });
  },

  removeCartCoupon: (locale: string, zoneId?: string | null) => {
    const qs = new URLSearchParams({ locale });
    if (zoneId) qs.set("zoneId", zoneId);
    return request<CartPayload>(`/api/v1/cart/coupon?${qs.toString()}`, {
      method: "DELETE",
    });
  },

  mergeGuestCart: (locale: string) =>
    request<CartPayload>(`/api/v1/cart/merge?locale=${encodeURIComponent(locale)}`, {
      method: "POST",
    }),

  listWishlist: (locale: string, options?: { signal?: AbortSignal }) =>
    request<WishlistItemDto[]>(`/api/v1/wishlist?locale=${encodeURIComponent(locale)}`, {
      signal: options?.signal,
    }),

  addWishlistItem: (productId: string, sku: string | null | undefined, locale: string) =>
    request<WishlistItemDto>(
      `/api/v1/wishlist/${encodeURIComponent(productId)}?locale=${encodeURIComponent(locale)}`,
      {
        method: "POST",
        body: JSON.stringify({ sku: sku ?? null }),
      }
    ),

  removeWishlistItem: (productId: string) =>
    request<null>(`/api/v1/wishlist/${encodeURIComponent(productId)}`, {
      method: "DELETE",
    }),

  moveWishlistToCart: (productId: string, locale: string) =>
    request<CartPayload>(
      `/api/v1/wishlist/${encodeURIComponent(productId)}/move-to-cart?locale=${encodeURIComponent(locale)}`,
      {
        method: "POST",
      }
    ),

  checkoutOrder: (payload: CheckoutPayload, idempotencyKey: string, locale: string) =>
    request<OrderDetailDto>(`/api/v1/orders/checkout?locale=${encodeURIComponent(locale)}`, {
      method: "POST",
      headers: { "Idempotency-Key": idempotencyKey },
      body: JSON.stringify(payload),
    }),

  listMyOrders: (page: number, size: number, locale: string, options?: { signal?: AbortSignal }) =>
    request<PagedResponse<OrderSummaryDto>>(
      `/api/v1/orders?page=${page}&size=${size}&locale=${encodeURIComponent(locale)}`,
      { signal: options?.signal }
    ),

  getMyOrder: (id: string, locale: string, options?: { signal?: AbortSignal }) =>
    request<OrderDetailDto>(
      `/api/v1/orders/${encodeURIComponent(id)}?locale=${encodeURIComponent(locale)}`,
      { signal: options?.signal }
    ),

  cancelMyOrder: (id: string, reason: string | undefined, locale: string) =>
    request<OrderDetailDto>(
      `/api/v1/orders/${encodeURIComponent(id)}/cancel?locale=${encodeURIComponent(locale)}`,
      {
        method: "POST",
        body: JSON.stringify({ reason: reason ?? null }),
      }
    ),

  getDeliveryBranches: (locale: string, options?: { signal?: AbortSignal }) => {
    const qs = new URLSearchParams({ locale });
    return request<DeliveryBranch[]>(`/api/v1/delivery/branches?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  getDeliveryZones: (locale: string, options?: { signal?: AbortSignal }) => {
    const qs = new URLSearchParams({ locale });
    return request<DeliveryZonesResponse>(`/api/v1/delivery/zones?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  getNearestDeliveryZone: (
    lat: number,
    lng: number,
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams({
      lat: String(lat),
      lng: String(lng),
      locale,
    });
    return request<NearestZoneResult>(`/api/v1/delivery/zones/nearest?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  getDeliveryEstimate: (
    params: {
      zoneId: string;
      productSlug: string;
      sku?: string | null;
      quantity?: number;
      locale: string;
    },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    qs.set("zoneId", params.zoneId);
    qs.set("productSlug", params.productSlug);
    if (params.sku) qs.set("sku", params.sku);
    qs.set("quantity", String(params.quantity ?? 1));
    qs.set("locale", params.locale);
    return request<DeliveryEstimate>(`/api/v1/delivery/estimate?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  getPickupStores: (
    params: {
      productSlug: string;
      sku?: string | null;
      governorateCode?: string | null;
      lat?: number | null;
      lng?: number | null;
      locale: string;
    },
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams();
    qs.set("productSlug", params.productSlug);
    if (params.sku) qs.set("sku", params.sku);
    if (params.governorateCode) qs.set("governorateCode", params.governorateCode);
    if (params.lat != null && params.lng != null) {
      qs.set("lat", String(params.lat));
      qs.set("lng", String(params.lng));
    }
    qs.set("locale", params.locale);
    return request<PickupStoresResponse>(`/api/v1/delivery/pickup-stores?${qs.toString()}`, {
      signal: options?.signal,
    });
  },

  getProductInstallments: (
    slug: string,
    sku: string | null | undefined,
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams({ locale });
    if (sku) qs.set("sku", sku);
    return request<InstallmentCalculationResponseDto>(
      `/api/v1/products/${encodeURIComponent(slug)}/installments?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  calculateInstallments: (
    amount: number,
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams({ amount: amount.toFixed(2), locale });
    return request<InstallmentCalculationResponseDto>(
      `/api/v1/payments/installments/calculate?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  getProductOffers: (
    slug: string,
    sku: string | null | undefined,
    locale: string,
    options?: { signal?: AbortSignal }
  ) => {
    const qs = new URLSearchParams({ locale });
    if (sku) qs.set("sku", sku);
    return request<ProductSellerOffersResponseDto>(
      `/api/v1/products/${encodeURIComponent(slug)}/offers?${qs.toString()}`,
      { signal: options?.signal }
    );
  },

  payOrder: (id: string, locale: string, clientPlatform: "WEB" | "MOBILE" = "WEB") =>
    request<OrderDetailDto>(
      `/api/v1/orders/${encodeURIComponent(id)}/pay?locale=${encodeURIComponent(locale)}`,
      {
        method: "POST",
        body: JSON.stringify({ clientPlatform }),
      }
    ),

  getOrderPaymentStatus: (
    id: string,
    locale: string,
    options?: { signal?: AbortSignal }
  ) =>
    request<OrderPaymentStatusDto>(
      `/api/v1/orders/${encodeURIComponent(id)}/payment-status?locale=${encodeURIComponent(locale)}`,
      { signal: options?.signal }
    ),

  getSandboxSession: (
    sessionId: string,
    locale: string,
    options?: { signal?: AbortSignal }
  ) =>
    request<SandboxSessionDetailDto>(
      `/api/v1/payments/sandbox/sessions/${encodeURIComponent(sessionId)}?locale=${encodeURIComponent(locale)}`,
      { signal: options?.signal }
    ),

  completeSandboxSession: (
    sessionId: string,
    outcome: "SUCCESS" | "FAILED",
    failureReason?: string | null
  ) =>
    request<SandboxCompleteResponseDto>(
      `/api/v1/payments/sandbox/sessions/${encodeURIComponent(sessionId)}/complete`,
      {
        method: "POST",
        body: JSON.stringify({ outcome, failureReason: failureReason ?? null }),
      }
    ),
};
