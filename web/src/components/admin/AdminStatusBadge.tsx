"use client";

import React from "react";
import { OrderStatus, PaymentStatus } from "@/lib/api";
import { Dictionary } from "@/lib/i18n";

export function translateOrderStatus(status: OrderStatus, t: Dictionary): string {
  switch (status) {
    case "AWAITING_PAYMENT":
      return t.statusAwaitingPayment;
    case "PENDING_CONFIRMATION":
      return t.statusPendingConfirmation;
    case "CONFIRMED":
      return t.statusConfirmed;
    case "PROCESSING":
      return t.statusProcessing;
    case "SHIPPED":
      return t.statusShipped;
    case "DELIVERED":
      return t.statusDelivered;
    case "CANCELLED":
      return t.statusCancelled;
    case "PAYMENT_EXPIRED":
      return t.statusPaymentExpired;
    case "PAID_OUT_OF_STOCK":
      return t.statusPaidOutOfStock;
    default:
      return String(status).replace(/_/g, " ");
  }
}

export function translatePaymentStatus(status: PaymentStatus, t: Dictionary): string {
  switch (status) {
    case "PENDING":
      return t.payStatusPending;
    case "PAID":
      return t.payStatusPaid;
    case "FAILED":
      return t.payStatusFailed;
    case "EXPIRED":
      return t.payStatusExpired;
    case "REFUND_REQUIRED":
      return t.payStatusRefundRequired;
    case "REFUNDED":
      return t.payStatusRefunded;
    default:
      return String(status).replace(/_/g, " ");
  }
}

export function translateRole(role: string, t: Dictionary): string {
  switch (role) {
    case "SUPER_ADMIN":
      return t.roleSuperAdmin;
    case "CATALOG_MANAGER":
      return t.roleCatalogManager;
    case "SUPPORT":
      return t.roleSupport;
    case "CUSTOMER":
      return t.roleCustomer;
    default:
      return role;
  }
}

export function AdminStatusPill({
  tone,
  children,
}: {
  tone: "neutral" | "accent" | "positive" | "negative" | "warning";
  children: React.ReactNode;
}) {
  const cls =
    tone === "accent"
      ? "bg-[var(--accent)] text-[var(--accent-ink)]"
      : tone === "positive"
        ? "bg-[#16a34a] text-white"
        : tone === "negative"
          ? "bg-[#dc2626] text-white"
          : tone === "warning"
            ? "bg-[#d97706] text-white"
            : "bg-[var(--bg-raised)] text-[var(--text-secondary)]";

  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-[11px] font-semibold whitespace-nowrap ${cls}`}>
      {children}
    </span>
  );
}

export function orderStatusTone(
  status: OrderStatus
): "neutral" | "accent" | "positive" | "negative" | "warning" {
  switch (status) {
    case "DELIVERED":
      return "positive";
    case "CONFIRMED":
    case "PROCESSING":
    case "SHIPPED":
      return "accent";
    case "AWAITING_PAYMENT":
    case "PENDING_CONFIRMATION":
      return "warning";
    case "CANCELLED":
    case "PAYMENT_EXPIRED":
    case "PAID_OUT_OF_STOCK":
      return "negative";
    default:
      return "neutral";
  }
}
