"use client";

import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import {
  AlertCircle,
  CheckCircle2,
  Cpu,
  HardDrive,
  Heart,
  MapPin,
  PackageCheck,
  Palette,
  Scale,
  ShieldCheck,
  SlidersHorizontal,
  Star,
  Tag,
  Trash2,
  X,
  ZoomIn,
} from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { ProductDetailSkeleton, ReviewsSkeleton } from "@/components/ui/Skeleton";
import { TechIllustration } from "@/components/ui/TechIllustration";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { useWishlist } from "@/context/WishlistContext";
import { useCompare } from "@/context/CompareContext";
import { useDelivery } from "@/context/DeliveryContext";
import { ProductDeliverySection } from "@/components/delivery/ProductDeliverySection";
import { ProductInstallmentStrip } from "@/components/payment/ProductInstallmentStrip";
import { SellerOffersSection } from "@/components/payment/SellerOffersSection";
import { categorySlugToIllustrationKind } from "@/data/catalog";
import {
  extractErrorMessage,
  ProductDetail,
  ProductReview,
  ProductReviewsPage,
  ProductVariant,
  zyntroApi,
} from "@/lib/api";
import { formatDateShort, formatNumber, formatPrice, formatRating } from "@/lib/format";

type PdpSectionId =
  | "overview"
  | "specifications"
  | "key-features"
  | "delivery-options"
  | "reviews";

const PDP_SECTION_IDS: PdpSectionId[] = [
  "overview",
  "specifications",
  "key-features",
  "delivery-options",
  "reviews",
];

function getOptionIcon(optionName: string) {
  const n = optionName.toLowerCase();
  if (n.includes("color") || n.includes("colour") || n.includes("لون")) {
    return Palette;
  }
  if (
    n.includes("ram") ||
    n.includes("memory") ||
    n.includes("processor") ||
    n.includes("cpu") ||
    n.includes("رام") ||
    n.includes("ذاكرة") ||
    n.includes("معالج")
  ) {
    return Cpu;
  }
  if (
    n.includes("storage") ||
    n.includes("capacity") ||
    n.includes("ssd") ||
    n.includes("hdd") ||
    n.includes("rom") ||
    n.includes("سعة") ||
    n.includes("تخزين") ||
    n.includes("مساحة")
  ) {
    return HardDrive;
  }
  return SlidersHorizontal;
}

