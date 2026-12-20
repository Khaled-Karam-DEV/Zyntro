"use client";

import React, { useMemo, useState } from "react";
import { X, Percent, Landmark, Wallet } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { InstallmentCalculationResponseDto } from "@/lib/api";
import { formatNumber } from "@/lib/format";
import { Badge } from "@/components/ui/Badge";

interface InstallmentCalculatorModalProps {
  open: boolean;
  onClose: () => void;
  data: InstallmentCalculationResponseDto | null;
}

const TENURE_FILTERS = [3, 6, 12, 18, 24, 36] as const;

export function InstallmentCalculatorModal({
  open,
  onClose,
  data,
}: InstallmentCalculatorModalProps) {
  const { t } = useApp();
  const [selectedTenure, setSelectedTenure] = useState<number | "ALL">("ALL");
  const [zeroOnly, setZeroOnly] = useState(false);

  const filteredPlans = useMemo(() => {
    const plans = data?.plans ?? [];
    return plans.filter((p) => {
      if (selectedTenure !== "ALL" && p.tenureMonths !== selectedTenure) return false;
      if (zeroOnly && !p.zeroInterest) return false;
      return true;
    });
  }, [data, selectedTenure, zeroOnly]);

  if (!open || !data) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/45 p-0 sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label={t.installmentModalTitle}
      onClick={onClose}
    >
      <div
        className="w-full max-w-2xl max-h-[88vh] flex flex-col rounded-t-[20px] sm:rounded-[20px] bg-[var(--bg-surface)] text-[var(--text-primary)] border border-[var(--border-hairline)] overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-[var(--border-hairline)] px-5 py-4">
          <div>
            <h2 className="text-base font-bold">{t.installmentModalTitle}</h2>
            <p className="mt-0.5 text-xs text-[var(--text-secondary)]">
              {t.installmentPrincipalLabel}:{" "}
              <span className="font-mono-tabular font-semibold text-[var(--text-primary)]" dir="ltr">
                {formatNumber(data.principalAmount, 2)} {data.currency}
              </span>
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t.addressesCancelAction}
            className="flex h-8 w-8 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-5 py-3">
          <div className="flex flex-wrap items-center gap-1.5">
            <button
              type="button"
              onClick={() => setSelectedTenure("ALL")}
              className={`rounded-full px-3 py-1 text-xs font-semibold transition-colors cursor-pointer ${
                selectedTenure === "ALL"
                  ? "bg-[var(--accent)] text-white"
                  : "bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              {t.installmentAllTenures}
            </button>
            {TENURE_FILTERS.map((m) => (
              <button
                key={m}
                type="button"
                onClick={() => setSelectedTenure(m)}
                dir="ltr"
                className={`font-mono-tabular rounded-full px-3 py-1 text-xs font-semibold transition-colors cursor-pointer ${
                  selectedTenure === m
                    ? "bg-[var(--accent)] text-white"
                    : "bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                }`}
              >
                {m}
                {t.installmentTenureSuffix}
              </button>
            ))}
          </div>

          <label className="inline-flex items-center gap-2 text-xs font-medium cursor-pointer select-none">
            <input
              type="checkbox"
              checked={zeroOnly}
              onChange={(e) => setZeroOnly(e.target.checked)}
              className="h-4 w-4 accent-[var(--accent)] rounded"
            />
            <span className="inline-flex items-center gap-1">
              <Percent className="h-3.5 w-3.5 text-[var(--positive)]" />
              {t.installmentZeroOnly}
            </span>
          </label>
        </div>

        <div className="flex-1 overflow-y-auto p-5 space-y-3">
          {filteredPlans.length === 0 ? (
            <div className="rounded-[12px] bg-[var(--bg-raised)] p-8 text-center text-sm text-[var(--text-secondary)]">
              {t.installmentNoPlans}
            </div>
          ) : (
            filteredPlans.map((plan) => (
              <div
                key={plan.planCode}
                className="rounded-[14px] bg-[var(--bg-raised)] p-4 space-y-3"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="flex h-8 w-8 items-center justify-center rounded-[10px] bg-[var(--bg-surface)] text-[var(--accent)]">
                      {plan.providerType === "BANK" ? (
                        <Landmark className="h-4 w-4" />
                      ) : (
                        <Wallet className="h-4 w-4" />
                      )}
                    </span>
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="text-sm font-bold">{plan.providerName}</span>
                        <Badge variant="neutral" className="rounded-full bg-[var(--bg-surface)] px-2 py-0.5 text-[10px]">
                          {plan.providerType === "BANK"
                            ? t.installmentBankBadge
                            : t.installmentBnplBadge}
                        </Badge>
                        {plan.zeroInterest && (
                          <Badge variant="positive" className="rounded-full bg-[var(--bg-surface)] px-2 py-0.5 text-[10px]">
                            {t.installmentZeroBadge}
                          </Badge>
                        )}
                      </div>
                      <p className="font-mono-tabular text-[11px] text-[var(--text-muted)]" dir="ltr">
                        {plan.tenureMonths}m · {formatNumber(plan.annualInterestRate, 2)}% APR
                      </p>
                    </div>
                  </div>

                  <div className="text-end">
                    <p className="text-[11px] text-[var(--text-muted)]">{t.installmentMonthly}</p>
                    <p className="font-mono-tabular text-base font-bold text-[var(--accent)]" dir="ltr">
                      {formatNumber(plan.monthlyAmount, 2)} {t.installmentPerMonth}
                    </p>
                  </div>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 border-t border-[var(--border-hairline)] pt-2.5 text-xs">
                  <div>
                    <p className="text-[11px] text-[var(--text-muted)]">{t.installmentDownPayment}</p>
                    <p className="font-mono-tabular font-semibold" dir="ltr">
                      {formatNumber(plan.downPayment, 2)} {data.currency}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] text-[var(--text-muted)]">{t.installmentAdminFee}</p>
                    <p className="font-mono-tabular font-semibold" dir="ltr">
                      {formatNumber(plan.adminFee, 2)} {data.currency}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] text-[var(--text-muted)]">{t.installmentInterest}</p>
                    <p className="font-mono-tabular font-semibold" dir="ltr">
                      {formatNumber(plan.interestTotal, 2)} {data.currency}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] text-[var(--text-muted)]">{t.installmentTotalPayable}</p>
                    <p className="font-mono-tabular font-semibold" dir="ltr">
                      {formatNumber(plan.totalPayable, 2)} {data.currency}
                    </p>
                  </div>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
