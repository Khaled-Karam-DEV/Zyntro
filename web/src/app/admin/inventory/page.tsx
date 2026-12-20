"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { ApiClientError } from "@/lib/api";
import { AdminInventorySkuDto, adminApi } from "@/lib/adminApi";
import { formatNumber } from "@/lib/format";
import { AdminPagination } from "@/components/admin/AdminPagination";
import {
  adminCardClass,
  adminCompactInputClass,
  adminInputClass,
  adminLabelClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import { AdminStatusPill } from "@/components/admin/AdminStatusBadge";

export default function AdminInventoryPage() {
  const { locale, t } = useApp();
  const [threshold, setThreshold] = useState(5);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [items, setItems] = useState<AdminInventorySkuDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState<AdminInventorySkuDto | null>(null);
  const [newQty, setNewQty] = useState<number>(0);
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadInventory = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const clamped = Math.max(0, Math.min(1000, Math.floor(threshold) || 0));
      const res = await adminApi.listLowStockInventory(
        { threshold: clamped, page, size: 20 },
        { signal: controller.signal }
      );
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setItems(res.data?.items ?? []);
      setTotalPages(res.data?.totalPages ?? 0);
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") return;
      if (seq !== seqRef.current) return;
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      if (!controller.signal.aborted && seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [threshold, page, t.adminLoadFailedError]);

  useEffect(() => {
    void loadInventory();
    return () => abortRef.current?.abort();
  }, [loadInventory]);

  const openAdjust = (item: AdminInventorySkuDto) => {
    setEditing(item);
    setNewQty(item.availableQty);
    setReason("");
    setStatusMsg(null);
    setErrorMsg(null);
  };

  const handleAdjust = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    if (!reason.trim()) {
      setErrorMsg(t.adminReasonRequiredError);
      return;
    }
    setSaving(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      await adminApi.adjustInventory(editing.sku, {
        availableQty: Math.max(0, Math.floor(newQty)),
        version: editing.version,
        reason: reason.trim(),
      });
      setEditing(null);
      setStatusMsg(t.adminInventoryAdjustSuccess);
      await loadInventory();
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 409) {
        setErrorMsg(t.adminInventoryConflictError);
        setEditing(null);
        await loadInventory();
      } else {
        setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminInventoryTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminInventorySubtitle}</p>
        </div>
        <div className="flex items-center gap-2">
          <label className="text-xs text-[var(--text-secondary)]">{t.adminInventoryThreshold}</label>
          <input
            type="number"
            min={0}
            max={1000}
            dir="ltr"
            value={threshold}
            onChange={(e) => {
              setThreshold(Number(e.target.value));
              setPage(0);
            }}
            className={`${adminCompactInputClass} w-20`}
          />
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadInventory()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {editing && (
        <form onSubmit={handleAdjust} className={`${adminCardClass} space-y-3`}>
          <div className="flex items-center justify-between gap-2">
            <p className="text-sm font-bold text-[var(--text-primary)]">
              {t.adminInventoryAdjustBtn}: <bdi dir="ltr" className="font-mono-tabular">{editing.sku}</bdi>
            </p>
            <AdminStatusPill tone="neutral">
              {t.adminInventoryVersionCol}: <bdi dir="ltr">{editing.version}</bdi>
            </AdminStatusPill>
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className={adminLabelClass}>{t.adminInventoryNewQtyLabel}</label>
              <input
                type="number"
                required
                min={0}
                dir="ltr"
                value={newQty}
                onChange={(e) => setNewQty(Number(e.target.value))}
                className={adminInputClass}
              />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminReasonLabel} *</label>
              <input
                type="text"
                required
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder={t.adminReasonPlaceholder}
                className={adminInputClass}
              />
            </div>
          </div>
          <div className="flex gap-2">
            <Button type="submit" size="sm" disabled={saving}>{t.adminSaveBtn}</Button>
            <Button type="button" size="sm" variant="secondary" onClick={() => setEditing(null)}>{t.adminCancelBtn}</Button>
          </div>
        </form>
      )}

      <div className={adminTableWrapClass}>
        <table className="w-full text-start text-xs">
          <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">{t.adminInventorySkuCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminInventoryProductCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminInventoryAvailableCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminInventoryReservedCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminInventoryVersionCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {loading && items.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminLoadingText}</td>
              </tr>
            ) : items.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              items.map((item) => (
                <tr key={item.sku}>
                  <td className="px-4 py-3 font-mono-tabular font-semibold text-[var(--text-primary)]">
                    <bdi dir="ltr">{item.sku}</bdi>
                  </td>
                  <td className="px-4 py-3 text-[var(--text-primary)]">
                    {locale === "ar" ? item.productTitleAr : item.productTitleEn}
                  </td>
                  <td className="px-4 py-3 text-end">
                    <AdminStatusPill tone={item.availableQty === 0 ? "negative" : "warning"}>
                      <bdi dir="ltr">{formatNumber(item.availableQty, 0)}</bdi>
                    </AdminStatusPill>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-secondary)]">
                    <bdi dir="ltr">{formatNumber(item.reservedQty, 0)}</bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-muted)]">
                    <bdi dir="ltr">v{item.version}</bdi>
                  </td>
                  <td className="px-4 py-3 text-end">
                    <Button size="sm" variant="secondary" onClick={() => openAdjust(item)}>
                      {t.adminInventoryAdjustBtn}
                    </Button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
    </div>
  );
}
