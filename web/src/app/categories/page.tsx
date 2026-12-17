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
import { formatNumber } from "@/lib/format";
import {
  CatalogBrand,
  CatalogCategoryDetail,
  MegaMenuNode,
  SearchFacets,
  SearchResolvedCategory,
  zyntroApi,
} from "@/lib/api";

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
  const { locale, t, megaMenuNodes, setSearchQuery } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();
  const searchSeqRef = useRef(0);
  const categoryBrandsRef = useRef<CatalogBrand[]>([]);

  const filterState = useMemo(
    () =>
      parseSearchUrlParams(searchParams, {
        categoryParamName: "dept",
        defaultSort: "featured",
      }),
    [searchParams]
  );

  const requestedDept = filterState.category ?? "all";

  const [items, setItems] = useState<ProductItem[]>([]);
  const [facets, setFacets] = useState<SearchFacets | null>(null);
  const [resolvedCategory, setResolvedCategory] = useState<SearchResolvedCategory | null>(null);
  const [categoryDetail, setCategoryDetail] = useState<CatalogCategoryDetail | null>(null);
  const [totalPages, setTotalPages] = useState(1);
  const [totalItems, setTotalItems] = useState(0);
  const [fallbackUsed, setFallbackUsed] = useState(false);
  const [offlineUsed, setOfflineUsed] = useState(false);
  const [loading, setLoading] = useState(true);
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const { dept: activeDept, selected: selectedMenuNode } = useMemo(() => {
    if (requestedDept === "all") {
      return { dept: null, selected: null };
    }
    return findNodeAndParent(megaMenuNodes, requestedDept);
  }, [megaMenuNodes, requestedDept]);

  useEffect(() => {
    setSearchQuery(filterState.q);
    return () => {
      setSearchQuery("");
    };
  }, [filterState.q, setSearchQuery]);

  useEffect(() => {
    let active = true;
    if (requestedDept === "all") {
      setCategoryDetail(null);
      categoryBrandsRef.current = [];
      return () => {
        active = false;
      };
    }

    zyntroApi
      .getCatalogCategoryDetail(requestedDept, locale)
      .then((res) => {
        if (active && res.data) {
          setCategoryDetail(res.data);
          categoryBrandsRef.current = res.data.brands ?? [];
        }
      })
      .catch(() => {
        if (active) {
          setCategoryDetail(null);
          categoryBrandsRef.current = [];
        }
      });

    return () => {
      active = false;
    };
  }, [locale, requestedDept]);

  useEffect(() => {
    const reqSeq = ++searchSeqRef.current;
    const controller = new AbortController();
    setLoading(true);
    setOfflineUsed(false);

    zyntroApi
      .searchProducts(
        {
          q: filterState.q || undefined,
          category: requestedDept === "all" ? undefined : requestedDept,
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
        if (controller.signal.aborted || reqSeq !== searchSeqRef.current || !res.data) return;
        const data = res.data;
        setItems(data.items.map(mapProductCardToItem));
        setFacets(data.facets);
        setResolvedCategory(data.resolvedCategory);
        setTotalItems(data.totalItems);
        setTotalPages(Math.max(1, data.totalPages));
        setFallbackUsed(data.fallbackUsed);
        setOfflineUsed(false);
      })
      .catch((err: unknown) => {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (reqSeq !== searchSeqRef.current) return;
        const offline = runOfflineSearch(
          filterState,
          locale,
          PAGE_SIZE,
          categoryBrandsRef.current
        );
        setItems(offline.items);
        setFacets(offline.facets);
        setResolvedCategory(null);
        setTotalItems(offline.totalItems);
        setTotalPages(offline.totalPages);
        setFallbackUsed(false);
        setOfflineUsed(true);
      })
      .finally(() => {
        if (!controller.signal.aborted && reqSeq === searchSeqRef.current) {
          setLoading(false);
        }
      });

    return () => {
      controller.abort();
    };
  }, [filterState, requestedDept, locale]);

  const commitState = useCallback(
    (next: SearchFilterState, scroll = false) => {
      const qs = serializeSearchUrlParams(next, {
        categoryParamName: "dept",
        defaultSort: "featured",
      });
      const str = qs.toString();
      const target = str ? `/categories?${str}` : "/categories";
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

  const handleResetFilters = useCallback(() => {
    commitState(
      clearAllFilters(filterState, {
        preserveCategory: true,
        preserveQuery: true,
        defaultSort: "featured",
      }),
      false
    );
  }, [commitState, filterState]);

  const activeFilterCount = countActiveFilters(filterState, false);
  const showSidebarCategories =
    filterState.category === null || Boolean(resolvedCategory?.hasMixedChildTemplates);

  const specTemplateName =
    resolvedCategory?.specTemplateName ?? categoryDetail?.resolvedSpecTemplate?.name ?? null;
  const inheritedFrom =
    resolvedCategory?.inheritedFromCategorySlug ??
    categoryDetail?.inheritedFromCategorySlug ??
    null;

  return (
    <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6">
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

          <h1 className="text-2xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-3xl">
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
            <label htmlFor="cat-sort" className="text-xs font-medium text-[var(--text-muted)]">
              {t.sortLabel}:
            </label>
            <select
              id="cat-sort"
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
          className={`rounded-[8px] px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
            requestedDept === "all"
              ? "bg-[var(--accent)] text-[var(--accent-ink)]"
              : "bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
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
              className={`rounded-[8px] px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
                isSelected
                  ? "bg-[var(--accent)] text-[var(--accent-ink)]"
                  : "bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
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
                  className={`rounded-[8px] px-3 py-1.5 text-xs font-normal cursor-pointer transition-colors ${
                    subActive
                      ? "bg-[var(--bg-raised)] text-[var(--text-primary)] font-medium"
                      : "bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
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
                      className={`rounded-[8px] px-3 py-1.5 text-xs font-normal cursor-pointer transition-colors ${
                        leafActive
                          ? "bg-[var(--bg-raised)] text-[var(--text-primary)] font-medium"
                          : "bg-[var(--bg-surface)] text-[var(--text-muted)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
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

export default function CategoriesPage() {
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
          <CategoriesContent />
        </Suspense>
      </div>
      <Footer />
    </div>
  );
}
