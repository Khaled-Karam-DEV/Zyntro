"use client";

import React from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { ArrowRight, Scale, Trash2, X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { MAX_COMPARE_ITEMS, useCompare } from "@/context/CompareContext";
import { sanitizeImageSrc } from "@/lib/format";
import { Button } from "@/components/ui/Button";

export function CompareTray() {
  const pathname = usePathname();
  const { t, locale } = useApp();
  const {
    items,
    removeItem,
    clearAll,
    pendingConflict,
    confirmConflict,
    dismissConflict,
    maxReachedWarning,
    dismissMaxWarning,
    compareHref,
  } = useCompare();

  if (pathname?.startsWith("/compare") || pathname?.startsWith("/admin")) {
    return null;
  }

  if (items.length === 0 && !pendingConflict && !maxReachedWarning) {
    return null;
  }

  const conflictBody = pendingConflict
    ? t.compareConflictBody
        .replace("{current}", pendingConflict.currentCategoryName)
        .replace("{next}", pendingConflict.incoming.categoryName || pendingConflict.incoming.categorySlug)
    : "";

  return (
    <div className="fixed inset-x-0 bottom-4 z-40 px-4 pointer-events-none">
      <div className="mx-auto max-w-4xl space-y-2 pointer-events-auto">
        {maxReachedWarning && (
          <div className="flex items-center justify-between gap-3 rounded-2xl bg-[var(--text-primary)] px-4 py-2.5 text-xs font-medium text-[var(--bg-surface)] shadow-lg">
            <span>{t.compareMaxReached}</span>
            <button
              type="button"
              onClick={dismissMaxWarning}
              aria-label={t.compareCancel}
              className="opacity-75 hover:opacity-100 cursor-pointer"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        )}

        {pendingConflict && (
          <div
            role="alertdialog"
            aria-label={t.compareConflictTitle}
            className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-[var(--bg-surface)] px-4 py-3 shadow-xl ring-1 ring-[var(--border-strong)]"
          >
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-[var(--text-primary)]">
                {t.compareConflictTitle}
              </p>
              <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{conflictBody}</p>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <Button size="sm" variant="secondary" onClick={dismissConflict}>
                {t.compareCancel}
              </Button>
              <Button size="sm" onClick={confirmConflict}>
                {t.compareConflictConfirm}
              </Button>
            </div>
          </div>
        )}

        {items.length > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-[var(--bg-surface)]/95 px-4 py-3 shadow-2xl backdrop-blur-md ring-1 ring-[var(--border-hairline)]">
            <div className="flex items-center gap-2.5 overflow-x-auto min-w-0 flex-1 py-0.5">
              <div className="hidden sm:flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[var(--bg-raised)] text-[var(--accent)]">
                <Scale className="h-4 w-4" strokeWidth={1.75} />
              </div>
              {items.map((item) => {
                const safeImg = sanitizeImageSrc(item.imageUrl, "");
                return (
                  <div
                    key={item.slug}
                    className="group relative flex h-12 items-center gap-2 rounded-xl bg-[var(--bg-raised)] ps-1.5 pe-2.5 shrink-0 max-w-[175px]"
                  >
                    <div className="flex h-9 w-9 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-[var(--bg-surface)]">
                      {safeImg ? (
                        <img
                          src={safeImg}
                          alt={item.name}
                          className="h-full w-full object-contain p-0.5"
                        />
                      ) : (
                        <Scale className="h-4 w-4 text-[var(--text-muted)]" />
                      )}
                    </div>
                    <span className="truncate text-xs font-medium text-[var(--text-primary)]">
                      {item.name}
                    </span>
                    <button
                      type="button"
                      onClick={() => removeItem(item.slug)}
                      aria-label={`${t.compareRemove} ${item.name}`}
                      className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--text-muted)] hover:text-[var(--negative)] cursor-pointer transition-colors"
                    >
                      <X className="h-3 w-3" />
                    </button>
                  </div>
                );
              })}
              {Array.from({ length: Math.max(0, 2 - items.length) }).map((_, idx) => (
                <div
                  key={`empty-${idx}`}
                  className="hidden md:flex h-12 w-28 shrink-0 items-center justify-center rounded-xl border border-dashed border-[var(--border-strong)] text-[11px] text-[var(--text-muted)]"
                >
                  + {t.compareAction}
                </div>
              ))}
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={clearAll}
                className="inline-flex items-center gap-1 rounded-full px-3 py-1.5 text-xs font-medium text-[var(--text-muted)] hover:bg-[var(--bg-raised)] hover:text-[var(--negative)] cursor-pointer transition-colors"
              >
                <Trash2 className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">{t.compareClearAll}</span>
              </button>
              <Link
                href={compareHref}
                className="inline-flex items-center gap-1.5 rounded-full bg-[var(--accent)] px-4 py-2 text-xs font-semibold text-white hover:opacity-90 transition-opacity whitespace-nowrap"
              >
                <span>
                  {t.compareNow} (
                  <span className="font-mono-tabular" dir="ltr">
                    {items.length}/{MAX_COMPARE_ITEMS}
                  </span>
                  )
                </span>
                <ArrowRight
                  className={`h-3.5 w-3.5 ${locale === "ar" ? "rotate-180" : ""}`}
                />
              </Link>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
