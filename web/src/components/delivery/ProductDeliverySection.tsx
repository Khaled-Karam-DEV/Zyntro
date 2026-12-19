"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  AlertCircle,
  Banknote,
  ChevronDown,
  MapPin,
  RotateCcw,
  Store,
  Truck,
} from "lucide-react";
import { useApp } from "@/context/AppContext";
import { useDelivery } from "@/context/DeliveryContext";
import { DeliveryEstimate, zyntroApi } from "@/lib/api";
import { formatNumber, formatPrice } from "@/lib/format";
import { StorePickupModal } from "./StorePickupModal";

interface ProductDeliverySectionProps {
  productSlug: string;
  sku?: string | null;
}

export function ProductDeliverySection({ productSlug, sku }: ProductDeliverySectionProps) {
  const { locale, t } = useApp();
  const { selectedZone, selectedLabel, openPicker } = useDelivery();

  const [estimate, setEstimate] = useState<DeliveryEstimate | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(false);
  const [pickupModalOpen, setPickupModalOpen] = useState(false);
  const [openFaqIdx, setOpenFaqIdx] = useState<number | null>(0);
  const seqRef = useRef(0);

  const loadEstimate = useCallback(() => {
    if (!selectedZone?.id || !productSlug) return;
    const seq = ++seqRef.current;
    const controller = new AbortController();
    setLoading(true);
    setError(false);

    zyntroApi
      .getDeliveryEstimate(
        {
          zoneId: selectedZone.id,
          productSlug,
          sku,
          quantity: 1,
          locale,
        },
        { signal: controller.signal }
      )
      .then((res) => {
        if (controller.signal.aborted || seq !== seqRef.current) return;
        setEstimate(res.data ?? null);
      })
      .catch(() => {
        if (!controller.signal.aborted && seq === seqRef.current) {
          setError(true);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted && seq === seqRef.current) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [selectedZone?.id, productSlug, sku, locale]);

  useEffect(() => {
    const cancel = loadEstimate();
    return cancel;
  }, [loadEstimate]);

  const policy = estimate?.returnPolicy;

  return (
    <section id="delivery-options" className="scroll-mt-24 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-bold uppercase tracking-wider text-[var(--text-primary)]">
          {t.deliveryOptionsTitle}
        </h2>
        <button
          type="button"
          onClick={openPicker}
          className="inline-flex h-8 items-center gap-1.5 rounded-full bg-[var(--bg-raised)] px-3 text-xs font-medium text-[var(--text-primary)] hover:opacity-85 cursor-pointer transition-opacity"
        >
          <MapPin className="h-3.5 w-3.5 text-[var(--accent)]" strokeWidth={1.75} />
          <span className="max-w-[210px] truncate">{selectedLabel}</span>
          <span className="text-[var(--accent)] font-semibold">{t.changeAreaAction}</span>
        </button>
      </div>

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
        {/* Home Delivery Card */}
        <div className="rounded-[12px] bg-[var(--bg-surface)] p-5 space-y-3">
          <div className="flex items-start justify-between gap-3">
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--accent)]">
                <Truck className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                  {t.homeDeliveryTitle}
                </h3>
                <p className="text-xs text-[var(--text-secondary)]">{selectedLabel}</p>
              </div>
            </div>

            {estimate && estimate.deliveryAvailable && estimate.freeShipping && (
              <span className="rounded-full bg-[var(--positive)] px-2.5 py-1 text-[11px] font-semibold text-white shrink-0">
                {t.freeDeliveryBadge}
              </span>
            )}
            {estimate && estimate.heavyAppliance && (
              <span className="rounded-full bg-[var(--text-primary)] px-2.5 py-1 text-[11px] font-semibold text-[var(--bg-surface)] shrink-0">
                {t.heavyApplianceBadge}
              </span>
            )}
          </div>

          {loading && !estimate ? (
            <div className="space-y-2">
              <div className="h-4 w-3/4 rounded bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-3 w-1/2 rounded bg-[var(--bg-raised)] animate-pulse" />
            </div>
          ) : error ? (
            <div className="flex items-center justify-between gap-2 text-xs text-[var(--negative)]">
              <span>{t.deliveryEstimateError}</span>
              <button
                type="button"
                onClick={loadEstimate}
                className="font-semibold text-[var(--accent)] hover:underline cursor-pointer"
              >
                {t.retryAction}
              </button>
            </div>
          ) : estimate ? (
            estimate.deliveryAvailable ? (
              <div className="space-y-2.5 text-xs">
                <div className="flex items-baseline justify-between gap-3">
                  <span className="text-[var(--text-muted)]">{t.estimatedArrivalLabel}</span>
                  <span className="font-semibold text-[var(--text-primary)] font-mono-tabular">
                    {estimate.estimatedWindowText}
                  </span>
                </div>

                {!estimate.freeShipping && estimate.shippingFee != null && (
                  <div className="flex items-baseline justify-between gap-3">
                    <span className="text-[var(--text-muted)]">{t.shippingFeeLabel}</span>
                    <span
                      className="font-semibold text-[var(--text-primary)] font-mono-tabular"
                      dir="ltr"
                    >
                      {formatPrice(estimate.shippingFee)} {t.currency}
                    </span>
                  </div>
                )}

                {estimate.amountForFreeShipping != null && estimate.amountForFreeShipping > 0 && (
                  <p className="rounded-[8px] bg-[var(--bg-raised)] px-3 py-2 text-[11px] text-[var(--text-secondary)]">
                    {t.addMoreForFreeDelivery.replace(
                      "{amount}",
                      formatPrice(estimate.amountForFreeShipping)
                    )}
                  </p>
                )}

                {estimate.handlingNote && (
                  <p className="rounded-[8px] bg-[var(--bg-raised)] px-3 py-2 text-[11px] text-[var(--text-secondary)] leading-relaxed">
                    {estimate.handlingNote}
                  </p>
                )}

                <p className="text-[11px] text-[var(--text-muted)]">
                  {estimate.ordersBeforeCutoff
                    ? t.orderBeforeCutoffText.replace("{time}", estimate.cutoffTimeCairo)
                    : t.nextBusinessDispatchText}
                </p>

                <div className="flex items-center gap-1.5 text-[11px] font-medium text-[var(--text-secondary)]">
                  <Banknote className="h-3.5 w-3.5 text-[var(--text-muted)]" />
                  <span>
                    {estimate.codSupported ? t.codAvailableLabel : t.codUnavailableLabel}
                  </span>
                </div>
              </div>
            ) : (
              <div className="rounded-[10px] bg-[var(--bg-raised)] p-3 flex items-start gap-2.5 text-xs">
                <AlertCircle className="h-4 w-4 shrink-0 text-[var(--negative)] mt-0.5" />
                <div className="space-y-1">
                  <div className="font-semibold text-[var(--text-primary)]">
                    {t.deliveryUnavailableTitle}
                  </div>
                  <p className="text-[var(--text-secondary)] leading-relaxed">
                    {estimate.unavailableReason}
                  </p>
                </div>
              </div>
            )
          ) : null}
        </div>

        {/* Store Pickup Card */}
        <div className="rounded-[12px] bg-[var(--bg-surface)] p-5 flex flex-col justify-between gap-4">
          <div className="space-y-2.5">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--accent)]">
                  <Store className="h-4 w-4" strokeWidth={1.75} />
                </div>
                <div>
                  <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                    {t.storePickupTitle}
                  </h3>
                  <p className="text-xs text-[var(--text-secondary)]">{t.storePickupSubtitle}</p>
                </div>
              </div>
              <span className="rounded-full bg-[var(--bg-raised)] px-2.5 py-1 text-[11px] font-semibold text-[var(--positive)] shrink-0">
                {t.freePickupBadge}
              </span>
            </div>
            {estimate?.heavyAppliance && (
              <p className="text-xs text-[var(--text-secondary)] leading-relaxed">
                {t.heavyPickupNotice}
              </p>
            )}
          </div>

          <button
            type="button"
            onClick={() => setPickupModalOpen(true)}
            className="h-10 w-full rounded-full bg-[var(--accent)] px-4 text-xs font-semibold text-white hover:opacity-90 cursor-pointer transition-opacity"
          >
            {t.checkStoresAction}
          </button>
        </div>
      </div>

      {/* Return & Exchange Policy + Expandable FAQs */}
      {policy && (
        <div className="rounded-[12px] bg-[var(--bg-surface)] p-5 space-y-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="flex items-start gap-2.5">
              <RotateCcw
                className="mt-0.5 h-4 w-4 shrink-0 text-[var(--accent)]"
                strokeWidth={1.75}
              />
              <div className="space-y-1">
                <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                  {t.returnPolicyTitle}
                </h3>
                <p className="text-xs text-[var(--text-secondary)] leading-relaxed">
                  {policy.summary}
                </p>
              </div>
            </div>
            <div className="flex flex-wrap gap-2 text-[11px] font-semibold font-mono-tabular">
              <span className="rounded-full bg-[var(--bg-raised)] px-3 py-1 text-[var(--text-primary)]">
                {formatNumber(policy.standardReturnDays, 0)} {t.daysLabel} · {t.standardReturnBadge}
              </span>
              <span className="rounded-full bg-[var(--bg-raised)] px-3 py-1 text-[var(--text-primary)]">
                {formatNumber(policy.defectiveExchangeDays, 0)} {t.daysLabel} ·{" "}
                {t.defectiveExchangeBadge}
              </span>
            </div>
          </div>

          {policy.heavyApplianceNote && (
            <p className="rounded-[10px] bg-[var(--bg-raised)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)] leading-relaxed">
              {policy.heavyApplianceNote}
            </p>
          )}

          {policy.faqs.length > 0 && (
            <div className="divide-y divide-[var(--border-hairline)] border-t border-[var(--border-hairline)]">
              {policy.faqs.map((faq, idx) => {
                const expanded = openFaqIdx === idx;
                return (
                  <div key={faq.question}>
                    <button
                      type="button"
                      aria-expanded={expanded}
                      onClick={() => setOpenFaqIdx(expanded ? null : idx)}
                      className="flex w-full items-center justify-between gap-3 py-3 text-start text-xs font-medium text-[var(--text-primary)] cursor-pointer hover:text-[var(--accent)] transition-colors"
                    >
                      <span>{faq.question}</span>
                      <ChevronDown
                        className={`h-4 w-4 shrink-0 text-[var(--text-muted)] transition-transform ${
                          expanded ? "rotate-180" : ""
                        }`}
                      />
                    </button>
                    {expanded && (
                      <p className="pb-3 text-xs text-[var(--text-secondary)] leading-relaxed">
                        {faq.answer}
                      </p>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      <StorePickupModal
        open={pickupModalOpen}
        onClose={() => setPickupModalOpen(false)}
        productSlug={productSlug}
        sku={sku}
        defaultGovernorateCode={selectedZone?.governorateCode ?? null}
      />
    </section>
  );
}
