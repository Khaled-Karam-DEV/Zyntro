"use client";

import React, { useEffect, useState } from "react";
import { Check, ChevronDown, Star, X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { FacetOption, SearchFacets, SearchResolvedCategory, SpecFacet } from "@/lib/api";
import { formatNumber, formatPrice } from "@/lib/format";
import { Button } from "@/components/ui/Button";
import { countActiveFilters, SearchFilterState } from "./searchUrlParams";

interface DynamicFilterSidebarProps {
  facets: SearchFacets | null;
  resolvedCategory: SearchResolvedCategory | null;
  filterState: SearchFilterState;
  onUpdateFilters: (updater: (prev: SearchFilterState) => SearchFilterState) => void;
  onResetAll: () => void;
  showCategoriesSection?: boolean;
  includeCategoryInCount?: boolean;
  totalItems: number;
  mobileOpen: boolean;
  onMobileClose: () => void;
}

function FilterSection({
  title,
  badge,
  defaultOpen = true,
  children,
}: {
  title: string;
  badge?: string | null;
  defaultOpen?: boolean;
  children: React.ReactNode;
}) {
  const [open, setOpen] = useState(defaultOpen);

  return (
    <section className="border-b border-[var(--border-hairline)] py-4 last:border-b-0">
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-expanded={open}
        className="flex w-full items-center justify-between gap-2 text-start cursor-pointer group"
      >
        <span className="flex items-center gap-1.5 text-xs font-semibold text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors">
          <span>{title}</span>
          {badge && (
            <span className="font-normal text-[11px] text-[var(--text-muted)]">({badge})</span>
          )}
        </span>
        <ChevronDown
          className={`h-3.5 w-3.5 shrink-0 text-[var(--text-muted)] transition-transform duration-150 ${
            open ? "rotate-180" : ""
          }`}
          strokeWidth={1.5}
        />
      </button>
      {open && <div className="mt-3">{children}</div>}
    </section>
  );
}

function FacetCheckboxList({
  options,
  selectedValues,
  onToggle,
}: {
  options: FacetOption[];
  selectedValues: string[];
  onToggle: (value: string) => void;
}) {
  const { t } = useApp();
  const [expanded, setExpanded] = useState(false);
  const maxVisible = 8;
  const hasMore = options.length > maxVisible;
  const visible = expanded ? options : options.slice(0, maxVisible);

  return (
    <div className="space-y-1.5">
      {visible.map((opt) => {
        const checked = selectedValues.includes(opt.value);
        const disabledLook = opt.count === 0 && !checked;
        return (
          <label
            key={opt.value}
            className={`flex items-center justify-between gap-2 rounded-[8px] px-2 py-1.5 text-xs cursor-pointer transition-colors ${
              checked
                ? "bg-[var(--accent-soft)] text-[var(--text-primary)]"
                : "hover:bg-[var(--bg-raised)] text-[var(--text-secondary)]"
            } ${disabledLook ? "opacity-55" : ""}`}
          >
            <span className="flex min-w-0 items-center gap-2">
              <input
                type="checkbox"
                checked={checked}
                onChange={() => onToggle(opt.value)}
                className="sr-only"
              />
              <span
                className={`flex h-4 w-4 shrink-0 items-center justify-center rounded-[4px] border transition-colors ${
                  checked
                    ? "border-[var(--accent)] bg-[var(--accent)] text-[var(--accent-ink)]"
                    : "border-[var(--border-strong)] bg-[var(--bg-surface)]"
                }`}
              >
                {checked && <Check className="h-3 w-3" strokeWidth={2.5} />}
              </span>
              <span className={`truncate ${checked ? "font-medium" : "font-normal"}`}>
                {opt.label}
              </span>
            </span>
            <span className="font-mono-tabular shrink-0 text-[11px] text-[var(--text-muted)]">
              {formatNumber(opt.count)}
            </span>
          </label>
        );
      })}
      {hasMore && (
        <button
          type="button"
          onClick={() => setExpanded((prev) => !prev)}
          className="px-2 pt-1 text-[11px] font-medium text-[var(--accent)] hover:underline cursor-pointer"
        >
          {expanded ? t.showLess : `${t.showMore} (${options.length - maxVisible})`}
        </button>
      )}
    </div>
  );
}

function NumericRangeInputs({
  selectedMin,
  selectedMax,
  boundMin,
  boundMax,
  unit,
  minAllowed,
  formatValue,
  onApply,
}: {
  selectedMin: number | null;
  selectedMax: number | null;
  boundMin: number | null;
  boundMax: number | null;
  unit?: string | null;
  minAllowed?: number;
  formatValue: (v: number) => string;
  onApply: (min: number | null, max: number | null) => void;
}) {
  const { t } = useApp();
  const [minDraft, setMinDraft] = useState(selectedMin !== null ? String(selectedMin) : "");
  const [maxDraft, setMaxDraft] = useState(selectedMax !== null ? String(selectedMax) : "");

  useEffect(() => {
    setMinDraft(selectedMin !== null ? String(selectedMin) : "");
    setMaxDraft(selectedMax !== null ? String(selectedMax) : "");
  }, [selectedMin, selectedMax]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const rawMin = minDraft.trim();
    const rawMax = maxDraft.trim();
    let parsedMin = rawMin ? Number(rawMin) : null;
    let parsedMax = rawMax ? Number(rawMax) : null;

    if (parsedMin !== null && (!Number.isFinite(parsedMin) || (minAllowed !== undefined && parsedMin < minAllowed))) {
      parsedMin = null;
    }
    if (parsedMax !== null && (!Number.isFinite(parsedMax) || (minAllowed !== undefined && parsedMax < minAllowed))) {
      parsedMax = null;
    }
    if (parsedMin !== null && parsedMax !== null && parsedMin > parsedMax) {
      [parsedMin, parsedMax] = [parsedMax, parsedMin];
    }
    onApply(parsedMin, parsedMax);
  };

  const hasBounds = boundMin !== null || boundMax !== null;

  return (
    <form onSubmit={handleSubmit} className="space-y-2">
      <div className="grid grid-cols-2 gap-2">
        <input
          type="number"
          step="any"
          min={minAllowed}
          value={minDraft}
          onChange={(e) => setMinDraft(e.target.value)}
          placeholder={t.minPriceLabel}
          aria-label={t.minPriceLabel}
          dir="ltr"
          className="font-mono-tabular h-9 w-full rounded-full border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--text-primary)]"
        />
        <input
          type="number"
          step="any"
          min={minAllowed}
          value={maxDraft}
          onChange={(e) => setMaxDraft(e.target.value)}
          placeholder={t.maxPriceLabel}
          aria-label={t.maxPriceLabel}
          dir="ltr"
          className="font-mono-tabular h-9 w-full rounded-full border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-3.5 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--text-primary)]"
        />
      </div>

      <div className="flex items-center justify-between gap-2">
        {hasBounds ? (
          <span className="font-mono-tabular text-[11px] text-[var(--text-muted)] truncate" dir="ltr">
            {boundMin !== null ? formatValue(boundMin) : "0"} –{" "}
            {boundMax !== null ? formatValue(boundMax) : "∞"}
            {unit ? ` ${unit}` : ""}
          </span>
        ) : (
          <span />
        )}
        <Button type="submit" size="sm" variant="secondary" className="h-7 px-2.5 text-[11px] shrink-0">
          {t.applyFilter}
        </Button>
      </div>
    </form>
  );
}

function toggleArrayValue(list: string[], value: string, maxItems = 20): string[] {
  if (list.includes(value)) {
    return list.filter((item) => item !== value);
  }
  if (list.length >= maxItems) return list;
  return [...list, value];
}

function SpecFacetControl({
  spec,
  filterState,
  onUpdateFilters,
}: {
  spec: SpecFacet;
  filterState: SearchFilterState;
  onUpdateFilters: (updater: (prev: SearchFilterState) => SearchFilterState) => void;
}) {
  const { t } = useApp();
  const selectedValues = filterState.specValues[spec.key] ?? [];
  const selectedMin = filterState.specMin[spec.key] ?? null;
  const selectedMax = filterState.specMax[spec.key] ?? null;

  const toggleSpecVal = (val: string) => {
    onUpdateFilters((prev) => {
      const current = prev.specValues[spec.key] ?? [];
      const nextList = toggleArrayValue(current, val);
      const nextSpecValues = { ...prev.specValues };
      if (nextList.length > 0) {
        nextSpecValues[spec.key] = nextList;
      } else {
        delete nextSpecValues[spec.key];
      }
      return { ...prev, specValues: nextSpecValues, page: 0 };
    });
  };

  if (spec.dataType === "BOOLEAN") {
    const trueOpt = spec.options.find((o) => o.value === "true");
    const isYesSelected = selectedValues.includes("true");
    return (
      <div className="space-y-1.5">
        <label
          className={`flex items-center justify-between gap-2 rounded-[8px] px-2 py-1.5 text-xs cursor-pointer transition-colors ${
            isYesSelected
              ? "bg-[var(--accent-soft)] text-[var(--text-primary)]"
              : "hover:bg-[var(--bg-raised)] text-[var(--text-secondary)]"
          }`}
        >
          <span className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={isYesSelected}
              onChange={() => toggleSpecVal("true")}
              className="sr-only"
            />
            <span
              className={`relative inline-flex h-4 w-7 shrink-0 items-center rounded-full transition-colors ${
                isYesSelected ? "bg-[var(--accent)]" : "bg-[var(--border-strong)]"
              }`}
            >
              <span
                className={`inline-block h-3 w-3 rounded-full bg-white transition-transform ${
                  isYesSelected ? "translate-x-3.5 rtl:-translate-x-3.5" : "translate-x-0.5 rtl:-translate-x-0.5"
                }`}
              />
            </span>
            <span className={isYesSelected ? "font-medium" : "font-normal"}>{t.yesOnly}</span>
          </span>
          {trueOpt && (
            <span className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
              {formatNumber(trueOpt.count)}
            </span>
          )}
        </label>
      </div>
    );
  }

  if (spec.dataType === "NUMBER") {
    const showRange =
      spec.minValue !== null ||
      spec.maxValue !== null ||
      selectedMin !== null ||
      selectedMax !== null ||
      spec.options.length === 0;

    return (
      <div className="space-y-3">
        {spec.options.length > 0 && (
          <FacetCheckboxList
            options={spec.options}
            selectedValues={selectedValues}
            onToggle={toggleSpecVal}
          />
        )}
        {showRange && (
          <NumericRangeInputs
            selectedMin={selectedMin}
            selectedMax={selectedMax}
            boundMin={spec.minValue}
            boundMax={spec.maxValue}
            unit={spec.unit}
            formatValue={(v) => formatNumber(v)}
            onApply={(min, max) => {
              onUpdateFilters((prev) => {
                const nextSpecMin = { ...prev.specMin };
                const nextSpecMax = { ...prev.specMax };
                if (min !== null) nextSpecMin[spec.key] = min;
                else delete nextSpecMin[spec.key];
                if (max !== null) nextSpecMax[spec.key] = max;
                else delete nextSpecMax[spec.key];
                return { ...prev, specMin: nextSpecMin, specMax: nextSpecMax, page: 0 };
              });
            }}
          />
        )}
      </div>
    );
  }

  if (spec.options.length === 0) return null;

  return (
    <FacetCheckboxList
      options={spec.options}
      selectedValues={selectedValues}
      onToggle={toggleSpecVal}
    />
  );
}

function SidebarContent({
  facets,
  resolvedCategory,
  filterState,
  onUpdateFilters,
  onResetAll,
  showCategoriesSection = true,
  includeCategoryInCount = true,
}: Omit<DynamicFilterSidebarProps, "totalItems" | "mobileOpen" | "onMobileClose">) {
  const { t } = useApp();
  const activeCount = countActiveFilters(filterState, includeCategoryInCount);

  const categoryOptions = facets?.categories ?? [];
  const brandOptions = facets?.brands ?? [];
  const specFacets = (facets?.specs ?? []).filter(
    (spec) =>
      spec.dataType === "BOOLEAN" ||
      spec.dataType === "NUMBER" ||
      spec.options.length > 0
  );

  const getIndentClass = (level: number | null) => {
    if (level === 2) return "ps-4";
    if (level !== null && level >= 3) return "ps-7";
    return "";
  };

  return (
    <div>
      <div className="flex items-center justify-between border-b border-[var(--border-hairline)] pb-3.5">
        <div className="flex items-center gap-2">
          <span className="font-display text-base font-extrabold text-[var(--text-primary)]">
            {t.filtersTitle}
          </span>
          {activeCount > 0 && (
            <span className="font-mono-tabular rounded-full bg-[var(--accent-soft)] px-2 py-0.5 text-[11px] font-semibold text-[var(--accent)]">
              {activeCount}
            </span>
          )}
        </div>
        <button
          type="button"
          onClick={onResetAll}
          disabled={activeCount === 0}
          className="rounded-full bg-[var(--bg-raised)] px-3 py-1 text-xs font-medium text-[var(--text-primary)] hover:bg-[var(--border-hairline)] cursor-pointer transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
        >
          {t.clearAllFilters}
        </button>
      </div>

      {showCategoriesSection && categoryOptions.length > 0 && (
        <FilterSection
          title={filterState.category ? t.filterSubcategories : t.filterCategories}
          defaultOpen
        >
          <div className="space-y-1">
            {categoryOptions.map((cat) => {
              const selected = filterState.category === cat.value || cat.selected;
              return (
                <button
                  key={cat.value}
                  type="button"
                  onClick={() =>
                    onUpdateFilters((prev) => ({
                      ...prev,
                      category: prev.category === cat.value ? null : cat.value,
                      specValues: {},
                      specMin: {},
                      specMax: {},
                      page: 0,
                    }))
                  }
                  className={`flex w-full items-center justify-between gap-2 rounded-[8px] px-2 py-1.5 text-start text-xs cursor-pointer transition-colors ${getIndentClass(
                    cat.level
                  )} ${
                    selected
                      ? "bg-[var(--accent-soft)] font-medium text-[var(--accent)]"
                      : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
                  }`}
                >
                  <span className="truncate">{cat.label}</span>
                  <span className="font-mono-tabular shrink-0 text-[11px] text-[var(--text-muted)]">
                    {formatNumber(cat.count)}
                  </span>
                </button>
              );
            })}
          </div>
        </FilterSection>
      )}

      {resolvedCategory?.hasMixedChildTemplates && specFacets.length === 0 && (
        <div className="my-3 rounded-[10px] bg-[var(--bg-raised)] px-3 py-2.5 text-xs text-[var(--text-secondary)]">
          {t.selectSubcategoryForSpecs}
        </div>
      )}

      {brandOptions.length > 0 && (
        <FilterSection title={t.filterBrands} defaultOpen>
          <FacetCheckboxList
            options={brandOptions}
            selectedValues={filterState.brands}
            onToggle={(slug) =>
              onUpdateFilters((prev) => ({
                ...prev,
                brands: toggleArrayValue(prev.brands, slug, 20),
                page: 0,
              }))
            }
          />
        </FilterSection>
      )}

      <FilterSection title={t.priceRangeTitle} badge={t.currency} defaultOpen>
        <NumericRangeInputs
          selectedMin={filterState.minPrice}
          selectedMax={filterState.maxPrice}
          boundMin={facets?.priceRange.min ?? null}
          boundMax={facets?.priceRange.max ?? null}
          unit={t.currency}
          minAllowed={0}
          formatValue={(v) => formatPrice(v)}
          onApply={(min, max) =>
            onUpdateFilters((prev) => ({
              ...prev,
              minPrice: min,
              maxPrice: max,
              page: 0,
            }))
          }
        />
      </FilterSection>

      <FilterSection title={t.availabilityTitle} defaultOpen>
        <div className="space-y-1.5">
          <label
            className={`flex items-center justify-between gap-2 rounded-[8px] px-2 py-1.5 text-xs cursor-pointer transition-colors ${
              filterState.inStock
                ? "bg-[var(--accent-soft)] text-[var(--text-primary)]"
                : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)]"
            }`}
          >
            <span className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={filterState.inStock}
                onChange={() =>
                  onUpdateFilters((prev) => ({
                    ...prev,
                    inStock: !prev.inStock,
                    page: 0,
                  }))
                }
                className="sr-only"
              />
              <span
                className={`flex h-4 w-4 shrink-0 items-center justify-center rounded-[4px] border transition-colors ${
                  filterState.inStock
                    ? "border-[var(--accent)] bg-[var(--accent)] text-[var(--accent-ink)]"
                    : "border-[var(--border-strong)] bg-[var(--bg-surface)]"
                }`}
              >
                {filterState.inStock && <Check className="h-3 w-3" strokeWidth={2.5} />}
              </span>
              <span className={filterState.inStock ? "font-medium" : "font-normal"}>
                {t.inStockOnly}
              </span>
            </span>
            {facets && (
              <span className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
                {formatNumber(facets.inStockCount)}
              </span>
            )}
          </label>

          <label
            className={`flex items-center justify-between gap-2 rounded-[8px] px-2 py-1.5 text-xs cursor-pointer transition-colors ${
              filterState.discounted
                ? "bg-[var(--accent-soft)] text-[var(--text-primary)]"
                : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)]"
            }`}
          >
            <span className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={filterState.discounted}
                onChange={() =>
                  onUpdateFilters((prev) => ({
                    ...prev,
                    discounted: !prev.discounted,
                    page: 0,
                  }))
                }
                className="sr-only"
              />
              <span
                className={`flex h-4 w-4 shrink-0 items-center justify-center rounded-[4px] border transition-colors ${
                  filterState.discounted
                    ? "border-[var(--accent)] bg-[var(--accent)] text-[var(--accent-ink)]"
                    : "border-[var(--border-strong)] bg-[var(--bg-surface)]"
                }`}
              >
                {filterState.discounted && <Check className="h-3 w-3" strokeWidth={2.5} />}
              </span>
              <span className={filterState.discounted ? "font-medium" : "font-normal"}>
                {t.onSaleOnly}
              </span>
            </span>
            {facets && (
              <span className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
                {formatNumber(facets.discountedCount)}
              </span>
            )}
          </label>
        </div>
      </FilterSection>

      <FilterSection title={t.ratingTitle} defaultOpen>
        <div className="flex flex-wrap gap-2">
          {[4, 3].map((stars) => {
            const active = filterState.minRating === stars;
            return (
              <button
                key={stars}
                type="button"
                onClick={() =>
                  onUpdateFilters((prev) => ({
                    ...prev,
                    minRating: prev.minRating === stars ? null : stars,
                    page: 0,
                  }))
                }
                className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-medium cursor-pointer transition-colors ${
                  active
                    ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                    : "border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--text-primary)]"
                }`}
              >
                <Star className="h-3.5 w-3.5 fill-[var(--accent)] text-[var(--accent)]" strokeWidth={1.5} />
                <span className="font-mono-tabular" dir="ltr">
                  {stars}+
                </span>
                <span>{t.ratingAndUp}</span>
              </button>
            );
          })}
        </div>
      </FilterSection>

      {specFacets.length > 0 && (
        <div className="pt-2">
          <div className="mb-1 flex items-center justify-between gap-2 pt-2">
            <span className="text-[11px] font-semibold text-[var(--text-muted)]">
              {t.specificationsFilterTitle}
            </span>
            {resolvedCategory?.specTemplateName && (
              <span className="truncate text-[11px] text-[var(--text-muted)]">
                {resolvedCategory.specTemplateName}
              </span>
            )}
          </div>
          {specFacets.map((spec) => (
            <FilterSection
              key={spec.key}
              title={spec.label}
              badge={spec.unit}
              defaultOpen
            >
              <SpecFacetControl
                spec={spec}
                filterState={filterState}
                onUpdateFilters={onUpdateFilters}
              />
            </FilterSection>
          ))}
        </div>
      )}
    </div>
  );
}

export function DynamicFilterSidebar(props: DynamicFilterSidebarProps) {
  const { t } = useApp();
  const { mobileOpen, onMobileClose, totalItems, onResetAll } = props;

  useEffect(() => {
    if (!mobileOpen) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onMobileClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener("keydown", onKeyDown);
    };
  }, [mobileOpen, onMobileClose]);

  return (
    <>
      {/* Desktop Sticky Sidebar */}
      <aside className="hidden lg:block w-[242px] shrink-0 self-start sticky top-28 max-h-[calc(100vh-8rem)] overflow-y-auto bg-[var(--bg-surface)] pe-2">
        <SidebarContent {...props} />
      </aside>

      {/* Mobile Slide-Over Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden" role="dialog" aria-modal="true" aria-label={t.filtersTitle}>
          <div
            className="fixed inset-0 bg-black/45"
            onClick={onMobileClose}
            aria-hidden="true"
          />
          <div className="fixed inset-y-0 start-0 flex w-[88vw] max-w-sm flex-col bg-[var(--bg-surface)] shadow-[var(--shadow-md)]">
            <div className="flex items-center justify-between border-b border-[var(--border-hairline)] px-4 py-3">
              <span className="text-sm font-semibold text-[var(--text-primary)]">{t.filtersTitle}</span>
              <button
                type="button"
                onClick={onMobileClose}
                aria-label={t.closeFiltersLabel}
                className="flex h-8 w-8 items-center justify-center rounded-[8px] bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer"
              >
                <X className="h-4 w-4" strokeWidth={1.5} />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto px-4 py-3">
              <SidebarContent {...props} />
            </div>

            <div className="flex items-center gap-2 border-t border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 py-3">
              <Button
                type="button"
                variant="secondary"
                size="md"
                onClick={() => {
                  onResetAll();
                  onMobileClose();
                }}
                className="flex-1"
              >
                {t.resetFilters}
              </Button>
              <Button
                type="button"
                variant="primary"
                size="md"
                onClick={onMobileClose}
                className="flex-1"
              >
                {t.viewResults} ({formatNumber(totalItems)})
              </Button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
