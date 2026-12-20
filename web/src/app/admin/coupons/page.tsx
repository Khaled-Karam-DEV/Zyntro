"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { Pencil, Plus, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import {
  AdminCouponDto,
  AdminCouponRequest,
  adminApi,
  CouponDiscountType,
} from "@/lib/adminApi";
import { formatNumber, formatPrice } from "@/lib/format";
import {
  adminCardClass,
  adminInputClass,
  adminLabelClass,
  adminSelectClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import { AdminStatusPill } from "@/components/admin/AdminStatusBadge";

const EMPTY_COUPON: AdminCouponRequest = {
  code: "",
  descriptionEn: "",
  descriptionAr: "",
  discountType: "PERCENTAGE",
  discountValue: 10,
  minOrderSubtotal: null,
  maxDiscountAmount: null,
  categorySlug: null,
  brandSlug: null,
  startsAt: null,
  expiresAt: null,
  usageLimit: null,
  perUserLimit: 1,
  active: true,
  version: null,
};

export default function AdminCouponsPage() {
  const { locale, t } = useApp();
  const [coupons, setCoupons] = useState<AdminCouponDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<AdminCouponRequest>(EMPTY_COUPON);
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadCoupons = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminApi.listCoupons({ signal: controller.signal });
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setCoupons(res.data ?? []);
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") return;
      if (seq !== seqRef.current) return;
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      if (!controller.signal.aborted && seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [t.adminLoadFailedError]);

  useEffect(() => {
    void loadCoupons();
    return () => abortRef.current?.abort();
  }, [loadCoupons]);

  const openCreate = () => {
    setEditingId(null);
    setForm(EMPTY_COUPON);
    setFormOpen(true);
  };

  const openEdit = (c: AdminCouponDto) => {
    setEditingId(c.id);
    setForm({
      code: c.code,
      descriptionEn: c.descriptionEn,
      descriptionAr: c.descriptionAr,
      discountType: c.discountType,
      discountValue: c.discountValue,
      minOrderSubtotal: c.minOrderSubtotal,
      maxDiscountAmount: c.maxDiscountAmount,
      categorySlug: c.categorySlug,
      brandSlug: c.brandSlug,
      startsAt: c.startsAt,
      expiresAt: c.expiresAt,
      usageLimit: c.usageLimit,
      perUserLimit: c.perUserLimit,
      active: c.active,
      version: c.version,
    });
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      const payload: AdminCouponRequest = {
        ...form,
        code: form.code.trim().toUpperCase(),
        categorySlug: form.categorySlug?.trim() || null,
        brandSlug: form.brandSlug?.trim() || null,
      };
      if (editingId) {
        await adminApi.updateCoupon(editingId, payload);
      } else {
        await adminApi.createCoupon(payload);
      }
      setFormOpen(false);
      setEditingId(null);
      setStatusMsg(t.adminSavedSuccess);
      await loadCoupons();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setSaving(false);
    }
  };

  const handleToggleActive = async (coupon: AdminCouponDto) => {
    setBusyId(coupon.id);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      await adminApi.setCouponActive(coupon.id, !coupon.active);
      setStatusMsg(t.adminSavedSuccess);
      await loadCoupons();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminCouponsTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminCouponsSubtitle}</p>
        </div>
        <div className="flex items-center gap-2">
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadCoupons()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
          <Button size="sm" onClick={openCreate}>
            <Plus className="h-3.5 w-3.5" />
            <span>{t.adminNewCouponBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {formOpen && (
        <form onSubmit={handleSave} className={`${adminCardClass} space-y-3`}>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className={adminLabelClass}>{t.adminCouponCode}</label>
              <input required dir="ltr" className={adminInputClass} value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase() })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponType}</label>
              <select className={`${adminSelectClass} w-full`} value={form.discountType} onChange={(e) => setForm({ ...form, discountType: e.target.value as CouponDiscountType })}>
                <option value="PERCENTAGE">{t.adminCouponPercent}</option>
                <option value="FIXED">{t.adminCouponFixed}</option>
              </select>
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponValue}</label>
              <input required type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.discountValue} onChange={(e) => setForm({ ...form, discountValue: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponDescEn}</label>
              <input required className={adminInputClass} value={form.descriptionEn} onChange={(e) => setForm({ ...form, descriptionEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponDescAr}</label>
              <input required className={adminInputClass} value={form.descriptionAr} onChange={(e) => setForm({ ...form, descriptionAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponMinOrder}</label>
              <input type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.minOrderSubtotal ?? ""} onChange={(e) => setForm({ ...form, minOrderSubtotal: e.target.value ? Number(e.target.value) : null })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponMaxDiscount}</label>
              <input type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.maxDiscountAmount ?? ""} onChange={(e) => setForm({ ...form, maxDiscountAmount: e.target.value ? Number(e.target.value) : null })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponUsageLimit}</label>
              <input type="number" dir="ltr" className={adminInputClass} value={form.usageLimit ?? ""} onChange={(e) => setForm({ ...form, usageLimit: e.target.value ? Number(e.target.value) : null })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminCouponPerUserLimit}</label>
              <input type="number" dir="ltr" className={adminInputClass} value={form.perUserLimit ?? ""} onChange={(e) => setForm({ ...form, perUserLimit: e.target.value ? Number(e.target.value) : null })} />
            </div>
          </div>
          <div className="flex items-center justify-between gap-2 pt-1">
            <label className="inline-flex items-center gap-2 text-xs cursor-pointer">
              <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />
              <span>{t.adminActiveLabel}</span>
            </label>
            <div className="flex gap-2">
              <Button type="submit" size="sm" disabled={saving}>{t.adminSaveBtn}</Button>
              <Button type="button" size="sm" variant="secondary" onClick={() => setFormOpen(false)}>{t.adminCancelBtn}</Button>
            </div>
          </div>
        </form>
      )}

      <div className={adminTableWrapClass}>
        <table className="w-full text-start text-xs">
          <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">{t.adminCouponCode}</th>
              <th className="px-4 py-3 font-medium">{t.adminCouponValue}</th>
              <th className="px-4 py-3 font-medium">{t.adminCouponUsedCount}</th>
              <th className="px-4 py-3 font-medium">{t.adminStatusCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {loading && coupons.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminLoadingText}</td>
              </tr>
            ) : coupons.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              coupons.map((c) => (
                <tr key={c.id}>
                  <td className="px-4 py-3">
                    <p className="font-mono-tabular font-bold text-[var(--text-primary)]"><bdi dir="ltr">{c.code}</bdi></p>
                    <p className="text-[11px] text-[var(--text-muted)]">
                      {locale === "ar" ? c.descriptionAr : c.descriptionEn}
                    </p>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular font-semibold text-[var(--text-primary)]">
                    <bdi dir="ltr">
                      {c.discountType === "PERCENTAGE"
                        ? `${formatNumber(c.discountValue, 1)}%`
                        : `${formatPrice(c.discountValue)} ${t.currency}`}
                    </bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                    <bdi dir="ltr">{c.usedCount}{c.usageLimit ? ` / ${c.usageLimit}` : ""}</bdi>
                  </td>
                  <td className="px-4 py-3">
                    <AdminStatusPill tone={c.active ? "positive" : "neutral"}>
                      {c.active ? t.adminActiveLabel : t.adminInactiveLabel}
                    </AdminStatusPill>
                  </td>
                  <td className="px-4 py-3 text-end">
                    <div className="inline-flex items-center gap-1.5">
                      <Button size="sm" variant="secondary" disabled={busyId === c.id} onClick={() => void handleToggleActive(c)}>
                        {c.active ? t.adminInactiveLabel : t.adminActiveLabel}
                      </Button>
                      <button type="button" onClick={() => openEdit(c)} aria-label={t.adminEditBtn} className="rounded-[8px] p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer">
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
