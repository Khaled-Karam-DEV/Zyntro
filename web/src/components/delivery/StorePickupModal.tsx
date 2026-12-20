"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import { Clock, MapPin, Phone, Store, X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { PickupStore, PickupStoresResponse, zyntroApi } from "@/lib/api";

interface StorePickupModalProps {
  open: boolean;
  onClose: () => void;
  productSlug: string;
  sku?: string | null;
  defaultGovernorateCode?: string | null;
}

export function StorePickupModal({
  open,
  onClose,
  productSlug,
  sku,
  defaultGovernorateCode,
}: StorePickupModalProps) {
  const { locale, t } = useApp();
  const [data, setData] = useState<PickupStoresResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(false);
  const [govFilter, setGovFilter] = useState<string>("ALL");
  const reqSeqRef = useRef(0);

  useEffect(() => {
    if (!open) return;
    setGovFilter("ALL");
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    const seq = ++reqSeqRef.current;
    setLoading(true);
    setError(false);

    zyntroApi
      .getPickupStores(
        {
          productSlug,
          sku,
          governorateCode: defaultGovernorateCode,
          locale,
        },
        { signal: controller.signal }
      )
      .then((res) => {
        if (controller.signal.aborted || seq !== reqSeqRef.current) return;
        setData(res.data ?? null);
      })
      .catch(() => {
        if (!controller.signal.aborted && seq === reqSeqRef.current) {
          setError(true);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted && seq === reqSeqRef.current) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [open, productSlug, sku, defaultGovernorateCode, locale]);

  const governorateOptions = useMemo(() => {
    if (!data) return [];
    const seen = new Map<string, string>();
    for (const store of data.stores) {
      if (!seen.has(store.governorateCode)) {
        seen.set(store.governorateCode, store.governorateName);
      }
    }
    return Array.from(seen.entries()).map(([code, name]) => ({ code, name }));
  }, [data]);

  const visibleStores = useMemo(() => {
    if (!data) return [];
    if (govFilter === "ALL") return data.stores;
    return data.stores.filter((s) => s.governorateCode === govFilter);
  }, [data, govFilter]);

  if (!open) return null;

  const statusPillClass = (store: PickupStore) => {
    if (store.pickupStatus === "READY_IN_2_HOURS") {
      return "bg-[var(--positive)] text-white";
    }
    if (store.pickupStatus === "AVAILABLE_IN_2_DAYS") {
      return "bg-[var(--text-primary)] text-[var(--bg-surface)]";
    }
    return "bg-[var(--bg-raised)] text-[var(--text-muted)]";
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={t.pickupModalTitle}
      onClick={onClose}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[85vh] w-full max-w-2xl flex-col rounded-[16px] bg-[var(--bg-surface)] border border-[var(--border-hairline)] overflow-hidden"
      >
        <div className="flex items-start justify-between gap-4 border-b border-[var(--border-hairline)] px-5 py-4">
          <div className="space-y-1">
            <h2 className="text-base font-bold text-[var(--text-primary)]">
              {t.pickupModalTitle}
            </h2>
            {data && (
              <p className="text-xs text-[var(--text-secondary)] font-mono-tabular">
                {t.pickupStoresReadySummary
                  .replace("{ready}", String(data.readyStoreCount))
                  .replace("{total}", String(data.totalStoreCount))}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t.closeModalLabel}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85 cursor-pointer transition-opacity"
          >
            <X className="h-4 w-4" strokeWidth={1.75} />
          </button>
        </div>

        {governorateOptions.length > 1 && (
          <div className="flex items-center gap-1.5 overflow-x-auto border-b border-[var(--border-hairline)] px-5 py-3">
            <button
              type="button"
              onClick={() => setGovFilter("ALL")}
              className={`h-8 shrink-0 rounded-full px-3 text-xs font-medium cursor-pointer transition-colors ${
                govFilter === "ALL"
                  ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                  : "bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85"
              }`}
            >
              {t.allGovernorates}
            </button>
            {governorateOptions.map((gov) => (
              <button
                key={gov.code}
                type="button"
                onClick={() => setGovFilter(gov.code)}
                className={`h-8 shrink-0 rounded-full px-3 text-xs font-medium cursor-pointer transition-colors ${
                  govFilter === gov.code
                    ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                    : "bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85"
                }`}
              >
                {gov.name}
              </button>
            ))}
          </div>
        )}

        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-3">
          {data?.heavyAppliance && (
            <p className="rounded-[10px] bg-[var(--bg-raised)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)]">
              {t.heavyPickupNotice}
            </p>
          )}

          {loading ? (
            <div className="space-y-2.5">
              {[1, 2, 3, 4].map((idx) => (
                <div
                  key={idx}
                  className="h-24 rounded-[12px] bg-[var(--bg-raised)] animate-pulse"
                />
              ))}
            </div>
          ) : error ? (
            <div className="rounded-[12px] bg-[var(--bg-raised)]/60 p-8 text-center text-xs text-[var(--negative)]">
              {t.deliveryEstimateError}
            </div>
          ) : visibleStores.length === 0 ? (
            <div className="rounded-[12px] bg-[var(--bg-raised)]/60 p-8 text-center text-xs text-[var(--text-muted)]">
              {t.noPickupStoresFound}
            </div>
          ) : (
            visibleStores.map((store) => (
              <article
                key={store.id}
                className="rounded-[12px] bg-[var(--bg-raised)]/70 p-4 space-y-2.5"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div className="flex items-start gap-2.5 min-w-0">
                    <Store
                      className="mt-0.5 h-4 w-4 shrink-0 text-[var(--accent)]"
                      strokeWidth={1.75}
                    />
                    <div className="min-w-0">
                      <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                        {store.name}
                      </h3>
                      <p className="text-xs text-[var(--text-secondary)]">
                        {store.governorateName}
                      </p>
                    </div>
                  </div>
                  <span
                    className={`rounded-full px-3 py-1 text-[11px] font-semibold whitespace-nowrap ${statusPillClass(
                      store
                    )}`}
                  >
                    {store.pickupLabel}
                  </span>
                </div>

                <div className="space-y-1.5 text-xs text-[var(--text-secondary)]">
                  <div className="flex items-start gap-2">
                    <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]" />
                    <span>{store.address}</span>
                  </div>
                  <div className="flex flex-wrap items-center gap-x-5 gap-y-1">
                    <span className="inline-flex items-center gap-1.5">
                      <Clock className="h-3.5 w-3.5 text-[var(--text-muted)]" />
                      <span>{store.workingHours}</span>
                    </span>
                    <a
                      href={`tel:${store.phone}`}
                      dir="ltr"
                      className="inline-flex items-center gap-1.5 font-mono-tabular font-medium text-[var(--accent)] hover:underline"
                    >
                      <Phone className="h-3.5 w-3.5" />
                      <span>{store.phone}</span>
                    </a>
                    <span className="font-semibold text-[var(--positive)]">
                      {t.freePickupBadge}
                    </span>
                  </div>
                </div>
              </article>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
