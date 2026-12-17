"use client";

import React, { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Info, SearchX, SlidersHorizontal } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { DynamicFilterSidebar } from "@/components/search/DynamicFilterSidebar";
import { ActiveFilterChips } from "@/components/search/ActiveFilterChips";
import { SearchPagination } from "@/components/search/SearchPagination";
import {
  clearAllFilters,
  countActiveFilters,
  parseSearchUrlParams,
  SearchFilterState,
  serializeSearchUrlParams,
} from "@/components/search/searchUrlParams";
import { runOfflineSearch } from "@/components/search/offlineSearch";
import { useApp } from "@/context/AppContext";
import { mapProductCardToItem, ProductItem } from "@/data/catalog";
import { SearchFacets, SearchResolvedCategory, zyntroApi } from "@/lib/api";
import { formatNumber } from "@/lib/format";

const PAGE_SIZE = 12;

function SearchPageContent() {
  const { locale, t, setSearchQuery } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();
  const requestSeqRef = useRef(0);

  const filterState = useMemo(
    () => parseSearchUrlParams(searchParams, { categoryParamName: "category" }),
    [searchParams]
  );

  const [items, setItems] = useState<ProductItem[]>([]);
  const [facets, setFacets] = useState<SearchFacets | null>(null);
  const [resolvedCategory, setResolvedCategory] = useState<SearchResolvedCategory | null>(null);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [searchTimeMs, setSearchTimeMs] = useState<number | null>(null);
  const [fallbackUsed, setFallbackUsed] = useState(false);
  const [offlineUsed, setOfflineUsed] = useState(false);
  const [loading, setLoading] = useState(true);
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  useEffect(() => {
    setSearchQuery(filterState.q);
    return () => {
      setSearchQuery("");
    };
  }, [filterState.q, setSearchQuery]);

  useEffect(() => {
    const reqSeq = ++requestSeqRef.current;
    const controller = new AbortController();
    setLoading(true);
    setOfflineUsed(false);

    zyntroApi
      .searchProducts(
        {
          q: filterState.q || undefined,
          category: filterState.category ?? undefined,
          brands: filterState.brands,
          minPrice: filterState.minPrice,
          maxPrice: filterState.maxPrice,
          inStock: filterState.inStock || undefined,
          discounted: filterState.discounted || undefined,
          minRating: filterState.minRating,
          specValues: filterState.specValues,
          specMin: filterState.specMin,
          specMax: filterState.specMax,
          sort: filterState.sort,
          locale,
          page: filterState.page,
          size: PAGE_SIZE,
        },
        { signal: controller.signal }
      )
      .then((res) => {
        if (controller.signal.aborted || reqSeq !== requestSeqRef.current || !res.data) return;
        const data = res.data;
        setItems(data.items.map(mapProductCardToItem));
        setFacets(data.facets);
        setResolvedCategory(data.resolvedCategory);
        setTotalItems(data.totalItems);
        setTotalPages(Math.max(1, data.totalPages));
        setSearchTimeMs(data.searchTimeMs);
        setFallbackUsed(data.fallbackUsed);
        setOfflineUsed(false);
      })
      .catch((err: unknown) => {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (reqSeq !== requestSeqRef.current) return;
        const offline = runOfflineSearch(filterState, locale, PAGE_SIZE);
        setItems(offline.items);
        setFacets(offline.facets);
        setResolvedCategory(null);
        setTotalItems(offline.totalItems);
        setTotalPages(offline.totalPages);
        setSearchTimeMs(null);
        setFallbackUsed(false);
        setOfflineUsed(true);
      })
      .finally(() => {
        if (!controller.signal.aborted && reqSeq === requestSeqRef.current) {
          setLoading(false);
        }
      });

    return () => {
      controller.abort();
    };
  }, [filterState, locale]);

  const commitState = useCallback(
    (next: SearchFilterState, scroll = false) => {
      const qs = serializeSearchUrlParams(next, { categoryParamName: "category" });
      const str = qs.toString();
      const target = str ? `/search?${str}` : "/search";
      if (scroll) {
        router.push(target);
        window.scrollTo({ top: 0, behavior: "smooth" });
      } else {
        router.replace(target, { scroll: false });
      }
    },
    [router]
  );

  const handleUpdateFilters = useCallback(
    (updater: (prev: SearchFilterState) => SearchFilterState) => {
      commitState(updater(filterState), false);
    },
    [commitState, filterState]
  );

  const handleResetFilters = useCallback(() => {
    commitState(
      clearAllFilters(filterState, { preserveQuery: true, preserveCategory: false }),
      false
    );
  }, [commitState, filterState]);

  const handleResetAllAndQuery = useCallback(() => {
    setSearchQuery("");
    commitState(
      clearAllFilters(filterState, { preserveQuery: false, preserveCategory: false }),
      false
    );
  }, [commitState, filterState, setSearchQuery]);

  const activeFilterCount = countActiveFilters(filterState, true);

  return (
    <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 sm:py-10">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-6">
        <div>
          <nav className="mb-2 flex items-center gap-2 text-xs font-normal text-[var(--text-muted)]">
            <Link href="/" className="hover:text-[var(--text-primary)] transition-colors">
              {t.navHome}
            </Link>
            <span>/</span>
            <span className="text-[var(--text-secondary)]">{t.searchTitle}</span>
            {resolvedCategory && (
              <>
                <span>/</span>
                <span className="text-[var(--text-primary)] font-medium">
                  {resolvedCategory.name}
                </span>
              </>
            )}
          </nav>

          <h1 className="text-2xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-3xl">
            {filterState.q ? (
              <>
                {t.searchResultsFor}{" "}
                <span className="text-[var(--accent)]">&ldquo;{filterState.q}&rdquo;</span>
              </>
            ) : (
              resolvedCategory?.name ?? t.searchTitle
            )}
          </h1>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.searchSubtitle}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 sm:gap-3">
          <button
            type="button"
            onClick={() => setMobileFiltersOpen(true)}
            className="inline-flex lg:hidden h-8 items-center gap-1.5 rounded-[8px] bg-[var(--bg-surface)] px-3 text-xs font-medium text-[var(--text-primary)] cursor-pointer hover:bg-[var(--bg-raised)] transition-colors"
          >
            <SlidersHorizontal className="h-3.5 w-3.5 text-[var(--accent)]" strokeWidth={1.5} />
            <span>{t.filtersTitle}</span>
            {activeFilterCount > 0 && (
              <span className="font-mono-tabular rounded-full bg-[var(--accent-soft)] px-1.5 py-0.5 text-[10px] font-semibold text-[var(--accent)]">
                {activeFilterCount}
              </span>
            )}
          </button>

          <div className="flex items-center gap-2">
            <label htmlFor="search-sort" className="text-xs font-medium text-[var(--text-muted)]">
              {t.sortLabel}:
            </label>
            <select
              id="search-sort"
              value={filterState.sort}
              onChange={(e) =>
                handleUpdateFilters((prev) => ({
                  ...prev,
                  sort: e.target.value as SearchFilterState["sort"],
                  page: 0,
                }))
              }
              className="h-8 rounded-[8px] bg-[var(--bg-surface)] px-3 text-xs text-[var(--text-primary)] cursor-pointer focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
            >
              {filterState.q && <option value="relevance">{t.sortRelevance}</option>}
              <option value="featured">{t.sortFeatured}</option>
              <option value="newest">{t.sortNewest}</option>
              <option value="price_asc">{t.sortPriceAsc}</option>
              <option value="price_desc">{t.sortPriceDesc}</option>
              <option value="rating_desc">{t.sortTopRated}</option>
            </select>
          </div>

          <div className="font-mono-tabular flex items-center gap-2 text-xs font-normal text-[var(--text-muted)]" dir="ltr">
            <span>
              {formatNumber(totalItems)} {t.itemsLabel}
            </span>
            {!loading && searchTimeMs !== null && !fallbackUsed && (
              <span className="text-[11px] text-[var(--text-muted)]">
                · {formatNumber(searchTimeMs)} {t.searchTimeLabel}
              </span>
            )}
          </div>
        </div>
      </div>

      <div className="mt-6 flex flex-col gap-6 lg:flex-row lg:items-start">
        <DynamicFilterSidebar
          facets={facets}
          resolvedCategory={resolvedCategory}
          filterState={filterState}
          onUpdateFilters={handleUpdateFilters}
          onResetAll={handleResetFilters}
          showCategoriesSection
          includeCategoryInCount
          totalItems={totalItems}
          mobileOpen={mobileFiltersOpen}
          onMobileClose={() => setMobileFiltersOpen(false)}
        />

        <div className="min-w-0 flex-1 space-y-5">
          <ActiveFilterChips
            filterState={filterState}
            facets={facets}
            onUpdateFilters={handleUpdateFilters}
            onResetAll={handleResetFilters}
            showCategoryChip
          />

          {(fallbackUsed || offlineUsed) && !loading && (
            <div className="flex items-center gap-2 rounded-[10px] bg-[var(--bg-raised)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)]">
              <Info className="h-4 w-4 shrink-0 text-[var(--accent)]" strokeWidth={1.5} />
              <span>{offlineUsed ? t.offlineFallbackNotice : t.searchFallbackNotice}</span>
            </div>
          )}

          {loading ? (
            <ProductGridSkeleton count={12} />
          ) : items.length === 0 ? (
            <div className="rounded-[12px] bg-[var(--bg-surface)] px-6 py-14 text-center space-y-4">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-muted)]">
                <SearchX className="h-6 w-6" strokeWidth={1.5} />
              </div>
              <div className="space-y-1">
                <h2 className="text-base font-medium text-[var(--text-primary)]">
                  {t.searchEmptyTitle}
                </h2>
                <p className="text-xs text-[var(--text-secondary)] max-w-md mx-auto">
                  {t.searchEmptySubtitle}
                </p>
              </div>
              <div className="flex flex-wrap items-center justify-center gap-2 pt-1">
                {activeFilterCount > 0 && (
                  <Button type="button" variant="secondary" size="md" onClick={handleResetFilters}>
                    {t.resetFilters}
                  </Button>
                )}
                {(filterState.q || activeFilterCount > 0) ? (
                  <Button
                    type="button"
                    variant="primary"
                    size="md"
                    onClick={handleResetAllAndQuery}
                  >
                    {t.clearSearchAndFilters}
                  </Button>
                ) : (
                  <Link href="/categories">
                    <Button type="button" variant="primary" size="md">
                      {t.browseDepartments}
                    </Button>
                  </Link>
                )}
              </div>
            </div>
          ) : (
            <div
              key={`${filterState.q}-${filterState.category ?? "all"}-${filterState.page}`}
              className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3"
            >
              {items.map((product, idx) => (
                <div
                  key={product.id}
                  className="zyntro-card-reveal"
                  style={{ animationDelay: `${(idx % 3) * 25}ms` }}
                >
                  <ProductCard product={product} />
                </div>
              ))}
            </div>
          )}

          {!loading && (
            <SearchPagination
              page={filterState.page}
              totalPages={totalPages}
              onPageChange={(nextPage) =>
                commitState({ ...filterState, page: nextPage }, true)
              }
            />
          )}
        </div>
      </div>
    </main>
  );
}

export default function SearchPage() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <div className="flex-1">
        <Suspense
          fallback={
            <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6">
              <ProductGridSkeleton count={12} />
            </div>
          }
        >
          <SearchPageContent />
        </Suspense>
      </div>
      <Footer />
    </div>
  );
}
