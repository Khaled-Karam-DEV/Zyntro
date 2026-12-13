"use client";

import React, { Suspense, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { useApp } from "@/context/AppContext";
import {
  filterProductsByQuery,
  flashDeals,
  IllustrationKind,
  mapDealToProduct,
  ProductItem,
  trendingProducts,
} from "@/data/catalog";
import { ApiClientError, CatalogBrand, CatalogCategoryDetail, MegaMenuNode, zyntroApi } from "@/lib/api";

const PAGE_SIZE = 12;

function findNodeAndParent(
  nodes: MegaMenuNode[],
  slug: string
): { dept: MegaMenuNode | null; selected: MegaMenuNode | null } {
  for (const l1 of nodes) {
    if (l1.slug === slug) {
      return { dept: l1, selected: l1 };
    }
    for (const l2 of l1.children) {
      if (l2.slug === slug) {
        return { dept: l1, selected: l2 };
      }
      for (const l3 of l2.children) {
        if (l3.slug === slug) {
          return { dept: l1, selected: l3 };
        }
      }
    }
  }
  return { dept: null, selected: null };
}

function CategoriesContent() {
  const { locale, t, searchQuery, megaMenuNodes } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();
  const requestedDept = searchParams.get("dept") ?? "all";

  const [items, setItems] = useState<ProductItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [pageState, setPageState] = useState<{ dept: string; page: number }>({
    dept: requestedDept,
    page: 0,
  });
  const [totalPages, setTotalPages] = useState(1);
  const [totalItems, setTotalItems] = useState(0);
  const [brands, setBrands] = useState<CatalogBrand[]>([]);
  const [brandState, setBrandState] = useState<{ dept: string; slug: string | null }>({
    dept: requestedDept,
    slug: null,
  });
  const [categoryDetail, setCategoryDetail] = useState<CatalogCategoryDetail | null>(null);

  const page = pageState.dept === requestedDept ? pageState.page : 0;
  const selectedBrandSlug = brandState.dept === requestedDept ? brandState.slug : null;
  const selectedBrand = useMemo(
    () => brands.find((b) => b.slug === selectedBrandSlug) ?? null,
    [brands, selectedBrandSlug]
  );

  const { dept: activeDept } = useMemo(() => {
    if (requestedDept === "all") {
      return { dept: null, selected: null };
    }
    return findNodeAndParent(megaMenuNodes, requestedDept);
  }, [megaMenuNodes, requestedDept]);

  useEffect(() => {
    let active = true;
    setLoading(true);

    const loadFallback = () => {
      const combined = [...flashDeals, ...trendingProducts];
      const kindMap: Record<string, IllustrationKind[]> = {
        phones: ["smartphone", "smartwatch"],
        laptops: ["laptop"],
        tvs: ["tv"],
        appliances: ["appliance"],
        audio: ["audio", "speaker"],
        gaming: ["gaming"],
      };
      const allowedKinds =
        requestedDept === "all"
          ? null
          : kindMap[requestedDept] ?? null;
      const filtered = allowedKinds
        ? combined.filter((p) => allowedKinds.includes(p.kind))
        : combined;
      const computedTotalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
      const start = page * PAGE_SIZE;
      setItems(filtered.slice(start, start + PAGE_SIZE));
      setTotalItems(filtered.length);
      setTotalPages(computedTotalPages);
    };

    zyntroApi
      .getCategoryItems(requestedDept, locale, page, PAGE_SIZE)
      .then((res) => {
        if (!active || !res.data) return;
        setItems(res.data.items.map(mapDealToProduct));
        setTotalItems(res.data.totalItems);
        setTotalPages(Math.max(1, res.data.totalPages));
      })
      .catch((err) => {
        if (!active) return;
        if (err instanceof ApiClientError && err.status === 404) {
          setItems([]);
          setTotalItems(0);
          setTotalPages(1);
          return;
        }
        loadFallback();
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [locale, page, requestedDept]);

  useEffect(() => {
    let active = true;
    zyntroApi
      .getCatalogBrands(requestedDept, locale)
      .then((res) => {
        if (active && res.data) {
          setBrands(res.data);
        }
      })
      .catch(() => {
        if (active) setBrands([]);
      });

    if (requestedDept === "all") {
      setCategoryDetail(null);
      return () => {
        active = false;
      };
    }

    zyntroApi
      .getCatalogCategoryDetail(requestedDept, locale)
      .then((res) => {
        if (active && res.data) {
          setCategoryDetail(res.data);
        }
      })
      .catch(() => {
        if (active) setCategoryDetail(null);
      });

    return () => {
      active = false;
    };
  }, [locale, requestedDept]);

  const visibleItems = useMemo(() => {
    const byQuery = filterProductsByQuery(items, searchQuery);
    if (!selectedBrand) {
      return byQuery;
    }
    const targetSlug = selectedBrand.slug.toLowerCase();
    const targetName = selectedBrand.name.toLowerCase();
    return byQuery.filter((p) => {
      const b = p.brand.toLowerCase();
      return b === targetSlug || b === targetName;
    });
  }, [items, searchQuery, selectedBrand]);

  const selectCategory = (slug: string) => {
    setPageState({ dept: slug, page: 0 });
    setBrandState({ dept: slug, slug: null });
    if (slug === "all") {
      router.push("/categories");
    } else {
      router.push(`/categories?dept=${encodeURIComponent(slug)}`);
    }
  };

  const changePage = (nextPage: number) => {
    setPageState({ dept: requestedDept, page: nextPage });
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const PrevIcon = locale === "ar" ? ChevronRight : ChevronLeft;
  const NextIcon = locale === "ar" ? ChevronLeft : ChevronRight;

  return (
    <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-6">
        <div>
          <nav className="mb-2 flex items-center gap-2 text-xs font-normal text-[var(--text-muted)]">
            <Link href="/" className="hover:text-[var(--text-primary)] transition-colors">
              {t.navHome}
            </Link>
            <span>/</span>
            <span className="text-[var(--text-secondary)]">{t.categoriesTitle}</span>
          </nav>
          <h1 className="text-2xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-3xl">
            {categoryDetail?.name ?? (activeDept ? activeDept.name : t.allDepartments)}
          </h1>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {categoryDetail?.description || t.categoriesSubtitle}
          </p>
        </div>

        <div className="font-mono-tabular text-xs font-normal text-[var(--text-muted)]">
          {totalItems} {t.itemsLabel}
        </div>
      </div>

      {/* Department Tabs */}
      <div className="mt-6 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => selectCategory("all")}
          className={`rounded-[8px] border px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
            requestedDept === "all"
              ? "border-[var(--accent)] bg-[var(--accent)] text-[var(--accent-ink)]"
              : "border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)]"
          }`}
        >
          {t.allDepartments}
        </button>
        {megaMenuNodes.map((dept) => {
          const isSelected = activeDept?.slug === dept.slug;
          return (
            <button
              key={dept.id}
              type="button"
              onClick={() => selectCategory(dept.slug)}
              className={`rounded-[8px] border px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
                isSelected
                  ? "border-[var(--accent)] bg-[var(--accent)] text-[var(--accent-ink)]"
                  : "border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)]"
              }`}
            >
              {dept.name}
            </button>
          );
        })}
      </div>

      {/* Subcategory Pills (Level 2 & Level 3) */}
      {activeDept && activeDept.children.length > 0 && (
        <div className="mt-3 flex flex-wrap gap-2">
          {activeDept.children.map((sub) => {
            const subActive = requestedDept === sub.slug;
            return (
              <React.Fragment key={sub.id}>
                <button
                  type="button"
                  onClick={() => selectCategory(sub.slug)}
                  className={`rounded-[8px] border px-3 py-1.5 text-xs font-normal cursor-pointer transition-colors ${
                    subActive
                      ? "border-[var(--border-strong)] bg-[var(--bg-raised)] text-[var(--text-primary)] font-medium"
                      : "border-[var(--border-hairline)] bg-transparent text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                  }`}
                >
                  {sub.name}
                </button>
                {sub.children.map((leaf) => {
                  const leafActive = requestedDept === leaf.slug;
                  return (
                    <button
                      key={leaf.id}
                      type="button"
                      onClick={() => selectCategory(leaf.slug)}
                      className={`rounded-[8px] border px-3 py-1.5 text-xs font-normal cursor-pointer transition-colors ${
                        leafActive
                          ? "border-[var(--border-strong)] bg-[var(--bg-raised)] text-[var(--text-primary)] font-medium"
                          : "border-[var(--border-hairline)] bg-transparent text-[var(--text-muted)] hover:text-[var(--text-primary)]"
                      }`}
                    >
                      {leaf.name}
                    </button>
                  );
                })}
              </React.Fragment>
            );
          })}
        </div>
      )}

      {/* Official Brands Filter Strip */}
      {brands.length > 0 && (
        <div className="mt-4 flex flex-wrap items-center gap-2">
          <span className="text-xs font-medium text-[var(--text-muted)] me-1">{t.officialBrands}:</span>
          <button
            type="button"
            onClick={() => setBrandState({ dept: requestedDept, slug: null })}
            className={`rounded-[8px] border px-2.5 py-1 text-xs font-medium cursor-pointer transition-colors ${
              !selectedBrandSlug
                ? "border-[var(--border-strong)] bg-[var(--bg-raised)] text-[var(--text-primary)]"
                : "border-[var(--border-hairline)] bg-transparent text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            }`}
          >
            {t.allBrands}
          </button>
          {brands.map((brand) => {
            const active = selectedBrandSlug === brand.slug;
            return (
              <button
                key={brand.id}
                type="button"
                title={brand.officialWarranty ?? undefined}
                onClick={() => setBrandState({ dept: requestedDept, slug: active ? null : brand.slug })}
                className={`rounded-[8px] border px-2.5 py-1 text-xs font-medium cursor-pointer transition-colors ${
                  active
                    ? "border-[var(--accent)] bg-[var(--accent-soft)] text-[var(--accent)]"
                    : "border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)]"
                }`}
              >
                {brand.name}
              </button>
            );
          })}
        </div>
      )}

      {/* Resolved Dynamic Spec Template Summary */}
      {categoryDetail?.resolvedSpecTemplate && (
        <div className="mt-4 rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-xs font-medium text-[var(--text-primary)]">
                {t.keySpecsLabel}: {categoryDetail.resolvedSpecTemplate.name}
              </span>
              {categoryDetail.inheritedFromCategorySlug && (
                <span className="rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] px-2 py-0.5 text-[11px] text-[var(--text-muted)]">
                  {t.inheritedFrom} {categoryDetail.inheritedFromCategorySlug}
                </span>
              )}
            </div>
            <span className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
              v{categoryDetail.resolvedSpecTemplate.schemaVersion}
            </span>
          </div>
          <div className="mt-2.5 flex flex-wrap gap-1.5">
            {categoryDetail.resolvedSpecTemplate.fields.slice(0, 8).map((field) => (
              <span
                key={field.key}
                className="inline-flex items-center gap-1 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-2 py-1 text-[11px] text-[var(--text-secondary)]"
              >
                <span>{field.label}</span>
                {field.unit && <span className="text-[var(--text-muted)]">({field.unit})</span>}
                {field.filterable && (
                  <span className="text-[10px] text-[var(--accent)]">· {t.filterableLabel}</span>
                )}
              </span>
            ))}
          </div>
        </div>
      )}

      {/* Items Grid with Skeleton & 100ms Staggered Pop-In */}
      <div className="mt-8">
        {loading ? (
          <ProductGridSkeleton count={8} />
        ) : visibleItems.length === 0 ? (
          <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-12 text-center text-sm font-normal text-[var(--text-secondary)]">
            {t.noItemsFound}
          </div>
        ) : (
          <div
            key={`${requestedDept}-${page}`}
            className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4"
          >
            {visibleItems.map((product, idx) => (
              <div
                key={product.id}
                className="zyntro-stagger-item"
                style={{ animationDelay: `${idx * 100}ms` }}
              >
                <ProductCard product={product} />
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Pagination Bar */}
      {!loading && totalPages > 1 && (
        <div className="mt-8 flex items-center justify-between border-t border-[var(--border-hairline)] pt-6">
          <button
            type="button"
            disabled={page <= 0}
            onClick={() => changePage(Math.max(0, page - 1))}
            className="inline-flex items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed hover:border-[var(--border-strong)] transition-colors"
          >
            <PrevIcon className="h-4 w-4" strokeWidth={1.5} />
            <span>{t.previousPage}</span>
          </button>

          <span className="font-mono-tabular text-xs font-normal text-[var(--text-secondary)]">
            {t.pageLabel} {page + 1} {t.ofLabel} {totalPages}
          </span>

          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => changePage(Math.min(totalPages - 1, page + 1))}
            className="inline-flex items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed hover:border-[var(--border-strong)] transition-colors"
          >
            <span>{t.nextPage}</span>
            <NextIcon className="h-4 w-4" strokeWidth={1.5} />
          </button>
        </div>
      )}
    </main>
  );
}

export default function CategoriesPage() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <div className="flex-1">
        <Suspense
          fallback={
            <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6">
              <ProductGridSkeleton count={8} />
            </div>
          }
        >
          <CategoriesContent />
        </Suspense>
      </div>
      <Footer />
    </div>
  );
}
