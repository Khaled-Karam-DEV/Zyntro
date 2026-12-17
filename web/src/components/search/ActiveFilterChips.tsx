"use client";

import React from "react";
import { X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { SearchFacets } from "@/lib/api";
import { formatNumber, formatPrice } from "@/lib/format";
import { SearchFilterState } from "./searchUrlParams";

interface ActiveFilterChipsProps {
  filterState: SearchFilterState;
  facets: SearchFacets | null;
  onUpdateFilters: (updater: (prev: SearchFilterState) => SearchFilterState) => void;
  onResetAll: () => void;
  showCategoryChip?: boolean;
}

interface FilterChipItem {
  key: string;
  label: string;
  onRemove: () => void;
}

export function ActiveFilterChips({
  filterState,
  facets,
  onUpdateFilters,
  onResetAll,
  showCategoryChip = true,
}: ActiveFilterChipsProps) {
  const { t } = useApp();

  const chips: FilterChipItem[] = [];

  if (showCategoryChip && filterState.category) {
    const catLabel =
      facets?.categories.find((c) => c.value === filterState.category)?.label ?? filterState.category;
    chips.push({
      key: `cat-${filterState.category}`,
      label: `${t.filterCategories}: ${catLabel}`,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          category: null,
          specValues: {},
          specMin: {},
          specMax: {},
          page: 0,
        })),
    });
  }

  for (const brandSlug of filterState.brands) {
    const brandLabel =
      facets?.brands.find((b) => b.value === brandSlug)?.label ?? brandSlug;
    chips.push({
      key: `brand-${brandSlug}`,
      label: `${t.brandLabel}: ${brandLabel}`,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          brands: prev.brands.filter((b) => b !== brandSlug),
          page: 0,
        })),
    });
  }

  if (filterState.minPrice !== null || filterState.maxPrice !== null) {
    const minStr = filterState.minPrice !== null ? formatPrice(filterState.minPrice) : "0";
    const maxStr = filterState.maxPrice !== null ? formatPrice(filterState.maxPrice) : "∞";
    chips.push({
      key: "price-range",
      label: `${t.priceRangeTitle}: ${minStr} – ${maxStr} ${t.currency}`,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          minPrice: null,
          maxPrice: null,
          page: 0,
        })),
    });
  }

  if (filterState.inStock) {
    chips.push({
      key: "in-stock",
      label: t.inStockOnly,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          inStock: false,
          page: 0,
        })),
    });
  }

  if (filterState.discounted) {
    chips.push({
      key: "on-sale",
      label: t.onSaleOnly,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          discounted: false,
          page: 0,
        })),
    });
  }

  if (filterState.minRating !== null) {
    chips.push({
      key: "min-rating",
      label: `${filterState.minRating}★ ${t.ratingAndUp}`,
      onRemove: () =>
        onUpdateFilters((prev) => ({
          ...prev,
          minRating: null,
          page: 0,
        })),
    });
  }

  for (const [specKey, values] of Object.entries(filterState.specValues)) {
    const specMeta = facets?.specs.find((s) => s.key === specKey);
    const specTitle = specMeta?.label ?? specKey;
    for (const val of values) {
      let valLabel = specMeta?.options.find((o) => o.value === val)?.label ?? val;
      if (specMeta?.dataType === "BOOLEAN") {
        valLabel = val === "true" ? t.yesOnly : t.noLabel;
      }
      const unitSuffix = specMeta?.unit && specMeta.dataType === "NUMBER" ? ` ${specMeta.unit}` : "";
      chips.push({
        key: `spec-${specKey}-${val}`,
        label: `${specTitle}: ${valLabel}${unitSuffix}`,
        onRemove: () =>
          onUpdateFilters((prev) => {
            const nextValues = (prev.specValues[specKey] ?? []).filter((v) => v !== val);
            const nextMap = { ...prev.specValues };
            if (nextValues.length > 0) {
              nextMap[specKey] = nextValues;
            } else {
              delete nextMap[specKey];
            }
            return { ...prev, specValues: nextMap, page: 0 };
          }),
      });
    }
  }

  const numericSpecKeys = Array.from(
    new Set([...Object.keys(filterState.specMin), ...Object.keys(filterState.specMax)])
  );
  for (const specKey of numericSpecKeys) {
    const specMeta = facets?.specs.find((s) => s.key === specKey);
    const specTitle = specMeta?.label ?? specKey;
    const minVal = filterState.specMin[specKey];
    const maxVal = filterState.specMax[specKey];
    const minStr = minVal !== undefined ? formatNumber(minVal) : "–";
    const maxStr = maxVal !== undefined ? formatNumber(maxVal) : "∞";
    const unitSuffix = specMeta?.unit ? ` ${specMeta.unit}` : "";
    chips.push({
      key: `spec-range-${specKey}`,
      label: `${specTitle}: ${minStr} – ${maxStr}${unitSuffix}`,
      onRemove: () =>
        onUpdateFilters((prev) => {
          const nextMin = { ...prev.specMin };
          const nextMax = { ...prev.specMax };
          delete nextMin[specKey];
          delete nextMax[specKey];
          return { ...prev, specMin: nextMin, specMax: nextMax, page: 0 };
        }),
    });
  }

  if (chips.length === 0) return null;

  return (
    <div
      className="flex flex-wrap items-center gap-2"
      aria-label={t.activeFiltersLabel}
    >
      {chips.map((chip) => (
        <button
          key={chip.key}
          type="button"
          onClick={chip.onRemove}
          aria-label={`${t.removeFilterLabel}: ${chip.label}`}
          className="inline-flex items-center gap-1.5 rounded-full bg-[var(--accent-soft)] px-3 py-1 text-xs font-medium text-[var(--accent)] hover:opacity-85 cursor-pointer transition-opacity"
        >
          <span>{chip.label}</span>
          <X className="h-3.5 w-3.5 shrink-0" strokeWidth={1.75} />
        </button>
      ))}

      <button
        type="button"
        onClick={onResetAll}
        className="px-2 py-1 text-xs font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:underline cursor-pointer transition-colors"
      >
        {t.clearAllFilters}
      </button>
    </div>
  );
}
