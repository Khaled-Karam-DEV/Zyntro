"use client";

import React, { useEffect, useRef, useState } from "react";
import { Check, Loader2, Plus, Search, X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import {
  CompareCategoryGroup,
  MAX_COMPARE_ITEMS,
  useCompare,
} from "@/context/CompareContext";
import { zyntroApi } from "@/lib/api";
import { formatPrice, sanitizeImageSrc } from "@/lib/format";

export interface ModalCandidate {
  id: string;
  slug: string;
  name: string;
  brandName: string;
  categoryName: string;
  categorySlug: string;
  primaryImageUrl: string | null;
  minPrice: number;
}

interface AddCompareProductModalProps {
  open: boolean;
  existingSlugs: string[];
  activeGroup?: CompareCategoryGroup | null;
  onClose: () => void;
  onSelect: (candidate: ModalCandidate) => void;
}

export function AddCompareProductModal({
  open,
  existingSlugs,
  activeGroup,
  onClose,
  onSelect,
}: AddCompareProductModalProps) {
  const { locale, t } = useApp();
  const { resolveCompareGroup } = useCompare();
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<ModalCandidate[]>([]);
  const [loading, setLoading] = useState(false);
  const inputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!open) {
      setQuery("");
      setResults([]);
      setLoading(false);
      return;
    }
    const focusTimer = setTimeout(() => inputRef.current?.focus(), 40);
    return () => clearTimeout(focusTimer);
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const trimmed = query.trim();

    if (!activeGroup && trimmed.length < 1) {
      setResults([]);
      setLoading(false);
      return;
    }

    const controller = new AbortController();
    const delay = activeGroup && trimmed.length === 0 ? 0 : 200;
    const timer = setTimeout(() => {
      setLoading(true);
      if (activeGroup) {
        zyntroApi
          .searchProducts(
            {
              q: trimmed || undefined,
              category: activeGroup.groupCategorySlug || undefined,
              locale,
              size: 16,
            },
            { signal: controller.signal }
          )
          .then((res) => {
            if (controller.signal.aborted) return;
            const rawItems = res.data?.items ?? [];
            const compatible = rawItems
              .filter(
                (card) =>
                  resolveCompareGroup(card.categorySlug, card.categoryName).groupKey ===
                  activeGroup.groupKey
              )
              .map((card) => ({
                id: card.id,
                slug: card.slug,
                name: card.name,
                brandName: card.brandName,
                categoryName: card.categoryName,
                categorySlug: card.categorySlug,
                primaryImageUrl: card.primaryImageUrl,
                minPrice: card.minPrice,
              }));
            setResults(compatible);
          })
          .catch(() => {
            if (!controller.signal.aborted) {
              setResults([]);
            }
          })
          .finally(() => {
            if (!controller.signal.aborted) {
              setLoading(false);
            }
          });
      } else {
        zyntroApi
          .searchSuggest({ q: trimmed, locale, limit: 8 }, { signal: controller.signal })
          .then((res) => {
            if (!controller.signal.aborted && res.data) {
              setResults(
                (res.data.products ?? []).map((p) => ({
                  id: p.id,
                  slug: p.slug,
                  name: p.name,
                  brandName: p.brandName,
                  categoryName: p.categoryName,
                  categorySlug: "",
                  primaryImageUrl: p.primaryImageUrl,
                  minPrice: p.minPrice,
                }))
              );
            }
          })
          .catch(() => {
            if (!controller.signal.aborted) {
              setResults([]);
            }
          })
          .finally(() => {
            if (!controller.signal.aborted) {
              setLoading(false);
            }
          });
      }
    }, delay);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, locale, open, activeGroup, resolveCompareGroup]);

  if (!open) return null;

  const existingSet = new Set(existingSlugs.map((s) => s.toLowerCase()));
  const limitReached = existingSet.size >= MAX_COMPARE_ITEMS;

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center bg-black/50 p-4 pt-20 backdrop-blur-xs">
      <div
        role="dialog"
        aria-modal="true"
        aria-label={t.compareAddProduct}
        className="w-full max-w-lg overflow-hidden rounded-2xl bg-[var(--bg-surface)] shadow-2xl ring-1 ring-[var(--border-hairline)]"
      >
        <div className="flex items-center gap-3 border-b border-[var(--border-hairline)] px-4 py-3">
          <Search className="h-4 w-4 text-[var(--text-muted)] shrink-0" />
          <input
            ref={inputRef}
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={
              activeGroup?.groupLabel
                ? `${t.compareSearchPlaceholder} (${activeGroup.groupLabel})`
                : t.compareSearchPlaceholder
            }
            className="w-full bg-transparent text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none"
          />
          <span
            className="font-mono-tabular text-[11px] font-medium text-[var(--text-muted)] shrink-0"
            dir="ltr"
          >
            {existingSet.size}/{MAX_COMPARE_ITEMS}
          </span>
          {loading && <Loader2 className="h-4 w-4 animate-spin text-[var(--accent)] shrink-0" />}
          <button
            type="button"
            onClick={onClose}
            aria-label={t.compareCancel}
            className="rounded-full p-1 text-[var(--text-muted)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)] cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {activeGroup?.groupLabel && (
          <div className="flex items-center justify-between border-b border-[var(--border-hairline)] bg-[var(--bg-raised)] px-4 py-2 text-xs text-[var(--text-secondary)]">
            <span>
              {locale === "ar"
                ? `عرض منتجات ${activeGroup.groupLabel} المتوافقة للمقارنة فقط`
                : `Showing compatible ${activeGroup.groupLabel} products only`}
            </span>
          </div>
        )}

        {limitReached && (
          <div className="border-b border-[var(--border-hairline)] bg-[var(--bg-raised)] px-4 py-2 text-xs font-medium text-[var(--text-secondary)]">
            {t.compareMaxReached}
          </div>
        )}

        <div className="max-h-80 overflow-y-auto p-2">
          {!activeGroup && query.trim().length === 0 ? (
            <p className="px-3 py-8 text-center text-xs text-[var(--text-muted)]">
              {t.compareSearchPlaceholder}
            </p>
          ) : !loading && results.length === 0 ? (
            <p className="px-3 py-8 text-center text-xs text-[var(--text-muted)]">
              {t.compareNoSuggestions}
            </p>
          ) : (
            <ul className="space-y-1">
              {results.map((item) => {
                const alreadyAdded = existingSet.has(item.slug.toLowerCase());
                const disabled = alreadyAdded || limitReached;
                const safeImg = sanitizeImageSrc(item.primaryImageUrl, "");
                return (
                  <li key={item.id}>
                    <button
                      type="button"
                      disabled={disabled}
                      onClick={() => onSelect(item)}
                      className={`flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-start transition-colors ${
                        disabled
                          ? "opacity-60 cursor-not-allowed"
                          : "hover:bg-[var(--bg-raised)] cursor-pointer"
                      }`}
                    >
                      <div className="flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-[var(--bg-raised)]">
                        {safeImg ? (
                          <img
                            src={safeImg}
                            alt={item.name}
                            className="h-full w-full object-contain p-1"
                          />
                        ) : (
                          <Search className="h-4 w-4 text-[var(--text-muted)]" />
                        )}
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-medium text-[var(--text-primary)]">
                          {item.name}
                        </p>
                        <p className="mt-0.5 truncate text-xs text-[var(--text-muted)]">
                          {item.brandName} · {item.categoryName}
                        </p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <span
                          className="font-mono-tabular text-xs font-semibold text-[var(--text-primary)]"
                          dir="ltr"
                        >
                          {formatPrice(item.minPrice)} {t.currency}
                        </span>
                        {alreadyAdded ? (
                          <span className="flex h-7 w-7 items-center justify-center rounded-full bg-[var(--accent)] text-white">
                            <Check className="h-3.5 w-3.5" />
                          </span>
                        ) : !limitReached ? (
                          <span className="flex h-7 w-7 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--accent)]">
                            <Plus className="h-3.5 w-3.5" />
                          </span>
                        ) : null}
                      </div>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
