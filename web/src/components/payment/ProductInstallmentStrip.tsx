"use client";

import React, { useEffect, useState } from "react";
import { CreditCard, ChevronRight } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { InstallmentCalculationResponseDto, zyntroApi } from "@/lib/api";
import { formatNumber } from "@/lib/format";
import { InstallmentCalculatorModal } from "@/components/payment/InstallmentCalculatorModal";

interface ProductInstallmentStripProps {
  productSlug: string;
  sku: string | null | undefined;
}

export function ProductInstallmentStrip({ productSlug, sku }: ProductInstallmentStripProps) {
  const { t, locale } = useApp();
  const [data, setData] = useState<InstallmentCalculationResponseDto | null>(null);
  const [modalOpen, setModalOpen] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    zyntroApi
      .getProductInstallments(productSlug, sku, locale, { signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted) {
          setData(res.data ?? null);
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setData(null);
        }
      });
    return () => controller.abort();
  }, [productSlug, sku, locale]);

  if (!data || !data.eligible || data.plans.length === 0 || data.lowestMonthlyAmount == null) {
    return null;
  }

  const zeroMonths = data.maxZeroInterestMonths ?? 0;

  return (
    <>
      <button
        type="button"
        onClick={() => setModalOpen(true)}
        className="w-full min-h-[68px] flex items-center justify-between gap-3 rounded-[12px] bg-gradient-to-l from-[var(--accent-grad-from)] to-[var(--accent-grad-to)] px-4 py-3.5 text-start text-xs hover:opacity-95 transition-opacity cursor-pointer"
      >
        <div className="flex items-center gap-3 min-w-0">
          <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--accent)] shadow-[var(--shadow-sm)]">
            <CreditCard className="h-4 w-4" strokeWidth={1.75} />
          </span>
          <div className="flex flex-wrap items-center gap-x-1.5 gap-y-0.5 text-[var(--text-primary)]">
            <span>{t.installmentFromLabel}</span>
            <span className="font-mono-tabular font-bold" dir="ltr">
              {formatNumber(data.lowestMonthlyAmount, 2)} {t.installmentPerMonth}
            </span>
            {zeroMonths > 0 && (
              <>
                <span className="text-[var(--text-muted)]">•</span>
                <span className="font-medium text-[var(--positive)]">
                  {t.installmentZeroInterestUpTo.replace("{months}", String(zeroMonths))}
                </span>
              </>
            )}
          </div>
        </div>
        <span className="inline-flex shrink-0 items-center gap-0.5 font-semibold text-[var(--accent)]">
          {t.installmentCheckPlans}
          <ChevronRight className="h-4 w-4 rtl:rotate-180" strokeWidth={2} />
        </span>
      </button>

      <InstallmentCalculatorModal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        data={data}
      />
    </>
  );
}
