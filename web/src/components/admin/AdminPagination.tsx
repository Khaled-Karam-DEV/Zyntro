"use client";

import React from "react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";

interface AdminPaginationProps {
  page: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}

export function AdminPagination({ page, totalPages, onPageChange }: AdminPaginationProps) {
  const { t } = useApp();
  if (totalPages <= 1) return null;
  return (
    <div className="flex items-center justify-between pt-2 text-xs">
      <Button
        size="sm"
        variant="secondary"
        disabled={page <= 0}
        onClick={() => onPageChange(Math.max(0, page - 1))}
      >
        {t.previousPage}
      </Button>
      <span className="font-mono-tabular text-[var(--text-muted)]">
        {t.pageLabel} <bdi dir="ltr">{page + 1} / {totalPages}</bdi>
      </span>
      <Button
        size="sm"
        variant="secondary"
        disabled={page + 1 >= totalPages}
        onClick={() => onPageChange(Math.min(totalPages - 1, page + 1))}
      >
        {t.nextPage}
      </Button>
    </div>
  );
}
