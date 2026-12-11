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
  categories,
  flashDeals,
  IllustrationKind,
  ProductItem,
  trendingProducts,
} from "@/data/catalog";
import { FlashDealItem, MegaMenuNode, zyntroApi } from "@/lib/api";

const PAGE_SIZE = 12;

const VALID_KINDS: Set<string> = new Set([
  "smartphone",
  "laptop",
  "tv",
  "appliance",
  "audio",
  "gaming",
  "smartwatch",
  "speaker",
]);

function toIllustrationKind(iconKey: string): IllustrationKind {
  return VALID_KINDS.has(iconKey) ? (iconKey as IllustrationKind) : "smartphone";
}

function mapDealToProduct(deal: FlashDealItem): ProductItem {
  return {
    id: deal.id,
    titleEn: deal.title,
    titleAr: deal.title,
    brand: deal.brand,
    specChip: deal.specSummary,
    priceEgp: deal.dealPrice,
    oldPriceEgp: deal.originalPrice > deal.dealPrice ? deal.originalPrice : undefined,
    monthlyInstallmentEgp: deal.monthlyInstallment,
    rating: deal.rating,
    discountBadge: deal.discountPercent > 0 ? `-${deal.discountPercent}%` : undefined,
    kind: toIllustrationKind(deal.iconKey),
  };
}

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
  return { dept: nodes[0] ?? null, selected: nodes[0] ?? null };
}

function CategoriesContent() {
  const { locale, t, searchQuery } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();
  const requestedDept = searchParams.get("dept") ?? "all";

  const [menuNodes, setMenuNodes] = useState<MegaMenuNode[]>([]);
  const [items, setItems] = useState<ProductItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalItems, setTotalItems] = useState(0);

  const fallbackNodes = useMemo<MegaMenuNode[]>(
    () =>
      categories.map((cat) => ({
        id: cat.id,
        slug: cat.id,
        name: locale === "ar" ? cat.nameAr : cat.nameEn,
        iconKey: cat.kind,
        itemCount: cat.count,
        children: cat.subcategories.map((sub) => ({
          id: sub.slug,
          slug: sub.slug,
          name: locale === "ar" ? sub.nameAr : sub.nameEn,
          iconKey: cat.kind,
          itemCount: Math.max(12, Math.floor(cat.count / 3)),
          children: [],
        })),
      })),
    [locale]
  );

  useEffect(() => {
    let active = true;
    zyntroApi
      .getMegaMenu(locale)
      .then((res) => {
        if (!active) return;
        setMenuNodes(res.data && res.data.length > 0 ? res.data : fallbackNodes);
      })
      .catch(() => {
        if (active) setMenuNodes(fallbackNodes);
      });
    return () => {
      active = false;
    };
  }, [locale, fallbackNodes]);

  useEffect(() => {
    setPage(0);
  }, [requestedDept]);

  const effectiveSlug = useMemo(() => {
    if (requestedDept === "all") {
      return menuNodes[0]?.slug ?? "phones";
    }
    return requestedDept;
  }, [requestedDept, menuNodes]);

  const { dept: activeDept } = useMemo(() => {
    if (requestedDept === "all") {
      return { dept: null, selected: null };
    }
    return findNodeAndParent(menuNodes, requestedDept);
  }, [menuNodes, requestedDept]);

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
          : kindMap[activeDept?.slug ?? requestedDept] ?? null;
      const filtered = allowedKinds
        ? combined.filter((p) => allowedKinds.includes(p.kind))
        : combined;
      const computedTotalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
      const start = page * PAGE_SIZE;
      setItems(filtered.slice(start, start + PAGE_SIZE));
      setTotalItems(filtered.length);
      setTotalPages(computedTotalPages);
    };

    const slugToFetch = requestedDept === "all" ? "all" : effectiveSlug;

    zyntroApi
      .getCategoryItems(slugToFetch, locale, page, PAGE_SIZE)
      .then((res) => {
        if (!active || !res.data) return;
        const mapped = res.data.items.map(mapDealToProduct);
        setItems(mapped);
        setTotalItems(res.data.totalItems);
        setTotalPages(Math.max(1, res.data.totalPages));
      })
      .catch(() => {
        if (active) {
          loadFallback();
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [locale, page, requestedDept, effectiveSlug, activeDept]);

  const visibleItems = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (item) =>
        item.titleEn.toLowerCase().includes(q) ||
        item.titleAr.toLowerCase().includes(q) ||
        item.brand.toLowerCase().includes(q) ||
        item.specChip.toLowerCase().includes(q)
    );
  }, [items, searchQuery]);

  const selectCategory = (slug: string) => {
    setPage(0);
    if (slug === "all") {
      router.push("/categories");
    } else {
      router.push(`/categories?dept=${encodeURIComponent(slug)}`);
    }
  };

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
            {activeDept ? activeDept.name : t.allDepartments}
          </h1>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.categoriesSubtitle}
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
        {menuNodes.map((dept) => {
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
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            className="inline-flex items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed hover:border-[var(--border-strong)] transition-colors"
          >
            <ChevronLeft className="h-4 w-4" strokeWidth={1.5} />
            <span>{t.previousPage}</span>
          </button>

          <span className="font-mono-tabular text-xs font-normal text-[var(--text-secondary)]">
            {t.pageLabel} {page + 1} {t.ofLabel} {totalPages}
          </span>

          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
            className="inline-flex items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed hover:border-[var(--border-strong)] transition-colors"
          >
            <span>{t.nextPage}</span>
            <ChevronRight className="h-4 w-4" strokeWidth={1.5} />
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
