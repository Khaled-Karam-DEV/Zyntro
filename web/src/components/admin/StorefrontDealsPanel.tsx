"use client";

import React, { useState } from "react";
import { Pencil, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { AdminFlashDealDto, adminApi, FlashDealRequest } from "@/lib/adminApi";
import { formatDateShort, formatPrice } from "@/lib/format";
import {
  adminCardClass,
  adminInputClass,
  adminLabelClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "./adminStyles";
import { AdminStatusPill } from "./AdminStatusBadge";

function defaultDates() {
  const now = new Date();
  const end = new Date(now.getTime() + 7 * 24 * 3600 * 1000);
  return { startsAt: now.toISOString().slice(0, 16), endsAt: end.toISOString().slice(0, 16) };
}

function createEmptyDeal(sortOrder: number): FlashDealRequest {
  const { startsAt, endsAt } = defaultDates();
  return {
    categorySlug: "phones",
    titleEn: "",
    titleAr: "",
    brand: "",
    specSummary: "",
    iconKey: "smartphone",
    originalPrice: 0,
    dealPrice: 0,
    monthlyInstallment: 0,
    rating: 4.5,
    startsAt,
    endsAt,
    sortOrder,
    active: true,
  };
}

export function StorefrontDealsPanel({
  deals,
  onChanged,
  onFeedback,
}: {
  deals: AdminFlashDealDto[];
  onChanged: () => Promise<void>;
  onFeedback: (msg: string | null, err: string | null) => void;
}) {
  const { t, locale } = useApp();
  const [editingId, setEditingId] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState<FlashDealRequest>(() => createEmptyDeal(0));
  const [saving, setSaving] = useState(false);

  const openCreate = () => {
    setEditingId(null);
    setForm(createEmptyDeal(deals.length));
    setFormOpen(true);
  };

  const openEdit = (d: AdminFlashDealDto) => {
    setEditingId(d.id);
    const { startsAt: fallbackStart } = defaultDates();
    const startDate = new Date(d.startsAt);
    const endDate = new Date(d.endsAt);
    setForm({
      categorySlug: d.categorySlug,
      titleEn: d.titleEn,
      titleAr: d.titleAr,
      brand: d.brand,
      specSummary: d.specSummary,
      iconKey: d.iconKey,
      originalPrice: d.originalPrice,
      dealPrice: d.dealPrice,
      monthlyInstallment: d.monthlyInstallment,
      rating: d.rating,
      startsAt: Number.isNaN(startDate.getTime()) ? fallbackStart : startDate.toISOString().slice(0, 16),
      endsAt: Number.isNaN(endDate.getTime()) ? fallbackStart : endDate.toISOString().slice(0, 16),
      sortOrder: d.sortOrder,
      active: d.active,
    });
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const payload: FlashDealRequest = {
        ...form,
        startsAt: new Date(form.startsAt).toISOString(),
        endsAt: new Date(form.endsAt).toISOString(),
      };
      if (editingId) {
        await adminApi.updateDeal(editingId, payload);
      } else {
        await adminApi.createDeal(payload);
      }
      setFormOpen(false);
      setEditingId(null);
      onFeedback(t.adminSavedSuccess, null);
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id: string) => {
    if (!window.confirm(t.adminConfirmDelete)) return;
    onFeedback(null, null);
    try {
      await adminApi.deleteDeal(id);
      onFeedback(t.adminDeletedSuccess, null);
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, t.adminActionFailedError));
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex justify-end">
        <Button size="sm" onClick={openCreate}>
          <Plus className="h-3.5 w-3.5" />
          <span>{t.adminNewDealBtn}</span>
        </Button>
      </div>

      {formOpen && (
        <form onSubmit={handleSave} className={`${adminCardClass} space-y-3`}>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className={adminLabelClass}>{t.adminBannerTitleEn}</label>
              <input required className={adminInputClass} value={form.titleEn} onChange={(e) => setForm({ ...form, titleEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerTitleAr}</label>
              <input required className={adminInputClass} value={form.titleAr} onChange={(e) => setForm({ ...form, titleAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealBrand}</label>
              <input required className={adminInputClass} value={form.brand} onChange={(e) => setForm({ ...form, brand: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealCategorySlug}</label>
              <input required dir="ltr" className={adminInputClass} value={form.categorySlug} onChange={(e) => setForm({ ...form, categorySlug: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealSpecSummaryEn}</label>
              <input required dir="ltr" className={adminInputClass} value={form.specSummary} onChange={(e) => setForm({ ...form, specSummary: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealIconKey}</label>
              <input required dir="ltr" className={adminInputClass} value={form.iconKey} onChange={(e) => setForm({ ...form, iconKey: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealOriginalPrice}</label>
              <input required type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.originalPrice} onChange={(e) => setForm({ ...form, originalPrice: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealPrice}</label>
              <input required type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.dealPrice} onChange={(e) => setForm({ ...form, dealPrice: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealMonthlyInstallment}</label>
              <input required type="number" step="0.01" dir="ltr" className={adminInputClass} value={form.monthlyInstallment} onChange={(e) => setForm({ ...form, monthlyInstallment: Number(e.target.value) || 0 })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminStartsAtLabel}</label>
              <input required type="datetime-local" dir="ltr" className={adminInputClass} value={form.startsAt} onChange={(e) => setForm({ ...form, startsAt: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminEndsAtLabel}</label>
              <input required type="datetime-local" dir="ltr" className={adminInputClass} value={form.endsAt} onChange={(e) => setForm({ ...form, endsAt: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminDealRating}</label>
              <input type="number" step="0.1" min="0" max="5" dir="ltr" className={adminInputClass} value={form.rating} onChange={(e) => setForm({ ...form, rating: Number(e.target.value) || 0 })} />
            </div>
          </div>
          <div className="flex items-center justify-between gap-2">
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
              <th className="px-4 py-3 font-medium">{t.adminDealsTab}</th>
              <th className="px-4 py-3 font-medium">{t.adminDealPrice}</th>
              <th className="px-4 py-3 font-medium">{t.adminEndsAtLabel}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {deals.length === 0 ? (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              deals.map((d) => (
                <tr key={d.id}>
                  <td className="px-4 py-3">
                    <div className="flex items-center gap-2">
                      <p className="font-semibold text-[var(--text-primary)]">
                        {locale === "ar" ? d.titleAr : d.titleEn}
                      </p>
                      {!d.active && (
                        <AdminStatusPill tone="neutral">{t.adminInactiveLabel}</AdminStatusPill>
                      )}
                    </div>
                    <p className="text-[11px] text-[var(--text-muted)]">
                      {d.brand} · <bdi dir="ltr">{d.categorySlug}</bdi>
                    </p>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular">
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-[var(--text-primary)]">
                        <bdi dir="ltr">{formatPrice(d.dealPrice)} {t.currency}</bdi>
                      </span>
                      <AdminStatusPill tone="negative">
                        <bdi dir="ltr">-{d.discountPercent}%</bdi>
                      </AdminStatusPill>
                    </div>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                    <bdi dir="ltr">{formatDateShort(d.endsAt, locale)}</bdi>
                  </td>
                  <td className="px-4 py-3 text-end">
                    <div className="inline-flex items-center gap-1">
                      <button type="button" onClick={() => openEdit(d)} aria-label={t.adminEditBtn} className="rounded-[8px] p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer">
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                      <button type="button" onClick={() => void handleDelete(d.id)} aria-label={t.adminDeleteBtn} className="rounded-[8px] p-1.5 text-[var(--negative)] hover:bg-[var(--bg-raised)] cursor-pointer">
                        <Trash2 className="h-3.5 w-3.5" />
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
