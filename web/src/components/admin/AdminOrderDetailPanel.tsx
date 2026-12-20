"use client";

import React, { useEffect, useState } from "react";
import { Clock, MapPin, Store } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { OrderDetailDto, OrderStatus } from "@/lib/api";
import { formatDateShort, formatPrice } from "@/lib/format";
import { adminCardClass, adminInputClass, adminLabelClass, adminSelectClass } from "./adminStyles";
import {
  AdminStatusPill,
  orderStatusTone,
  translateOrderStatus,
  translatePaymentStatus,
} from "./AdminStatusBadge";

const TRANSITION_TARGETS: OrderStatus[] = [
  "PENDING_CONFIRMATION",
  "CONFIRMED",
  "PROCESSING",
  "SHIPPED",
  "DELIVERED",
  "CANCELLED",
];

export function AdminOrderDetailPanel({
  order,
  loading,
  saving,
  onUpdateStatus,
}: {
  order: OrderDetailDto | null;
  loading: boolean;
  saving: boolean;
  onUpdateStatus: (status: OrderStatus, note: string) => Promise<void>;
}) {
  const { t, locale } = useApp();
  const [targetStatus, setTargetStatus] = useState<OrderStatus>("CONFIRMED");
  const [note, setNote] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);

  useEffect(() => {
    if (!order) return;
    setNote("");
    setLocalError(null);
    if (order.status === "PENDING_CONFIRMATION") setTargetStatus("CONFIRMED");
    else if (order.status === "CONFIRMED") setTargetStatus("PROCESSING");
    else if (order.status === "PROCESSING") setTargetStatus("SHIPPED");
    else if (order.status === "SHIPPED") setTargetStatus("DELIVERED");
    else if (order.status === "AWAITING_PAYMENT") setTargetStatus("CANCELLED");
    else setTargetStatus(order.status);
  }, [order]);

  if (loading) {
    return (
      <div className={`${adminCardClass} text-center text-xs text-[var(--text-muted)] py-12`}>
        {t.adminLoadingText}
      </div>
    );
  }

  if (!order) {
    return (
      <div className={`${adminCardClass} text-center text-xs text-[var(--text-muted)] py-12`}>
        {t.adminOrderSelectPrompt}
      </div>
    );
  }

  const noteRequired = targetStatus === "CANCELLED";

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    if (noteRequired && !note.trim()) {
      setLocalError(t.adminReasonRequiredError);
      return;
    }
    await onUpdateStatus(targetStatus, note.trim());
    setNote("");
  };

  return (
    <div className={`${adminCardClass} space-y-4`}>
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <p className="text-[11px] text-[var(--text-muted)]">{t.orderNumberLabel}</p>
          <h2 className="font-mono-tabular text-base font-bold text-[var(--text-primary)]">
            <bdi dir="ltr">{order.orderNumber}</bdi>
          </h2>
          <p className="text-[11px] text-[var(--text-muted)]">
            {formatDateShort(order.placedAt, locale)}
          </p>
        </div>
        <div className="flex flex-wrap gap-1.5">
          <AdminStatusPill tone="neutral">
            <bdi dir="ltr">{order.paymentMethod}</bdi> · {translatePaymentStatus(order.paymentStatus, t)}
          </AdminStatusPill>
          <AdminStatusPill tone={orderStatusTone(order.status)}>
            {translateOrderStatus(order.status, t)}
          </AdminStatusPill>
        </div>
      </div>

      {/* Transition Form */}
      <form onSubmit={handleSubmit} className="rounded-[12px] bg-[var(--bg-raised)] p-3.5 space-y-2.5">
        <p className="text-xs font-semibold text-[var(--text-primary)]">{t.adminOrderTransitionTitle}</p>
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
          <div>
            <label className={adminLabelClass}>{t.adminOrderTargetStatus}</label>
            <select
              value={targetStatus}
              onChange={(e) => setTargetStatus(e.target.value as OrderStatus)}
              className={`${adminSelectClass} w-full`}
            >
              {TRANSITION_TARGETS.map((s) => (
                <option key={s} value={s}>
                  {translateOrderStatus(s, t)}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className={adminLabelClass}>
              {t.adminReasonLabel} {noteRequired ? "*" : ""}
            </label>
            <input
              type="text"
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder={t.adminReasonPlaceholder}
              className={adminInputClass}
            />
          </div>
        </div>
        {noteRequired && (
          <p className="text-[11px] text-[var(--text-muted)]">{t.adminOrderNoteRequiredHint}</p>
        )}
        {localError && <p className="text-[11px] font-medium text-[var(--negative)]">{localError}</p>}
        <Button type="submit" size="sm" disabled={saving}>
          {t.adminOrderApplyStatusBtn}
        </Button>
      </form>

      {/* Fulfillment Info */}
      <div className="rounded-[12px] bg-[var(--bg-canvas)] p-3.5 text-xs space-y-1">
        <p className="font-semibold inline-flex items-center gap-1.5 text-[var(--text-primary)]">
          {order.fulfillmentType === "HOME_DELIVERY" ? (
            <>
              <MapPin className="h-3.5 w-3.5 text-[var(--accent)]" />
              {t.adminOrderDeliveryAddress}
            </>
          ) : (
            <>
              <Store className="h-3.5 w-3.5 text-[var(--accent)]" />
              {t.adminOrderPickupBranch}
            </>
          )}
        </p>
        {order.fulfillmentType === "HOME_DELIVERY" ? (
          <div className="text-[var(--text-secondary)] space-y-0.5">
            <p className="font-medium text-[var(--text-primary)]">{order.recipientName}</p>
            {order.recipientPhone && (
              <p><bdi dir="ltr">{order.recipientPhone}</bdi></p>
            )}
            <p>
              {order.shippingGovernorate}{order.shippingArea ? `, ${order.shippingArea}` : ""} — {order.shippingStreetAddress}
              {order.shippingBuildingApt ? ` (${order.shippingBuildingApt})` : ""}
            </p>
          </div>
        ) : (
          <div className="text-[var(--text-secondary)] space-y-0.5">
            <p className="font-medium text-[var(--text-primary)]">{order.pickupBranchName}</p>
            <p>{order.pickupBranchAddress}</p>
          </div>
        )}
      </div>

      {/* Items */}
      <div className="space-y-2">
        <p className="text-xs font-semibold text-[var(--text-primary)]">{t.orderItemsTitle}</p>
        <div className="space-y-1.5">
          {order.items.map((item) => (
            <div
              key={item.id}
              className="flex items-center justify-between gap-3 rounded-[10px] bg-[var(--bg-canvas)] px-3 py-2 text-xs"
            >
              <div className="min-w-0 flex-1">
                <p className="font-medium text-[var(--text-primary)] truncate">{item.title}</p>
                <p className="text-[11px] text-[var(--text-muted)]">
                  <bdi dir="ltr">{item.sku}</bdi> · {t.qtyLabel}:{" "}
                  <bdi dir="ltr" className="font-mono-tabular">{item.quantity}</bdi>
                </p>
              </div>
              <span className="font-mono-tabular shrink-0 font-semibold text-[var(--text-primary)]">
                <bdi dir="ltr">{formatPrice(item.lineTotal)} {t.currency}</bdi>
              </span>
            </div>
          ))}
        </div>
        <div className="flex justify-between pt-2 text-sm font-bold text-[var(--text-primary)]">
          <span>{t.cartTotal}</span>
          <span className="font-mono-tabular">
            <bdi dir="ltr">{formatPrice(order.grandTotal)} {t.currency}</bdi>
          </span>
        </div>
      </div>

      {/* History */}
      {order.history.length > 0 && (
        <div className="space-y-2">
          <p className="text-xs font-semibold inline-flex items-center gap-1.5 text-[var(--text-primary)]">
            <Clock className="h-3.5 w-3.5 text-[var(--accent)]" />
            {t.orderTimelineTitle}
          </p>
          <div className="space-y-1.5 max-h-48 overflow-y-auto pe-1">
            {order.history.map((h, i) => (
              <div key={`${h.toStatus}-${i}`} className="rounded-[10px] bg-[var(--bg-canvas)] px-3 py-2 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-semibold text-[var(--text-primary)]">
                    {translateOrderStatus(h.toStatus, t)}
                  </span>
                  <span className="font-mono-tabular text-[10px] text-[var(--text-muted)]">
                    <bdi dir="ltr">{formatDateShort(h.createdAt, locale)}</bdi>
                  </span>
                </div>
                {h.note && <p className="mt-0.5 text-[var(--text-secondary)]">{h.note}</p>}
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