export default function ProductDetailPage() {
  const params = useParams<{ slug: string }>();
  const rawSlug = params?.slug ?? "";
  const router = useRouter();
  const { locale, t, user } = useApp();
  const { addSkuToCart } = useCart();
  const { isWishlisted, toggleWishlist } = useWishlist();
  const { isInCompare, toggleItem } = useCompare();
  const { selectedLabel, openPicker } = useDelivery();

  const [detail, setDetail] = useState<ProductDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [notFound, setNotFound] = useState(false);

  const [selectedVariantId, setSelectedVariantId] = useState<string | null>(null);
  const [activeImageIdx, setActiveImageIdx] = useState(0);
  const [brokenKeys, setBrokenKeys] = useState<Record<string, boolean>>({});
  const [loadedImgSrc, setLoadedImgSrc] = useState<string | null>(null);
  const mainImgRef = useRef<HTMLImageElement | null>(null);

  const [zoomOpen, setZoomOpen] = useState(false);
  const [activeSection, setActiveSection] = useState<PdpSectionId>("overview");
  const programmaticScrollUntilRef = useRef<number>(0);

  const [reviewsPage, setReviewsPage] = useState<ProductReviewsPage | null>(null);
  const [reviewsLoading, setReviewsLoading] = useState(false);
  const [verifiedOnly, setVerifiedOnly] = useState(false);
  const [ratingFilter, setRatingFilter] = useState<number | null>(null);
  const [reviewSort, setReviewSort] = useState<string>("newest");
  const [reviewPage, setReviewPage] = useState(0);
  const productSeqRef = useRef(0);
  const reviewSeqRef = useRef(0);
  const hydratedMyReviewKeyRef = useRef<string | null>(null);

  const [formRating, setFormRating] = useState<number>(5);
  const [formTitle, setFormTitle] = useState("");
  const [formComment, setFormComment] = useState("");
  const [reviewBusy, setReviewBusy] = useState(false);
  const [reviewError, setReviewError] = useState<string | null>(null);
  const [reviewNotice, setReviewNotice] = useState<string | null>(null);

  useEffect(() => {
    setBrokenKeys({});
    setReviewsPage(null);
    setReviewPage(0);
    setReviewError(null);
    setReviewNotice(null);
    hydratedMyReviewKeyRef.current = null;
  }, [rawSlug]);

  const loadProduct = useCallback(async (opts?: { silent?: boolean }) => {
    if (!rawSlug) return;
    const reqSeq = ++productSeqRef.current;
    const silent = opts?.silent ?? false;
    if (!silent) {
      setLoading(true);
      setNotFound(false);
    }
    try {
      const res = await zyntroApi.getProductDetail(rawSlug, locale);
      if (reqSeq !== productSeqRef.current) return;
      const d = res.data ?? null;
      if (!d) {
        if (!silent) setNotFound(true);
        return;
      }
      if (!silent && d.canonicalSlug && d.canonicalSlug !== rawSlug) {
        router.replace(`/products/${encodeURIComponent(d.canonicalSlug)}`);
      }
      setDetail(d);
      if (!silent) {
        setSelectedVariantId(d.defaultSelectedVariantId ?? d.variants[0]?.id ?? null);
        setActiveImageIdx(0);
      }
    } catch {
      if (reqSeq !== productSeqRef.current) return;
      if (!silent) setNotFound(true);
    } finally {
      if (!silent && reqSeq === productSeqRef.current) {
        setLoading(false);
      }
    }
  }, [rawSlug, locale, router]);

  const loadReviews = useCallback(async () => {
    const slug = detail?.canonicalSlug ?? rawSlug;
    if (!slug) return;
    const reqSeq = ++reviewSeqRef.current;
    setReviewsLoading(true);
    try {
      const res = await zyntroApi.listProductReviews(slug, {
        verifiedOnly,
        rating: ratingFilter,
        sort: reviewSort,
        locale,
        page: reviewPage,
        size: 12,
      });
      if (reqSeq !== reviewSeqRef.current) return;
      if (res.data) {
        setReviewsPage(res.data);
        const own = res.data.myReview;
        const ownKey = own ? `${slug}:${own.id}:${own.updatedAt}` : null;
        if (own && hydratedMyReviewKeyRef.current !== ownKey) {
          hydratedMyReviewKeyRef.current = ownKey;
          setFormRating(own.rating);
          setFormTitle(own.title);
          setFormComment(own.comment);
        }
      }
    } catch {
      // Keep existing summary when review list fails transiently.
    } finally {
      if (reqSeq === reviewSeqRef.current) {
        setReviewsLoading(false);
      }
    }
  }, [detail?.canonicalSlug, rawSlug, verifiedOnly, ratingFilter, reviewSort, reviewPage, locale]);

  useEffect(() => {
    loadProduct();
  }, [loadProduct]);

  useEffect(() => {
    if (detail) {
      loadReviews();
    }
  }, [detail, loadReviews]);

  useEffect(() => {
    if (!zoomOpen) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setZoomOpen(false);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [zoomOpen]);

  useEffect(() => {
    if (!detail) return;

    const updateActiveFromScroll = () => {
      if (Date.now() < programmaticScrollUntilRef.current) return;
      const scrollBottom = window.innerHeight + window.scrollY;
      const docHeight = document.documentElement.scrollHeight;
      if (docHeight - scrollBottom <= 40) {
        setActiveSection("reviews");
        return;
      }
      const offset = 160;
      let current: PdpSectionId = "overview";
      for (const id of PDP_SECTION_IDS) {
        const el = document.getElementById(id);
        if (el && el.getBoundingClientRect().top <= offset) {
          current = id;
        }
      }
      setActiveSection(current);
    };

    const observer = new IntersectionObserver(
      () => {
        updateActiveFromScroll();
      },
      { rootMargin: "-110px 0px -55% 0px", threshold: [0, 0.2] }
    );

    for (const id of PDP_SECTION_IDS) {
      const el = document.getElementById(id);
      if (el) observer.observe(el);
    }

    let rafId: number | null = null;
    const onScroll = () => {
      if (rafId !== null) return;
      rafId = window.requestAnimationFrame(() => {
        rafId = null;
        updateActiveFromScroll();
      });
    };

    window.addEventListener("scroll", onScroll, { passive: true });
    return () => {
      observer.disconnect();
      window.removeEventListener("scroll", onScroll);
      if (rafId !== null) window.cancelAnimationFrame(rafId);
    };
  }, [detail]);

  const scrollToSection = useCallback((sectionId: PdpSectionId) => {
    setActiveSection(sectionId);
    programmaticScrollUntilRef.current = Date.now() + 700;
    const el = document.getElementById(sectionId);
    if (el) {
      el.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }, []);

  const selectedVariant: ProductVariant | null = useMemo(() => {
    if (!detail || detail.variants.length === 0) return null;
    return (
      detail.variants.find((v) => v.id === selectedVariantId) ??
      detail.variants.find((v) => v.id === detail.defaultSelectedVariantId) ??
      detail.variants[0]
    );
  }, [detail, selectedVariantId]);

  // Group flexible bilingual option pairs (text labels only — no hex swatches).
  const optionGroups = useMemo(() => {
    if (!detail) return [];
    const map = new Map<string, string[]>();
    for (const v of detail.variants) {
      for (const opt of v.options) {
        const list = map.get(opt.name) ?? [];
        if (!list.includes(opt.value)) {
          list.push(opt.value);
        }
        map.set(opt.name, list);
      }
    }
    return Array.from(map.entries()).map(([name, values]) => ({ name, values }));
  }, [detail]);

  const hasStockForOption = useCallback(
    (optionName: string, optionValue: string): boolean => {
      if (!detail || detail.variants.length === 0) return false;
      const otherChoices = (selectedVariant?.options ?? []).filter(
        (o) => o.name !== optionName
      );
      if (otherChoices.length === 0) {
        return detail.variants.some(
          (v) =>
            v.inStock &&
            v.options.some((o) => o.name === optionName && o.value === optionValue)
        );
      }
      return detail.variants.some(
        (v) =>
          v.inStock &&
          v.options.some((o) => o.name === optionName && o.value === optionValue) &&
          otherChoices.every((choice) =>
            v.options.some((o) => o.name === choice.name && o.value === choice.value)
          )
      );
    },
    [detail, selectedVariant]
  );

  const handleSelectOption = (optionName: string, optionValue: string) => {
    if (!detail) return;
    const currentChoices = new Map<string, string>();
    selectedVariant?.options.forEach((o) => currentChoices.set(o.name, o.value));
    currentChoices.set(optionName, optionValue);

    const exact = detail.variants.find((v) =>
      Array.from(currentChoices.entries()).every(([k, val]) =>
        v.options.some((o) => o.name === k && o.value === val)
      )
    );
    const inStockPartial = detail.variants.find(
      (v) =>
        v.inStock &&
        v.options.some((o) => o.name === optionName && o.value === optionValue)
    );
    const partial =
      exact ??
      inStockPartial ??
      detail.variants.find((v) =>
        v.options.some((o) => o.name === optionName && o.value === optionValue)
      );
    if (partial) {
      setSelectedVariantId(partial.id);
      if (partial.imageKeys.length > 0) {
        const idx = detail.gallery.findIndex((g) => g.objectKey === partial.imageKeys[0]);
        if (idx >= 0) setActiveImageIdx(idx);
      }
    }
  };

  const handleAddSelectedToCart = () => {
    if (!detail || !selectedVariant?.inStock) return;
    const label = selectedVariant.label
      ? `${detail.name} — ${selectedVariant.label}`
      : detail.name;
    void addSkuToCart(selectedVariant.sku, 1, `${t.addedToast}: ${label}`);
  };

  const handleSubmitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!detail) return;
    const trimmedTitle = formTitle.trim();
    const trimmedComment = formComment.trim();
    if (!trimmedTitle || !trimmedComment) {
      setReviewError(
        locale === "ar"
          ? "يرجى إدخال عنوان وتعليق للتقييم."
          : "Please enter both a review title and comment."
      );
      return;
    }
    setReviewBusy(true);
    setReviewError(null);
    setReviewNotice(null);
    try {
      const hasOwn = Boolean(reviewsPage?.myReview);
      if (hasOwn) {
        await zyntroApi.updateOwnProductReview(detail.canonicalSlug, {
          rating: formRating,
          title: trimmedTitle,
          comment: trimmedComment,
        });
        setReviewNotice(locale === "ar" ? "تم تحديث تقييمك." : "Your review was updated.");
      } else {
        await zyntroApi.createProductReview(detail.canonicalSlug, {
          rating: formRating,
          title: trimmedTitle,
          comment: trimmedComment,
        });
        setReviewNotice(
          locale === "ar" ? "شكراً لإضافة تقييمك." : "Thank you! Your review was published."
        );
      }
      hydratedMyReviewKeyRef.current = null;
      await Promise.all([loadReviews(), loadProduct({ silent: true })]);
    } catch (err) {
      setReviewError(extractErrorMessage(err, "Failed to save review."));
    } finally {
      setReviewBusy(false);
    }
  };

  const handleDeleteReview = async () => {
    if (!detail) return;
    setReviewBusy(true);
    setReviewError(null);
    setReviewNotice(null);
    try {
      await zyntroApi.deleteOwnProductReview(detail.canonicalSlug);
      hydratedMyReviewKeyRef.current = null;
      setFormRating(5);
      setFormTitle("");
      setFormComment("");
      setReviewNotice(locale === "ar" ? "تم حذف تقييمك." : "Review removed.");
      await Promise.all([loadReviews(), loadProduct({ silent: true })]);
    } catch (err) {
      setReviewError(extractErrorMessage(err, "Failed to remove review."));
    } finally {
      setReviewBusy(false);
    }
  };

  const fallbackKind = categorySlugToIllustrationKind(
    detail?.breadcrumbs[detail.breadcrumbs.length - 1]?.slug ?? rawSlug
  );
  const activeMedia = detail?.gallery[activeImageIdx] ?? detail?.gallery[0] ?? null;

  useEffect(() => {
    const img = mainImgRef.current;
    if (activeMedia?.url && img && img.complete && img.naturalWidth > 0) {
      setLoadedImgSrc(activeMedia.url);
    }
  }, [activeMedia?.url]);

  const ratingSummary = reviewsPage?.summary ?? detail?.ratingSummary;
  const warrantyTypeLabel =
    detail?.warranty?.type === "EXTENDED"
      ? t.warrantyExtended
      : detail?.warranty?.type === "DISTRIBUTOR"
        ? t.warrantyDistributor
        : t.warrantyManufacturer;

  const keyFeatures = useMemo(
    () => (Array.isArray(detail?.keyFeatures) ? detail.keyFeatures : []),
    [detail]
  );

  const allSpecEntries = useMemo(
    () =>
      Array.isArray(detail?.specGroups)
        ? detail.specGroups.flatMap((g) => g.items ?? [])
        : [],
    [detail]
  );

  const sectionTabs: { id: PdpSectionId; label: string }[] = [
    { id: "overview", label: t.overviewTab },
    { id: "specifications", label: t.specificationsTab },
    { id: "key-features", label: t.keyFeaturesTab },
    { id: "delivery-options", label: t.deliveryOptionsTab },
    { id: "reviews", label: t.reviewsTab },
  ];

  const canZoom = Boolean(activeMedia && !brokenKeys[activeMedia.objectKey]);

  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1 mx-auto w-full max-w-[1440px] px-4 py-8 pb-16 sm:px-8 lg:px-12">
        {loading ? (
          <ProductDetailSkeleton />
        ) : notFound || !detail ? (
          <div className="mx-auto max-w-md rounded-[12px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
            <h1 className="text-xl font-medium text-[var(--text-primary)]">{t.noItemsFound}</h1>
            <Link href="/categories">
              <Button>{t.backToCategories}</Button>
            </Link>
          </div>
        ) : (
          <div className="space-y-8">
            {/* Breadcrumbs */}
            <nav className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)]">
              <Link href="/" className="hover:text-[var(--text-primary)] transition-colors">
                {t.navHome}
              </Link>
              <span>/</span>
              <Link href="/categories" className="hover:text-[var(--text-primary)] transition-colors">
                {t.categoriesTitle}
              </Link>
              {detail.breadcrumbs.map((crumb) => (
                <React.Fragment key={crumb.id}>
                  <span>/</span>
                  <Link
                    href={`/categories?dept=${encodeURIComponent(crumb.slug)}`}
                    className="hover:text-[var(--text-primary)] transition-colors"
                  >
                    {crumb.name}
                  </Link>
                </React.Fragment>
              ))}
              <span>/</span>
              <span className="text-[var(--text-primary)] font-medium">{detail.name}</span>
            </nav>

            {/* 2-Column B.TECH Desktop Layout */}
            <div className="grid grid-cols-1 gap-8 lg:grid-cols-[minmax(0,56fr)_minmax(0,44fr)] lg:gap-10">
              {/* Left Sticky Gallery */}
              <div className="lg:sticky lg:top-24 self-start">
                <div className="flex flex-col gap-3 lg:flex-row lg:items-start">
                  {/* Vertical 72x72 Thumbnail Rail on Desktop, Horizontal Row on Mobile */}
                  {detail.gallery.length > 1 && (
                    <div className="order-2 flex gap-2.5 overflow-x-auto p-0.5 lg:order-1 lg:max-h-[540px] lg:flex-col lg:overflow-y-auto shrink-0">
                      {detail.gallery.map((item, idx) => {
                        const isActive = idx === activeImageIdx;
                        return (
                          <button
                            key={item.objectKey}
                            type="button"
                            onClick={() => setActiveImageIdx(idx)}
                            className={`h-[72px] w-[72px] shrink-0 rounded-[16px] bg-[var(--bg-raised)] p-1.5 cursor-pointer transition-all ${
                              isActive
                                ? "border-[1.5px] border-[var(--text-primary)]"
                                : "border border-transparent hover:opacity-85"
                            }`}
                          >
                            {!brokenKeys[item.objectKey] ? (
                              <img
                                src={item.url}
                                alt={item.alt ?? detail.name}
                                onError={() =>
                                  setBrokenKeys((prev) => ({
                                    ...prev,
                                    [item.objectKey]: true,
                                  }))
                                }
                                className="h-full w-full object-contain"
                              />
                            ) : (
                              <TechIllustration kind={fallbackKind} className="h-full w-full" />
                            )}
                          </button>
                        );
                      })}
                    </div>
                  )}

                  {/* Main Square Stage */}
                  <div className="order-1 flex-1 lg:order-2">
                    <div className="unslop-media relative aspect-square w-full flex items-center justify-center rounded-[12px] bg-[var(--bg-raised)] p-6 overflow-hidden">
                      {(selectedVariant?.discountPercent ?? 0) > 0 && (
                        <div className="absolute start-4 top-4 z-10">
                          <Badge variant="accent" className="text-sm font-semibold">
                            -{selectedVariant?.discountPercent}%
                          </Badge>
                        </div>
                      )}

                      <button
                        type="button"
                        onClick={() => {
                          if (!detail) return;
                          void toggleWishlist(detail.id, selectedVariant?.sku);
                        }}
                        aria-label={t.ariaWishlist}
                        aria-pressed={detail ? isWishlisted(detail.id) : false}
                        className="absolute end-4 top-4 z-10 flex h-10 w-10 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--text-muted)] shadow-sm hover:text-[var(--text-primary)] cursor-pointer transition-colors"
                      >
                        <Heart
                          className={`h-4 w-4 ${
                            detail && isWishlisted(detail.id) ? "fill-[var(--accent)] text-[var(--accent)]" : ""
                          }`}
                          strokeWidth={1.75}
                        />
                      </button>

                      {canZoom && activeMedia ? (
                        <>
                          {loadedImgSrc !== activeMedia.url && (
                            <div className="absolute inset-0 bg-[var(--bg-raised)] animate-pulse" />
                          )}
                          <img
                            ref={mainImgRef}
                            src={activeMedia.url}
                            alt={activeMedia.alt ?? detail.name}
                            onClick={() => setZoomOpen(true)}
                            onLoad={() => setLoadedImgSrc(activeMedia.url)}
                            onError={() =>
                              setBrokenKeys((prev) => ({
                                ...prev,
                                [activeMedia.objectKey]: true,
                              }))
                            }
                            className={`relative z-[1] h-full w-full object-contain mix-blend-multiply dark:mix-blend-normal cursor-zoom-in transition-opacity duration-200 ${
                              loadedImgSrc === activeMedia.url ? "opacity-100" : "opacity-0"
                            }`}
                          />
                          <button
                            type="button"
                            onClick={() => setZoomOpen(true)}
                            aria-label={t.zoomLabel}
                            title={t.zoomLabel}
                            className="absolute end-4 bottom-4 z-10 flex h-10 w-10 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--text-primary)] shadow-sm hover:opacity-85 cursor-pointer transition-opacity"
                          >
                            <ZoomIn className="h-4 w-4" strokeWidth={1.75} />
                          </button>
                        </>
                      ) : (
                        <TechIllustration kind={fallbackKind} className="h-52 w-52" />
                      )}
                    </div>
                  </div>
                </div>
              </div>

              {/* Right Scrollable Info Column */}
              <div className="space-y-10 min-w-0">
                {/* Overview Block */}
                <section id="overview" className="scroll-mt-24 space-y-5">
                  <div className="space-y-2">
                    <h1 className="text-xl sm:text-[22px] font-medium leading-snug text-[var(--text-primary)]">
                      {detail.name}
                    </h1>
                    {detail.shortDescription && (
                      <p className="text-sm text-[var(--text-secondary)] leading-relaxed">
                        {detail.shortDescription}
                      </p>
                    )}
                  </div>

                  {/* Price + Strikethrough CompareAt + Inline Rating Summary */}
                  <div className="flex flex-wrap items-baseline justify-between gap-3">
                    {selectedVariant && (
                      <div className="flex flex-wrap items-baseline gap-3">
                        <span
                          className="font-display font-mono-tabular text-[26px] sm:text-[30px] font-extrabold tracking-[-0.02em] text-[var(--text-primary)]"
                          dir="ltr"
                        >
                          {formatPrice(selectedVariant.price)} {t.currency}
                        </span>
                        {selectedVariant.compareAtPrice &&
                          selectedVariant.compareAtPrice > selectedVariant.price && (
                            <span
                              className="font-mono-tabular text-base font-bold line-through text-[var(--text-muted)]"
                              dir="ltr"
                            >
                              {formatPrice(selectedVariant.compareAtPrice)} {t.currency}
                            </span>
                          )}
                      </div>
                    )}

                    {ratingSummary && (
                      <button
                        type="button"
                        onClick={() => scrollToSection("reviews")}
                        className="inline-flex items-center gap-1.5 text-sm text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
                      >
                        <Star className="h-4 w-4 text-[var(--accent)] fill-[var(--accent)]" />
                        <span
                          className="font-mono-tabular font-semibold text-[var(--text-primary)]"
                          dir="ltr"
                        >
                          {formatRating(ratingSummary.averageRating)}
                        </span>
                        <span className="font-mono-tabular text-xs text-[var(--text-muted)]" dir="ltr">
                          ({formatNumber(ratingSummary.reviewCount, 0)})
                        </span>
                      </button>
                    )}
                  </div>

                  <ProductInstallmentStrip
                    productSlug={detail.canonicalSlug}
                    sku={selectedVariant?.sku ?? null}
                  />

                  <hr className="border-0 border-t border-[var(--border-hairline)]" />

                  {/* Full-width Rounded-Full Primary CTA */}
                  <div className="flex items-center gap-2.5">
                    <Button
                      size="xl"
                      className="flex-1 h-14 rounded-full"
                      disabled={!selectedVariant?.inStock}
                      onClick={handleAddSelectedToCart}
                    >
                      {selectedVariant?.inStock ? t.addToCart : t.outOfStock}
                    </Button>
                    <button
                      type="button"
                      onClick={() => {
                        const leafCat = detail.breadcrumbs[detail.breadcrumbs.length - 1];
                        toggleItem({
                          slug: detail.canonicalSlug,
                          name: detail.name,
                          imageUrl: detail.gallery[0]?.url ?? null,
                          categorySlug: leafCat?.slug ?? "",
                          categoryName: leafCat?.name ?? "",
                          priceEgp: selectedVariant?.price ?? 0,
                        });
                      }}
                      aria-pressed={isInCompare(detail.canonicalSlug)}
                      className={`inline-flex h-14 shrink-0 items-center justify-center gap-2 rounded-full px-6 text-sm font-medium cursor-pointer transition-colors ${
                        isInCompare(detail.canonicalSlug)
                          ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                          : "border border-[var(--border-strong)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
                      }`}
                    >
                      <Scale className="h-4 w-4" strokeWidth={1.75} />
                      <span>
                        {isInCompare(detail.canonicalSlug)
                          ? t.comparedAction
                          : t.compareAction}
                      </span>
                    </button>
                  </div>

                  {/* Horizontal Variant Selector Rows */}
                  {optionGroups.length > 0 && (
                    <div>
                      {optionGroups.map((group) => {
                        const OptionIcon = getOptionIcon(group.name);
                        const activeVal = selectedVariant?.options.find(
                          (o) => o.name === group.name
                        )?.value;
                        return (
                          <div
                            key={group.name}
                            className="flex items-center justify-between gap-4 py-3.5 border-b border-[var(--border-hairline)]"
                          >
                            <span className="inline-flex items-center gap-2 text-xs font-medium text-[var(--text-secondary)] shrink-0">
                              <OptionIcon
                                className="h-4 w-4 text-[var(--text-muted)]"
                                strokeWidth={1.75}
                              />
                              <span>{group.name}</span>
                            </span>
                            <div className="flex flex-wrap justify-end gap-2">
                              {group.values.map((val) => {
                                const selected = activeVal === val;
                                const optionInStock = hasStockForOption(group.name, val);
                                return (
                                  <button
                                    key={val}
                                    type="button"
                                    onClick={() => handleSelectOption(group.name, val)}
                                    className={`h-8 rounded-full px-4 text-xs font-medium cursor-pointer transition-all ${
                                      selected
                                        ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                                        : optionInStock
                                          ? "border border-[var(--border-strong)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
                                          : "border border-dashed border-[var(--border-strong)] bg-transparent text-[var(--text-muted)] opacity-55"
                                    }`}
                                  >
                                    {val}
                                  </button>
                                );
                              })}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}

                  {/* Borderless Neutral Meta Block */}
                  <div className="rounded-[12px] bg-[var(--bg-raised)]/70 px-4 divide-y divide-[var(--border-hairline)]">
                    {detail.warranty && (
                      <div className="flex items-start justify-between gap-4 py-3.5 text-xs">
                        <span className="inline-flex items-center gap-2 text-[var(--text-muted)] shrink-0">
                          <ShieldCheck
                            className="h-4 w-4 text-[var(--positive)]"
                            strokeWidth={1.75}
                          />
                          <span>{t.warrantyLabel}</span>
                        </span>
                        <div className="text-end space-y-0.5">
                          <div className="font-medium text-[var(--text-primary)]">
                            <span className="font-mono-tabular" dir="ltr">
                              {formatNumber(detail.warranty.durationMonths, 0)} {t.warrantyMonths}
                            </span>{" "}
                            · {warrantyTypeLabel} — {detail.warranty.provider}
                          </div>
                          {detail.warranty.notes && (
                            <p className="text-[11px] text-[var(--text-muted)]">
                              {detail.warranty.notes}
                            </p>
                          )}
                        </div>
                      </div>
                    )}

                    <div className="flex items-center justify-between gap-4 py-3.5 text-xs">
                      <span className="inline-flex items-center gap-2 text-[var(--text-muted)] shrink-0">
                        <Tag className="h-4 w-4" strokeWidth={1.75} />
                        <span>
                          {t.brandLabel}
                          {detail.modelNumber ? ` · ${t.modelLabel}` : ""}
                        </span>
                      </span>
                      <div className="flex flex-wrap items-center justify-end gap-2 font-medium text-[var(--text-primary)]">
                        <span>{detail.brand.name}</span>
                        {detail.modelNumber && (
                          <span
                            className="font-mono-tabular text-[var(--text-secondary)]"
                            dir="ltr"
                          >
                            {detail.modelNumber}
                          </span>
                        )}
                      </div>
                    </div>

                    {selectedVariant && (
                      <div className="flex items-center justify-between gap-4 py-3.5 text-xs">
                        <span className="inline-flex items-center gap-2 text-[var(--text-muted)] shrink-0">
                          {selectedVariant.inStock ? (
                            <PackageCheck
                              className="h-4 w-4 text-[var(--positive)]"
                              strokeWidth={1.75}
                            />
                          ) : (
                            <AlertCircle
                              className="h-4 w-4 text-[var(--negative)]"
                              strokeWidth={1.75}
                            />
                          )}
                          <span>{t.availabilityLabel}</span>
                        </span>
                        <div className="flex flex-wrap items-center justify-end gap-2.5">
                          <span
                            className={`font-medium ${
                              selectedVariant.inStock
                                ? "text-[var(--positive)]"
                                : "text-[var(--negative)]"
                            }`}
                          >
                            {selectedVariant.inStock
                              ? `${t.inStock} (${formatNumber(selectedVariant.stockQuantity, 0)} ${t.onlyLeft})`
                              : t.outOfStock}
                          </span>
                          <span className="font-mono-tabular text-[var(--text-muted)]" dir="ltr">
                            {t.skuLabel}: {selectedVariant.sku}
                          </span>
                        </div>
                      </div>
                    )}

                    <div className="flex items-center justify-between gap-4 py-3.5 text-xs">
                      <span className="inline-flex items-center gap-2 text-[var(--text-muted)] shrink-0">
                        <MapPin
                          className="h-4 w-4 text-[var(--accent)]"
                          strokeWidth={1.75}
                        />
                        <span>{t.deliverToLabel}</span>
                      </span>
                      <div className="flex flex-wrap items-center justify-end gap-2">
                        <button
                          type="button"
                          onClick={openPicker}
                          className="font-medium text-[var(--text-primary)] hover:text-[var(--accent)] hover:underline cursor-pointer"
                        >
                          {selectedLabel}
                        </button>
                        <button
                          type="button"
                          onClick={() => scrollToSection("delivery-options")}
                          className="font-semibold text-[var(--accent)] hover:underline cursor-pointer"
                        >
                          {t.deliveryOptionsTab}
                        </button>
                      </div>
                    </div>
                  </div>
                </section>

                {/* Specifications Section */}
                <section id="specifications" className="scroll-mt-24 space-y-3">
                  <h2 className="text-sm font-semibold text-[var(--text-primary)]">
                    {t.specificationsTab}
                  </h2>
                  <div className="rounded-[12px] bg-[var(--bg-surface)] px-5 divide-y divide-[var(--border-hairline)]">
                    <div className="flex items-center justify-between gap-4 py-3.5 text-sm">
                      <span className="text-[var(--text-muted)]">{t.brandLabel}</span>
                      <span className="font-medium text-[var(--text-primary)] text-end">
                        {detail.brand.name}
                      </span>
                    </div>
                    {detail.modelNumber && (
                      <div className="flex items-center justify-between gap-4 py-3.5 text-sm">
                        <span className="text-[var(--text-muted)]">{t.modelNameLabel}</span>
                        <span
                          className="font-medium text-[var(--text-primary)] font-mono-tabular text-end"
                          dir="ltr"
                        >
                          {detail.modelNumber}
                        </span>
                      </div>
                    )}
                    {allSpecEntries.map((item) => (
                      <div
                        key={item.key}
                        className="flex items-center justify-between gap-4 py-3.5 text-sm"
                      >
                        <span className="text-[var(--text-muted)]">{item.label}</span>
                        <span
                          className="font-semibold text-[var(--text-primary)] font-mono-tabular text-end"
                          dir="ltr"
                        >
                          {item.displayValue}
                        </span>
                      </div>
                    ))}
                  </div>
                </section>

                {/* Key Features Open Editorial Section */}
                <section id="key-features" className="scroll-mt-24 space-y-4">
                  <h2 className="text-sm font-semibold text-[var(--text-primary)]">
                    {t.keyFeaturesTitle}
                  </h2>
                  {keyFeatures.length > 0 ? (
                    <div className="space-y-5">
                      {keyFeatures.map((group, idx) => (
                        <div key={`${group.title}-${idx}`} className="space-y-2">
                          <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                            {group.title}
                          </h3>
                          {group.bullets.length > 0 && (
                            <ul className="list-disc ps-5 space-y-1.5 text-sm text-[var(--text-secondary)] leading-relaxed">
                              {group.bullets.map((bullet, bIdx) => (
                                <li key={bIdx}>{bullet}</li>
                              ))}
                            </ul>
                          )}
                        </div>
                      ))}
                    </div>
                  ) : detail.description ? (
                    <p className="text-sm leading-relaxed text-[var(--text-secondary)] whitespace-pre-line">
                      {detail.description}
                    </p>
                  ) : detail.shortDescription ? (
                    <p className="text-sm leading-relaxed text-[var(--text-secondary)]">
                      {detail.shortDescription}
                    </p>
                  ) : null}
                </section>

                {/* Delivery & Return Options Section (M-DELIVERY-PDP) */}
                <ProductDeliverySection
                  productSlug={detail.canonicalSlug}
                  sku={selectedVariant?.sku ?? null}
                />

                {/* Verified Partner Seller Offers (M-INSTALLMENTS-PDP) */}
                <SellerOffersSection
                  productSlug={detail.canonicalSlug}
                  sku={selectedVariant?.sku ?? null}
                  productTitle={detail.name}
                />

                {/* Customer Reviews Section */}
                <section id="reviews" className="scroll-mt-24 space-y-3">
                  <h2 className="text-sm font-semibold text-[var(--text-primary)]">
                    {t.reviewsTitle}
                  </h2>

                  <div className="rounded-[12px] bg-[var(--bg-surface)] p-5 space-y-6">
                    {/* Summary & Filter Controls */}
                    <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[var(--border-hairline)] pb-4">
                      {ratingSummary && (
                        <p
                          className="text-xs text-[var(--text-secondary)] font-mono-tabular"
                          dir="ltr"
                        >
                          {formatRating(ratingSummary.averageRating)} / 5 ·{" "}
                          {formatNumber(ratingSummary.reviewCount, 0)} {t.reviewsCountLabel} (
                          {formatNumber(ratingSummary.verifiedReviewCount, 0)}{" "}
                          {t.verifiedPurchase})
                        </p>
                      )}

                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            setVerifiedOnly((v) => !v);
                            setReviewPage(0);
                          }}
                          className={`rounded-full px-3 py-1.5 text-xs font-medium cursor-pointer transition-colors ${
                            verifiedOnly
                              ? "bg-[var(--accent-soft)] text-[var(--accent)]"
                              : "bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                          }`}
                        >
                          {t.verifiedOnly}
                        </button>
                        <select
                          value={ratingFilter ?? ""}
                          onChange={(e) => {
                            setRatingFilter(e.target.value ? Number(e.target.value) : null);
                            setReviewPage(0);
                          }}
                          className="h-8 rounded-full bg-[var(--bg-raised)] px-3 text-xs text-[var(--text-primary)] cursor-pointer focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                        >
                          <option value="">{t.allRatings}</option>
                          {[5, 4, 3, 2, 1].map((r) => (
                            <option key={r} value={r}>
                              {`${r} / 5`}
                            </option>
                          ))}
                        </select>
                        <select
                          value={reviewSort}
                          onChange={(e) => {
                            setReviewSort(e.target.value);
                            setReviewPage(0);
                          }}
                          className="h-8 rounded-full bg-[var(--bg-raised)] px-3 text-xs text-[var(--text-primary)] cursor-pointer focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                        >
                          <option value="newest">{t.sortNewest}</option>
                          <option value="highest">{t.sortTopRated}</option>
                          <option value="lowest">
                            {locale === "ar" ? "الأقل تقييماً" : "Lowest rated"}
                          </option>
                        </select>
                      </div>
                    </div>

                    {/* Rating Distribution Bars */}
                    {ratingSummary && (
                      <div className="space-y-2 rounded-[12px] bg-[var(--bg-raised)]/70 p-4">
                        {[5, 4, 3, 2, 1].map((stars) => {
                          const count = Number(ratingSummary.distribution?.[String(stars)] ?? 0);
                          const pct =
                            ratingSummary.reviewCount > 0
                              ? Math.round((count / ratingSummary.reviewCount) * 100)
                              : 0;
                          return (
                            <div key={stars} className="flex items-center gap-2 text-xs">
                              <span
                                className="inline-flex w-9 items-center gap-1 font-mono-tabular text-[var(--text-secondary)]"
                                dir="ltr"
                              >
                                {stars}
                                <Star className="h-3 w-3 text-[var(--accent)] fill-[var(--accent)]" />
                              </span>
                              <div className="flex-1 h-2 rounded-full bg-[var(--bg-surface)] overflow-hidden">
                                <div
                                  className="h-full bg-[var(--accent)] transition-all"
                                  style={{ width: `${pct}%` }}
                                />
                              </div>
                              <span
                                className="w-8 text-end font-mono-tabular text-[var(--text-muted)]"
                                dir="ltr"
                              >
                                {count}
                              </span>
                            </div>
                          );
                        })}
                      </div>
                    )}

                    {/* Create / Edit / Delete Review Form */}
                    {user ? (
                      <form
                        onSubmit={handleSubmitReview}
                        className="space-y-3 rounded-[12px] bg-[var(--bg-raised)]/70 p-4"
                      >
                        <div className="flex items-center justify-between">
                          <h3 className="text-xs font-medium text-[var(--text-primary)]">
                            {reviewsPage?.myReview ? t.editReview : t.writeReview}
                          </h3>
                          {reviewsPage?.myReview && (
                            <button
                              type="button"
                              disabled={reviewBusy}
                              onClick={handleDeleteReview}
                              className="inline-flex items-center gap-1 text-[11px] text-[var(--negative)] hover:underline cursor-pointer"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                              {t.deleteReview}
                            </button>
                          )}
                        </div>

                        <div className="flex items-center gap-1.5">
                          {[1, 2, 3, 4, 5].map((star) => (
                            <button
                              key={star}
                              type="button"
                              onClick={() => setFormRating(star)}
                              className="p-1 cursor-pointer"
                              aria-label={`${star} stars`}
                            >
                              <Star
                                className={`h-5 w-5 ${
                                  star <= formRating
                                    ? "text-[var(--accent)] fill-[var(--accent)]"
                                    : "text-[var(--text-muted)]"
                                }`}
                              />
                            </button>
                          ))}
                        </div>

                        <input
                          type="text"
                          required
                          maxLength={140}
                          value={formTitle}
                          onChange={(e) => setFormTitle(e.target.value)}
                          placeholder={t.reviewTitlePlaceholder}
                          className="w-full h-9 rounded-[8px] bg-[var(--bg-surface)] px-3 text-xs text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                        />

                        <textarea
                          rows={3}
                          required
                          maxLength={2000}
                          value={formComment}
                          onChange={(e) => setFormComment(e.target.value)}
                          placeholder={t.reviewCommentPlaceholder}
                          className="w-full rounded-[8px] bg-[var(--bg-surface)] p-3 text-xs text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                        />

                        {reviewError && (
                          <div className="text-xs text-[var(--negative)]">{reviewError}</div>
                        )}
                        {reviewNotice && (
                          <div className="text-xs text-[var(--positive)]">{reviewNotice}</div>
                        )}

                        <Button
                          type="submit"
                          size="sm"
                          className="rounded-full px-4"
                          disabled={reviewBusy}
                        >
                          {reviewsPage?.myReview ? t.updateReviewBtn : t.submitReview}
                        </Button>
                      </form>
                    ) : (
                      <div className="rounded-[12px] bg-[var(--bg-raised)]/70 p-4 flex items-center justify-between gap-3">
                        <span className="text-xs text-[var(--text-secondary)]">
                          {t.signInToReview}
                        </span>
                        <Link href="/login">
                          <Button size="sm" variant="secondary" className="rounded-full px-4">
                            {t.loginRegister}
                          </Button>
                        </Link>
                      </div>
                    )}

                    {/* Reviews List */}
                    <div className="space-y-3">
                      {reviewsLoading ? (
                        <ReviewsSkeleton count={3} />
                      ) : !reviewsPage || reviewsPage.reviews.items.length === 0 ? (
                        <div className="rounded-[12px] bg-[var(--bg-raised)]/60 p-8 text-center text-xs text-[var(--text-muted)]">
                          {t.noReviewsYet}
                        </div>
                      ) : (
                        reviewsPage.reviews.items.map((rev: ProductReview) => (
                          <article
                            key={rev.id}
                            className="rounded-[12px] bg-[var(--bg-raised)]/60 p-4 space-y-2"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="text-xs font-medium text-[var(--text-primary)]">
                                  {rev.authorName}
                                </span>
                                {rev.verifiedPurchase && (
                                  <span className="inline-flex items-center gap-1 text-xs font-medium text-[var(--positive)]">
                                    <CheckCircle2 className="h-3.5 w-3.5" />
                                    {t.verifiedPurchase}
                                  </span>
                                )}
                              </div>
                              <span
                                className="font-mono-tabular text-[11px] text-[var(--text-muted)]"
                                dir="ltr"
                              >
                                {formatDateShort(rev.createdAt, locale)}
                              </span>
                            </div>

                            <div className="flex items-center gap-1">
                              {[1, 2, 3, 4, 5].map((s) => (
                                <Star
                                  key={s}
                                  className={`h-3.5 w-3.5 ${
                                    s <= rev.rating
                                      ? "text-[var(--accent)] fill-[var(--accent)]"
                                      : "text-[var(--border-strong)]"
                                  }`}
                                />
                              ))}
                            </div>

                            <h4 className="text-xs font-semibold text-[var(--text-primary)]">
                              {rev.title}
                            </h4>
                            <p className="text-xs text-[var(--text-secondary)] leading-relaxed">
                              {rev.comment}
                            </p>
                          </article>
                        ))
                      )}
                      {reviewsPage && reviewsPage.reviews.totalPages > 1 && (
                        <div className="flex items-center justify-between pt-2 text-xs">
                          <Button
                            size="sm"
                            variant="secondary"
                            disabled={reviewPage <= 0 || reviewsLoading}
                            onClick={() => setReviewPage((p) => Math.max(0, p - 1))}
                          >
                            {locale === "ar" ? "السابق" : "Previous"}
                          </Button>
                          <span className="font-mono-tabular text-[var(--text-muted)]" dir="ltr">
                            {reviewPage + 1} / {reviewsPage.reviews.totalPages}
                          </span>
                          <Button
                            size="sm"
                            variant="secondary"
                            disabled={!reviewsPage.reviews.hasNext || reviewsLoading}
                            onClick={() => setReviewPage((p) => p + 1)}
                          >
                            {locale === "ar" ? "التالي" : "Next"}
                          </Button>
                        </div>
                      )}
                    </div>
                  </div>
                </section>
              </div>
            </div>

            {/* Floating Sticky Bottom Anchor Bar */}
            <div className="sticky bottom-4 z-30 mt-8">
              <div className="rounded-full bg-[var(--bg-surface)] border border-[var(--border-hairline)] shadow-[var(--shadow-md)] px-4 sm:px-6 py-3 flex items-center justify-between gap-4">
                {/* Left: Bold Price + Truncated Title */}
                <div className="hidden md:block min-w-0 max-w-[230px]">
                  {selectedVariant && (
                    <div
                      className="font-mono-tabular text-sm font-bold text-[var(--text-primary)]"
                      dir="ltr"
                    >
                      {formatPrice(selectedVariant.price)} {t.currency}
                    </div>
                  )}
                  <div className="truncate text-xs text-[var(--text-secondary)]">{detail.name}</div>
                </div>

                {/* Center: Section Anchor Pill Tabs */}
                <nav
                  aria-label={t.overviewTab}
                  className="flex items-center gap-1.5 overflow-x-auto min-w-0"
                >
                  {sectionTabs.map((tab) => {
                    const isActive = activeSection === tab.id;
                    return (
                      <button
                        key={tab.id}
                        type="button"
                        onClick={() => scrollToSection(tab.id)}
                        className={`rounded-full px-3.5 py-1.5 text-xs font-medium whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                          isActive
                            ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                            : "bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85"
                        }`}
                      >
                        {tab.label}
                      </button>
                    );
                  })}
                </nav>

                {/* Right: Compact Rounded-Full Add to Cart CTA */}
                <Button
                  size="sm"
                  className="rounded-full px-6 h-11 text-sm font-semibold whitespace-nowrap shrink-0"
                  disabled={!selectedVariant?.inStock}
                  onClick={handleAddSelectedToCart}
                >
                  {selectedVariant?.inStock ? t.addToCart : t.outOfStock}
                </Button>
              </div>
            </div>
          </div>
        )}
      </main>

      {/* Clean Image Zoom Lightbox Overlay */}
      {zoomOpen && canZoom && activeMedia && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={detail?.name ?? t.zoomLabel}
          onClick={() => setZoomOpen(false)}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 sm:p-8"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="relative flex w-full max-w-4xl flex-col items-center gap-4 rounded-[16px] bg-[var(--bg-surface)] p-5 sm:p-8"
          >
            <button
              type="button"
              onClick={() => setZoomOpen(false)}
              aria-label={t.closeZoomLabel}
              className="absolute end-4 top-4 z-10 flex h-10 w-10 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85 cursor-pointer transition-opacity"
            >
              <X className="h-5 w-5" strokeWidth={1.75} />
            </button>

            <div className="flex h-[65vh] w-full items-center justify-center">
              <img
                src={activeMedia.url}
                alt={activeMedia.alt ?? detail?.name ?? ""}
                className="max-h-full max-w-full object-contain"
              />
            </div>

            {detail && detail.gallery.length > 1 && (
              <div className="flex max-w-full items-center gap-2 overflow-x-auto p-1">
                {detail.gallery.map((item, idx) => (
                  <button
                    key={item.objectKey}
                    type="button"
                    onClick={() => setActiveImageIdx(idx)}
                    className={`h-14 w-14 shrink-0 rounded-[10px] bg-[var(--bg-raised)] p-1 cursor-pointer transition-all ${
                      idx === activeImageIdx
                        ? "ring-2 ring-[var(--text-primary)]"
                        : "opacity-70 hover:opacity-100"
                    }`}
                  >
                    <img
                      src={item.url}
                      alt={item.alt ?? detail.name}
                      className="h-full w-full object-contain"
                    />
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      <Footer />
    </div>
  );
}
