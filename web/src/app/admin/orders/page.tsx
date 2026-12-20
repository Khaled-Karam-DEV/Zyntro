"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { OrderDetailDto, OrderStatus, OrderSummaryDto } from "@/lib/api";
import { adminApi } from "@/lib/adminApi";
import { formatDateShort, formatPrice } from "@/lib/format";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminOrderDetailPanel } from "@/components/admin/AdminOrderDetailPanel";
import {
  adminSelectClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import {
  AdminStatusPill,
  orderStatusTone,
  translateOrderStatus,
  translatePaymentStatus,
} from "@/components/admin/AdminStatusBadge";

const ORDER_STATUS_FILTERS: OrderStatus[] = [
  "AWAITING_PAYMENT",
  "PENDING_CONFIRMATION",
  "CONFIRMED",
  "PROCESSING",
  "SHIPPED",
  "DELIVERED",
  "CANCELLED",
  "PAYMENT_EXPIRED",
  "PAID_OUT_OF_STOCK",
];

export default function AdminOrdersPage() {
  const { locale, t } = useApp();
  const [statusFilter, setStatusFilter] = useState<OrderStatus | "">("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [orders, setOrders] = useState<OrderSummaryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [selectedOrder, setSelectedOrder] = useState<OrderDetailDto | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const listAbortRef = useRef<AbortController | null>(null);
  const listSeqRef = useRef(0);
  const detailAbortRef = useRef<AbortController | null>(null);
  const detailSeqRef = useRef(0);

  const loadOrders = useCallback(async () => {
    const seq = ++listSeqRef.current;
    listAbortRef.current?.abort();
    const controller = new AbortController();
    listAbortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminApi.listOrders(
        { status: statusFilter, page, size: 15, locale },
        { signal: controller.signal }
      );
      if (controller.signal.aborted || seq !== listSeqRef.current) return;
      setOrders(res.data?.items ?? []);
      setTotalPages(res.data?.totalPages ?? 0);
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") return;
      if (seq !== listSeqRef.current) return;
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      if (!controller.signal.aborted && seq === listSeqRef.current) {
        setLoading(false);
      }
    }
  }, [statusFilter, page, locale, t.adminLoadFailedError]);

  const loadOrderDetail = useCallback(
    async (id: string) => {
      const seq = ++detailSeqRef.current;
      detailAbortRef.current?.abort();
      const controller = new AbortController();
      detailAbortRef.current = controller;

      setSelectedId(id);
      setDetailLoading(true);
      setErrorMsg(null);
      try {
        const res = await adminApi.getOrder(id, locale, { signal: controller.signal });
        if (controller.signal.aborted || seq !== detailSeqRef.current) return;
        setSelectedOrder(res.data ?? null);
      } catch (err) {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (seq !== detailSeqRef.current) return;
        setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
      } finally {
        if (!controller.signal.aborted && seq === detailSeqRef.current) {
          setDetailLoading(false);
        }
      }
    },
    [locale, t.adminLoadFailedError]
  );

  useEffect(() => {
    void loadOrders();
    return () => {
      listAbortRef.current?.abort();
      detailAbortRef.current?.abort();
    };
  }, [loadOrders]);

  const handleUpdateStatus = async (status: OrderStatus, note: string) => {
    if (!selectedOrder) return;
    setSaving(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      const res = await adminApi.updateOrderStatus(selectedOrder.id, {
        status,
        note: note || null,
      });
      if (res.data) {
        setSelectedOrder(res.data);
      }
      setStatusMsg(t.adminOrderStatusUpdated);
      await loadOrders();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminOrdersTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminOrdersSubtitle}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as OrderStatus | "");
              setPage(0);
            }}
            className={adminSelectClass}
          >
            <option value="">{t.adminAllStatuses}</option>
            {ORDER_STATUS_FILTERS.map((s) => (
              <option key={s} value={s}>
                {translateOrderStatus(s, t)}
              </option>
            ))}
          </select>
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadOrders()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
        <div className="space-y-3 xl:col-span-7">
          <div className={adminTableWrapClass}>
            <table className="w-full text-start text-xs">
              <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
                <tr>
                  <th className="px-4 py-3 font-medium">{t.orderNumberLabel}</th>
                  <th className="px-4 py-3 font-medium">{t.adminOrderCustomerCol}</th>
                  <th className="px-4 py-3 font-medium">{t.adminStatusCol}</th>
                  <th className="px-4 py-3 font-medium text-end">{t.adminOrderTotalCol}</th>
                  <th className="px-4 py-3 font-medium text-end">{t.adminOrderPlacedCol}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-hairline)]">
                {loading && orders.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">
                      {t.adminLoadingText}
                    </td>
                  </tr>
                ) : orders.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">
                      {t.adminNoDataText}
                    </td>
                  </tr>
                ) : (
                  orders.map((order) => {
                    const active = order.id === selectedId;
                    return (
                      <tr
                        key={order.id}
                        onClick={() => void loadOrderDetail(order.id)}
                        className={`cursor-pointer transition-colors ${
                          active ? "bg-[var(--bg-raised)]" : "hover:bg-[var(--bg-canvas)]"
                        }`}
                      >
                        <td className="px-4 py-3 font-mono-tabular font-semibold text-[var(--text-primary)]">
                          <bdi dir="ltr">{order.orderNumber}</bdi>
                        </td>
                        <td className="px-4 py-3">
                          <p className="text-[var(--text-primary)] truncate max-w-[180px]">
                            {order.firstItemTitle}
                          </p>
                          <p className="text-[11px] text-[var(--text-muted)]">
                            <bdi dir="ltr">{order.paymentMethod}</bdi> · {translatePaymentStatus(order.paymentStatus, t)}
                          </p>
                        </td>
                        <td className="px-4 py-3">
                          <AdminStatusPill tone={orderStatusTone(order.status)}>
                            {translateOrderStatus(order.status, t)}
                          </AdminStatusPill>
                        </td>
                        <td className="px-4 py-3 font-mono-tabular text-end font-semibold text-[var(--text-primary)]">
                          <bdi dir="ltr">{formatPrice(order.grandTotal)} {t.currency}</bdi>
                        </td>
                        <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-muted)] whitespace-nowrap">
                          <bdi dir="ltr">{formatDateShort(order.placedAt, locale)}</bdi>
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
          <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </div>

        <div className="xl:col-span-5">
          <AdminOrderDetailPanel
            order={selectedOrder}
            loading={detailLoading}
            saving={saving}
            onUpdateStatus={handleUpdateStatus}
          />
        </div>
      </div>
    </div>
  );
}
