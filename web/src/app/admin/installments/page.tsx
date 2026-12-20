"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { Pencil, Plus, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import {
  AdminInstallmentPlanDto,
  AdminInstallmentPlanRequest,
  adminApi,
} from "@/lib/adminApi";
import { formatNumber, formatPrice } from "@/lib/format";
import {
  adminCardClass,
  adminInputClass,
  adminLabelClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import { AdminStatusPill } from "@/components/admin/AdminStatusBadge";

const EMPTY_PLAN: AdminInstallmentPlanRequest = {
  providerCode: "",
  providerNameEn: "",
  providerNameAr: "",
  providerType: "BANK",
  months: 12,
  interestRatePercent: 0,
  adminFeePercent: 0,
  downPaymentPercent: 0,
  minOrderAmountEgp: 1000,
  maxOrderAmountEgp: null,
  featured: false,
  active: true,
  sortOrder: 0,
};

export default function AdminInstallmentsPage() {
  const { locale, t } = useApp();
  const [plans, setPlans] = useState<AdminInstallmentPlanDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<AdminInstallmentPlanRequest>(EMPTY_PLAN);
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadPlans = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminApi.listInstallmentPlans({ signal: controller.signal });
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setPlans(res.data ?? []);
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
    void loadPlans();
    return () => abortRef.current?.abort();
  }, [loadPlans]);

  const openCreate = () => {
    setEditingId(null);
    setForm({ ...EMPTY_PLAN, sortOrder: plans.length });
    setFormOpen(true);
  };

  const openEdit = (p: AdminInstallmentPlanDto) => {
    setEditingId(p.id);
    setForm({
      planCode: p.planCode,
      providerCode: p.providerCode,
      providerNameEn: p.providerNameEn,
      providerNameAr: p.providerNameAr,
      providerType: p.providerType,
      months: p.months,
      interestRatePercent: p.interestRatePercent,
      adminFeePercent: p.adminFeePercent,
      downPaymentPercent: p.downPaymentPercent,
      minOrderAmountEgp: p.minOrderAmountEgp,
      maxOrderAmountEgp: p.maxOrderAmountEgp,
      featured: p.featured,
      active: p.active,
      sortOrder: p.sortOrder,
    });
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      const payload: AdminInstallmentPlanRequest = {
        ...form,
        providerCode: form.providerCode.trim().toUpperCase(),
      };
      if (editingId) {
        await adminApi.updateInstallmentPlan(editingId, payload);
      } else {
        await adminApi.createInstallmentPlan(payload);
      }
      setFormOpen(false);
      setEditingId(null);
      setStatusMsg(t.adminSavedSuccess);
      await loadPlans();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setSaving(false);
    }
  };

  const handleToggleActive = async (plan: AdminInstallmentPlanDto) => {
    setBusyId(plan.id);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      await adminApi.setInstallmentPlanActive(plan.id, !plan.active);
      setStatusMsg(t.adminSavedSuccess);
      await loadPlans();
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
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminInstallmentsTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminInstallmentsSubtitle}</p>
        </div>
        <div className="flex items-center gap-2">
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadPlans()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
          <Button size="sm" onClick={openCreate}>
            <Plus className="h-3.5 w-3.5" />
            <span>{t.adminNewPlanBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {formOpen && (
        <form onSubmit={handleSave} className={`${adminCardClass} space-y-3`}>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className={adminLabelClass}>{t.adminPlanProviderCode}</label>
              <input required dir="ltr" className={adminInputClass} value={form.providerCode} onChange={(e) => setForm({ ...form, providerCode: e.target.value.toUpperCase() })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanProviderNameEn}</label>
              <input required className={adminInputClass} value={form.providerNameEn} onChange={(e) => setForm({ ...form, providerNameEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanProviderNameAr}</label>
              <input required className={adminInputClass} value={form.providerNameAr} onChange={(e) => setForm({ ...form, providerNameAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanMonths}</label>
              <input required type="number" min={1} max={120} dir="ltr" className={adminInputClass} value={form.months} onChange={(e) => setForm({ ...form, months: Number(e.target.value) || 6 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanInterestPct}</label>
              <input required type="number" step="0.01" min={0} dir="ltr" className={adminInputClass} value={form.interestRatePercent} onChange={(e) => setForm({ ...form, interestRatePercent: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanAdminFeePct}</label>
              <input required type="number" step="0.01" min={0} dir="ltr" className={adminInputClass} value={form.adminFeePercent} onChange={(e) => setForm({ ...form, adminFeePercent: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminPlanMinOrder}</label>
              <input required type="number" step="0.01" min={0} dir="ltr" className={adminInputClass} value={form.minOrderAmountEgp} onChange={(e) => setForm({ ...form, minOrderAmountEgp: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminSortOrderLabel}</label>
              <input type="number" dir="ltr" className={adminInputClass} value={form.sortOrder} onChange={(e) => setForm({ ...form, sortOrder: Number(e.target.value) || 0 })} />
            </div>
            <div className="flex items-end pb-2">
              <label className="inline-flex items-center gap-2 text-xs cursor-pointer">
                <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />
                <span>{t.adminActiveLabel}</span>
              </label>
            </div>
          </div>
          <div className="flex gap-2">
            <Button type="submit" size="sm" disabled={saving}>{t.adminSaveBtn}</Button>
            <Button type="button" size="sm" variant="secondary" onClick={() => setFormOpen(false)}>{t.adminCancelBtn}</Button>
          </div>
        </form>
      )}

      <div className={adminTableWrapClass}>
        <table className="w-full text-start text-xs">
          <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">{t.adminPlanProviderNameEn}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminPlanMonths}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminPlanInterestPct}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminPlanAdminFeePct}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminPlanMinOrder}</th>
              <th className="px-4 py-3 font-medium">{t.adminStatusCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {loading && plans.length === 0 ? (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminLoadingText}</td>
              </tr>
            ) : plans.length === 0 ? (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              plans.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-[var(--text-primary)]">
                      {locale === "ar" ? p.providerNameAr : p.providerNameEn}
                    </p>
                    <p className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
                      <bdi dir="ltr">{p.planCode}</bdi>
                    </p>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-primary)]">
                    <bdi dir="ltr">{p.months}{t.installmentTenureSuffix}</bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-primary)]">
                    <bdi dir="ltr">{formatNumber(p.interestRatePercent, 2)}%</bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-secondary)]">
                    <bdi dir="ltr">{formatNumber(p.adminFeePercent, 2)}%</bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-secondary)]">
                    <bdi dir="ltr">{formatPrice(p.minOrderAmountEgp)} {t.currency}</bdi>
                  </td>
                  <td className="px-4 py-3">
                    <AdminStatusPill tone={p.active ? "positive" : "neutral"}>
                      {p.active ? t.adminActiveLabel : t.adminInactiveLabel}
                    </AdminStatusPill>
                  </td>
                  <td className="px-4 py-3 text-end">
                    <div className="inline-flex items-center gap-1.5">
                      <Button size="sm" variant="secondary" disabled={busyId === p.id} onClick={() => void handleToggleActive(p)}>
                        {p.active ? t.adminInactiveLabel : t.adminActiveLabel}
                      </Button>
                      <button type="button" onClick={() => openEdit(p)} aria-label={t.adminEditBtn} className="rounded-[8px] p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer">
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
