"use client";

import React from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useApp } from "@/context/AppContext";

interface SearchPaginationProps {
  page: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}

export function SearchPagination({ page, totalPages, onPageChange }: SearchPaginationProps) {
  const { locale, t } = useApp();
  if (totalPages <= 1) return null;

  const PrevIcon = locale === "ar" ? ChevronRight : ChevronLeft;
  const NextIcon = locale === "ar" ? ChevronLeft : ChevronRight;

  return (
    <div className="mt-8 flex items-center justify-between border-t border-[var(--border-hairline)] pt-6">
      <button
        type="button"
        disabled={page <= 0}
        onClick={() => onPageChange(Math.max(0, page - 1))}
        className="inline-flex items-center gap-1.5 rounded-[8px] bg-[var(--bg-surface)] hover:bg-[var(--bg-raised)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed transition-colors"
      >
        <PrevIcon className="h-4 w-4" strokeWidth={1.5} />
        <span>{t.previousPage}</span>
      </button>

      <span className="font-mono-tabular text-xs font-normal text-[var(--text-secondary)]">
        {t.pageLabel} {page + 1} {t.ofLabel} {totalPages}
      </span>

      <button
        type="button"
        disabled={page + 1 >= totalPages}
        onClick={() => onPageChange(Math.min(totalPages - 1, page + 1))}
        className="inline-flex items-center gap-1.5 rounded-[8px] bg-[var(--bg-surface)] hover:bg-[var(--bg-raised)] px-3.5 py-2 text-xs font-medium text-[var(--text-primary)] disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed transition-colors"
      >
        <span>{t.nextPage}</span>
        <NextIcon className="h-4 w-4" strokeWidth={1.5} />
      </button>
    </div>
  );
}
