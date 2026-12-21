"use client";

import React, { Suspense, useState } from "react";
import Link from "next/link";
import { SearchX } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { DynamicFilterSidebar } from "@/components/search/DynamicFilterSidebar";
import { ActiveFilterChips } from "@/components/search/ActiveFilterChips";
import { SearchPagination } from "@/components/search/SearchPagination";
import {
  MobileFilterTriggerButton,
  SearchFallbackBanner,
  SearchSortSelect,
} from "@/components/search/SearchControls";
import { useCatalogSearch } from "@/components/search/useCatalogSearch";
import { useApp } from "@/context/AppContext";
import { formatNumber } from "@/lib/format";

const PAGE_SIZE = 12;

function SearchPageContent() {
  const { t } = useApp();
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const {
    filterState,
    items,
    facets,
    resolvedCategory,
    totalItems,
    totalPages,
    searchTimeMs,
    fallbackUsed,
    offlineUsed,
    loading,
    activeFilterCount,
    commitState,
    handleUpdateFilters,
    handleResetFilters,
    handleResetAllAndQuery,
  } = useCatalogSearch({
    basePath: "/search",
    categoryParamName: "category",
    pageSize: PAGE_SIZE,
    includeCategoryInCount: true,
    resetPreservesCategory: false,
  });

  return (
    <main className="mx-auto max-w-[1440px] px-4 py-8 sm:px-8 lg:px-12">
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

          <h1 className="font-display text-2xl font-extrabold tracking-[-0.02em] text-[var(--text-primary)] sm:text-3xl">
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
          <MobileFilterTriggerButton
            activeFilterCount={activeFilterCount}
            onClick={() => setMobileFiltersOpen(true)}
          />

          <SearchSortSelect
            id="search-sort"
            sort={filterState.sort}
            hasQuery={Boolean(filterState.q)}
            onChange={(nextSort) =>
              handleUpdateFilters((prev) => ({ ...prev, sort: nextSort, page: 0 }))
            }
          />

          <div
            className="font-mono-tabular flex items-center gap-2 text-xs font-normal text-[var(--text-muted)]"
            dir="ltr"
          >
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

          <SearchFallbackBanner
            fallbackUsed={fallbackUsed}
            offlineUsed={offlineUsed}
            loading={loading}
          />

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
                {filterState.q || activeFilterCount > 0 ? (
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
              className="grid grid-cols-2 gap-x-5 gap-y-7 md:grid-cols-3 xl:grid-cols-4"
            >
              {items.map((product, idx) => (
                <div
                  key={product.id}
                  className="zyntro-card-reveal h-full"
                  style={{ animationDelay: `${(idx % 4) * 25}ms` }}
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
            <div className="mx-auto max-w-[1440px] px-4 py-10 sm:px-8 lg:px-12">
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
