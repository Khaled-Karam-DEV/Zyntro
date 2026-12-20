"use client";

import React from "react";
import { AdminDailyMetricDto } from "@/lib/adminApi";
import { formatPrice } from "@/lib/format";

export function RevenueChart({
  series,
  currency,
  emptyText,
}: {
  series: AdminDailyMetricDto[];
  currency: string;
  emptyText: string;
}) {
  if (!series || series.length === 0) {
    return (
      <div className="flex h-44 items-center justify-center rounded-[12px] bg-[var(--bg-raised)] text-xs text-[var(--text-muted)]">
        {emptyText}
      </div>
    );
  }

  const maxGmv = Math.max(1, ...series.map((d) => Number(d.gmvEgp) || 0));

  return (
    <div className="space-y-2">
      <div className="flex h-48 items-end gap-1.5 overflow-x-auto rounded-[12px] bg-[var(--bg-canvas)] px-3 pt-4 pb-2" dir="ltr">
        {series.map((point) => {
          const val = Number(point.gmvEgp) || 0;
          const pct = Math.max(val > 0 ? 6 : 2, Math.round((val / maxGmv) * 100));
          const shortDate = point.date.length >= 10 ? point.date.slice(5) : point.date;
          return (
            <div
              key={point.date}
              className="group flex h-full min-w-[20px] flex-1 flex-col items-center justify-end gap-1"
              title={`${point.date}: ${formatPrice(val)} ${currency} (${point.orderCount})`}
            >
              <div className="flex w-full flex-1 items-end">
                <div
                  className={`w-full rounded-t-[6px] transition-opacity ${
                    val > 0 ? "bg-[var(--accent)] group-hover:opacity-85" : "bg-[var(--bg-raised)]"
                  }`}
                  style={{ height: `${pct}%` }}
                />
              </div>
              <span className="font-mono-tabular text-[10px] text-[var(--text-muted)]">
                {shortDate}
              </span>
            </div>
          );
        })}
      </div>
    </div>
  );
}
