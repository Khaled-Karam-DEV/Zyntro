"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import {
  clearAllFilters,
  countActiveFilters,
  parseSearchUrlParams,
  SearchFilterState,
  SearchUrlOptions,
  serializeSearchUrlParams,
} from "@/components/search/searchUrlParams";
import { runOfflineSearch } from "@/components/search/offlineSearch";
import { useApp } from "@/context/AppContext";
import { mapProductCardToItem, ProductItem } from "@/data/catalog";
import { CatalogBrand, SearchFacets, SearchResolvedCategory, zyntroApi } from "@/lib/api";

interface UseCatalogSearchConfig extends SearchUrlOptions {
  basePath: "/search" | "/categories";
  pageSize?: number;
  includeCategoryInCount: boolean;
  resetPreservesCategory: boolean;
  categoryOverride?: string;
  fallbackBrands?: CatalogBrand[];
}

export function useCatalogSearch({
  basePath,
  categoryParamName = "category",
  defaultSort,
  pageSize = 12,
  includeCategoryInCount,
  resetPreservesCategory,
  categoryOverride,
  fallbackBrands = [],
}: UseCatalogSearchConfig) {
  const { locale, setSearchQuery } = useApp();
  const router = useRouter();
  const searchParams = useSearchParams();
  const requestSeqRef = useRef(0);
  const fallbackBrandsRef = useRef<CatalogBrand[]>(fallbackBrands);
  fallbackBrandsRef.current = fallbackBrands;

  const filterState = useMemo(
    () => parseSearchUrlParams(searchParams, { categoryParamName, defaultSort }),
    [searchParams, categoryParamName, defaultSort]
  );

  const effectiveCategory =
    categoryOverride !== undefined
      ? categoryOverride === "all"
        ? undefined
        : categoryOverride
      : filterState.category ?? undefined;

  const [items, setItems] = useState<ProductItem[]>([]);
  const [facets, setFacets] = useState<SearchFacets | null>(null);
  const [resolvedCategory, setResolvedCategory] = useState<SearchResolvedCategory | null>(null);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [searchTimeMs, setSearchTimeMs] = useState<number | null>(null);
  const [fallbackUsed, setFallbackUsed] = useState(false);
  const [offlineUsed, setOfflineUsed] = useState(false);
  const [loading, setLoading] = useState(true);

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
          category: effectiveCategory,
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
          size: pageSize,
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
        const offline = runOfflineSearch(
          filterState,
          locale,
          pageSize,
          fallbackBrandsRef.current
        );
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
  }, [filterState, effectiveCategory, locale, pageSize]);

  const commitState = useCallback(
    (next: SearchFilterState, scroll = false) => {
      const qs = serializeSearchUrlParams(next, { categoryParamName, defaultSort });
      const str = qs.toString();
      const target = str ? `${basePath}?${str}` : basePath;
      if (scroll) {
        router.push(target);
        window.scrollTo({ top: 0, behavior: "smooth" });
      } else {
        router.replace(target, { scroll: false });
      }
    },
    [basePath, categoryParamName, defaultSort, router]
  );

  const handleUpdateFilters = useCallback(
    (updater: (prev: SearchFilterState) => SearchFilterState) => {
      commitState(updater(filterState), false);
    },
    [commitState, filterState]
  );

  const handleResetFilters = useCallback(() => {
    commitState(
      clearAllFilters(filterState, {
        preserveQuery: true,
        preserveCategory: resetPreservesCategory,
        defaultSort,
      }),
      false
    );
  }, [commitState, defaultSort, filterState, resetPreservesCategory]);

  const handleResetAllAndQuery = useCallback(() => {
    setSearchQuery("");
    commitState(
      clearAllFilters(filterState, {
        preserveQuery: false,
        preserveCategory: false,
        defaultSort,
      }),
      false
    );
  }, [commitState, defaultSort, filterState, setSearchQuery]);

  const activeFilterCount = countActiveFilters(filterState, includeCategoryInCount);

  return {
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
  };
}
