"use client";

import React, { Suspense, useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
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
import {
  clearAllFilters,
  parseSearchUrlParams,
  SearchFilterState,
  serializeSearchUrlParams,
} from "@/components/search/searchUrlParams";
import { useCatalogSearch } from "@/components/search/useCatalogSearch";
import { useApp } from "@/context/AppContext";
import { formatNumber } from "@/lib/format";
import { CatalogBrand, CatalogCategoryDetail, MegaMenuNode, zyntroApi } from "@/lib/api";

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
  const { locale, t, megaMenuNodes } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();

  const initialCategory = useMemo(() => {
    const parsed = parseSearchUrlParams(searchParams, {
      categoryParamName: "dept",
      defaultSort: "featured",
    });
    return parsed.category ?? "all";
  }, [searchParams]);

  const [categoryDetail, setCategoryDetail] = useState<CatalogCategoryDetail | null>(null);
  const [fallbackBrands, setFallbackBrands] = useState<CatalogBrand[]>([]);
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  useEffect(() => {
    let active = true;
    if (initialCategory === "all") {
      setCategoryDetail(null);
      setFallbackBrands([]);
      return () => {
        active = false;
      };
    }

    zyntroApi
      .getCatalogCategoryDetail(initialCategory, locale)
      .then((res) => {
        if (active && res.data) {
          setCategoryDetail(res.data);
          setFallbackBrands(res.data.brands ?? []);
        }
      })
      .catch(() => {
        if (active) {
          setCategoryDetail(null);
          setFallbackBrands([]);
        }
      });

    return () => {
      active = false;
    };
  }, [locale, initialCategory]);

  const {
    filterState,
    items,
    facets,
    resolvedCategory,
    totalItems,
    totalPages,
    fallbackUsed,
    offlineUsed,
    loading,
    activeFilterCount,
    commitState,
    handleUpdateFilters,
    handleResetFilters,
  } = useCatalogSearch({
    basePath: "/categories",
    categoryParamName: "dept",
    defaultSort: "featured",
    pageSize: PAGE_SIZE,
    includeCategoryInCount: false,
    resetPreservesCategory: true,
    categoryOverride: initialCategory,
    fallbackBrands,
  });

  const requestedDept = filterState.category ?? "all";

  const { dept: activeDept, selected: selectedMenuNode } = useMemo(() => {
    if (requestedDept === "all") {
      return { dept: null, selected: null };
    }
    return findNodeAndParent(megaMenuNodes, requestedDept);
  }, [megaMenuNodes, requestedDept]);

  const selectCategory = useCallback(
    (slug: string) => {
      const nextCategory = slug === "all" ? null : slug;
      const next: SearchFilterState = {
        ...clearAllFilters(filterState, {
          preserveCategory: false,
          preserveQuery: false,
          defaultSort: "featured",
        }),
        category: nextCategory,
        sort: filterState.sort,
      };
      const qs = serializeSearchUrlParams(next, {
        categoryParamName: "dept",
        defaultSort: "featured",
      });
      const str = qs.toString();
      router.push(str ? `/categories?${str}` : "/categories");
    },
    [filterState, router]
  );

  const showSidebarCategories =
    filterState.category === null || Boolean(resolvedCategory?.hasMixedChildTemplates);

  const specTemplateName =
    resolvedCategory?.specTemplateName ?? categoryDetail?.resolvedSpecTemplate?.name ?? null;
  const inheritedFrom =
    resolvedCategory?.inheritedFromCategorySlug ??
    categoryDetail?.inheritedFromCategorySlug ??
    null;

  return (
    <main className="mx-auto max-w-[1440px] px-4 py-8 sm:px-8 lg:px-12">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-6">
        <div>
          <nav className="mb-2 flex flex-wrap items-center gap-2 text-xs font-normal text-[var(--text-muted)]">
            <Link href="/" className="hover:text-[var(--text-primary)] transition-colors">
              {t.navHome}
            </Link>
            <span>/</span>
            {requestedDept === "all" ? (
              <span className="text-[var(--text-secondary)]">{t.categoriesTitle}</span>
            ) : (
              <>
                <Link href="/categories" className="hover:text-[var(--text-primary)] transition-colors">
                  {t.categoriesTitle}
                </Link>
                {activeDept && selectedMenuNode && activeDept.slug !== selectedMenuNode.slug && (
                  <>
                    <span>/</span>
                    <Link
                      href={`/categories?dept=${encodeURIComponent(activeDept.slug)}`}
                      className="hover:text-[var(--text-primary)] transition-colors"
                    >
                      {activeDept.name}
                    </Link>
                  </>
                )}
                <span>/</span>
                <span className="text-[var(--text-primary)] font-medium">
                  {categoryDetail?.name ?? resolvedCategory?.name ?? selectedMenuNode?.name ?? requestedDept}
                </span>
              </>
            )}
          </nav>

          <h1 className="font-display text-2xl font-extrabold tracking-[-0.02em] text-[var(--text-primary)] sm:text-3xl">
            {categoryDetail?.name ??
              resolvedCategory?.name ??
              (selectedMenuNode ? selectedMenuNode.name : t.allDepartments)}
          </h1>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {categoryDetail?.description || t.categoriesSubtitle}
          </p>
          {specTemplateName && (
            <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)]">
              <span>
                {t.keySpecsLabel}:{" "}
                <span className="font-medium text-[var(--text-secondary)]">{specTemplateName}</span>
              </span>
              {inheritedFrom && (
                <span>
                  · {t.inheritedFrom} {inheritedFrom}
                </span>
              )}
              {categoryDetail?.resolvedSpecTemplate && (
                <span className="font-mono-tabular">
                  · v{categoryDetail.resolvedSpecTemplate.schemaVersion}
                </span>
              )}
            </div>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2.5 sm:gap-3">
          <MobileFilterTriggerButton
            activeFilterCount={activeFilterCount}
            onClick={() => setMobileFiltersOpen(true)}
          />

          <SearchSortSelect
            id="cat-sort"
            sort={filterState.sort}
            hasQuery={Boolean(filterState.q)}
            onChange={(nextSort) =>
              handleUpdateFilters((prev) => ({ ...prev, sort: nextSort, page: 0 }))
            }
          />

          <div className="font-mono-tabular text-xs font-normal text-[var(--text-muted)]" dir="ltr">
            {formatNumber(totalItems)} {t.itemsLabel}
          </div>
        </div>
      </div>

      {/* Department Tabs */}
      <div className="mt-6 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => selectCategory("all")}
          className={`h-8 rounded-full px-4 text-xs font-medium cursor-pointer transition-colors ${
            requestedDept === "all"
              ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
              : "border border-[var(--border-strong)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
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
              className={`h-8 rounded-full px-4 text-xs font-medium cursor-pointer transition-colors ${
                isSelected
                  ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                  : "border border-[var(--border-strong)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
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
                  className={`h-8 rounded-full px-3.5 text-xs font-medium cursor-pointer transition-colors ${
                    subActive
                      ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                      : "border border-[var(--border-hairline)] bg-[var(--bg-raised)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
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
                      className={`h-8 rounded-full px-3.5 text-xs font-medium cursor-pointer transition-colors ${
                        leafActive
                          ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                          : "border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--text-primary)]"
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

      {/* Main Faceted Layout */}
      <div className="mt-7 flex flex-col gap-6 lg:flex-row lg:items-start">
        <DynamicFilterSidebar
          facets={facets}
          resolvedCategory={resolvedCategory}
          filterState={filterState}
          onUpdateFilters={handleUpdateFilters}
          onResetAll={handleResetFilters}
          showCategoriesSection={showSidebarCategories}
          includeCategoryInCount={false}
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
            showCategoryChip={false}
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
              <p className="text-sm font-normal text-[var(--text-secondary)]">
                {activeFilterCount > 0 ? t.searchEmptyTitle : t.noItemsFound}
              </p>
              {activeFilterCount > 0 && (
                <Button type="button" variant="secondary" size="md" onClick={handleResetFilters}>
                  {t.resetFilters}
                </Button>
              )}
            </div>
          ) : (
            <div
              key={`${requestedDept}-${filterState.page}`}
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

export default function CategoriesPage() {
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
          <CategoriesContent />
        </Suspense>
      </div>
      <Footer />
    </div>
  );
}
