"use client";

import React from "react";
import { Info, SlidersHorizontal } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { SearchFilterState } from "@/components/search/searchUrlParams";

export function MobileFilterTriggerButton({
  activeFilterCount,
  onClick,
}: {
  activeFilterCount: number;
  onClick: () => void;
}) {
  const { t } = useApp();

  return (
    <button
      type="button"
      onClick={onClick}
      className="inline-flex lg:hidden h-9 items-center gap-1.5 rounded-full border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 text-xs font-medium text-[var(--text-primary)] cursor-pointer hover:border-[var(--text-primary)] transition-colors"
    >
      <SlidersHorizontal className="h-3.5 w-3.5 text-[var(--accent)]" strokeWidth={1.75} />
      <span>{t.filtersTitle}</span>
      {activeFilterCount > 0 && (
        <span className="font-mono-tabular rounded-full bg-[var(--accent-soft)] px-1.5 py-0.5 text-[10px] font-semibold text-[var(--accent)]">
          {activeFilterCount}
        </span>
      )}
    </button>
  );
}

export function SearchSortSelect({
  id,
  sort,
  hasQuery,
  onChange,
}: {
  id: string;
  sort: SearchFilterState["sort"];
  hasQuery: boolean;
  onChange: (nextSort: SearchFilterState["sort"]) => void;
}) {
  const { t } = useApp();

  return (
    <div className="flex items-center gap-2">
      <label htmlFor={id} className="text-xs font-medium text-[var(--text-muted)]">
        {t.sortLabel}:
      </label>
      <select
        id={id}
        value={sort}
        onChange={(e) => onChange(e.target.value as SearchFilterState["sort"])}
        className="h-9 rounded-full border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 text-xs font-medium text-[var(--text-primary)] cursor-pointer focus:outline-none focus:border-[var(--text-primary)]"
      >
        {hasQuery && <option value="relevance">{t.sortRelevance}</option>}
        <option value="featured">{t.sortFeatured}</option>
        <option value="newest">{t.sortNewest}</option>
        <option value="price_asc">{t.sortPriceAsc}</option>
        <option value="price_desc">{t.sortPriceDesc}</option>
        <option value="rating_desc">{t.sortTopRated}</option>
      </select>
    </div>
  );
}

export function SearchFallbackBanner({
  fallbackUsed,
  offlineUsed,
  loading,
}: {
  fallbackUsed: boolean;
  offlineUsed: boolean;
  loading: boolean;
}) {
  const { t } = useApp();
  if (loading || (!fallbackUsed && !offlineUsed)) {
    return null;
  }

  return (
    <div className="flex items-center gap-2 rounded-[10px] bg-[var(--bg-raised)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)]">
      <Info className="h-4 w-4 shrink-0 text-[var(--accent)]" strokeWidth={1.5} />
      <span>{offlineUsed ? t.offlineFallbackNotice : t.searchFallbackNotice}</span>
    </div>
  );
}
