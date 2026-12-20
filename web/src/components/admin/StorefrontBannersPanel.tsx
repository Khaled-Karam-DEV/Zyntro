"use client";

import React, { useState } from "react";
import { Pencil, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { AdminHeroBannerDto, adminApi, HeroBannerRequest } from "@/lib/adminApi";
import { sanitizeImageSrc } from "@/lib/format";
import {
  adminCardClass,
  adminInputClass,
  adminLabelClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "./adminStyles";
import { AdminStatusPill } from "./AdminStatusBadge";

const EMPTY_BANNER: HeroBannerRequest = {
  titleEn: "",
  titleAr: "",
  subtitleEn: "",
  subtitleAr: "",
  imageUrl: "",
  ctaLabelEn: "Shop now",
  ctaLabelAr: "تسوق الآن",
  ctaLink: "/categories",
  startsAt: null,
  endsAt: null,
  sortOrder: 0,
  defaultBanner: false,
  active: true,
};

function toLocalInput(iso: string | null | undefined): string {
  if (!iso) return "";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : d.toISOString().slice(0, 16);
}

export function StorefrontBannersPanel({
  banners,
  onChanged,
  onFeedback,
}: {
  banners: AdminHeroBannerDto[];
  onChanged: () => Promise<void>;
  onFeedback: (msg: string | null, err: string | null) => void;
}) {
  const { locale, t } = useApp();
  const [editingId, setEditingId] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState<HeroBannerRequest>(EMPTY_BANNER);
  const [saving, setSaving] = useState(false);

  const openCreate = () => {
    setEditingId(null);
    setForm({ ...EMPTY_BANNER, sortOrder: banners.length });
    setFormOpen(true);
  };

  const openEdit = (b: AdminHeroBannerDto) => {
    setEditingId(b.id);
    setForm({
      titleEn: b.titleEn,
      titleAr: b.titleAr,
      subtitleEn: b.subtitleEn,
      subtitleAr: b.subtitleAr,
      imageUrl: b.imageUrl,
      ctaLabelEn: b.ctaLabelEn,
      ctaLabelAr: b.ctaLabelAr,
      ctaLink: b.ctaLink,
      startsAt: b.startsAt,
      endsAt: b.endsAt,
      sortOrder: b.sortOrder,
      defaultBanner: b.defaultBanner,
      active: b.active,
    });
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const payload: HeroBannerRequest = {
        ...form,
        startsAt: form.startsAt ? new Date(form.startsAt).toISOString() : null,
        endsAt: form.endsAt ? new Date(form.endsAt).toISOString() : null,
      };
      if (editingId) {
        await adminApi.updateBanner(editingId, payload);
      } else {
        await adminApi.createBanner(payload);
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
      await adminApi.deleteBanner(id);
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
          <span>{t.adminNewBannerBtn}</span>
        </Button>
      </div>

      {formOpen && (
        <form onSubmit={handleSave} className={`${adminCardClass} space-y-3`}>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className={adminLabelClass}>{t.adminBannerTitleEn}</label>
              <input required className={adminInputClass} value={form.titleEn} onChange={(e) => setForm({ ...form, titleEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerTitleAr}</label>
              <input required className={adminInputClass} value={form.titleAr} onChange={(e) => setForm({ ...form, titleAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerSubtitleEn}</label>
              <input required className={adminInputClass} value={form.subtitleEn} onChange={(e) => setForm({ ...form, subtitleEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerSubtitleAr}</label>
              <input required className={adminInputClass} value={form.subtitleAr} onChange={(e) => setForm({ ...form, subtitleAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerCtaLabelEn}</label>
              <input required className={adminInputClass} value={form.ctaLabelEn} onChange={(e) => setForm({ ...form, ctaLabelEn: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerCtaLabelAr}</label>
              <input required className={adminInputClass} value={form.ctaLabelAr} onChange={(e) => setForm({ ...form, ctaLabelAr: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminBannerCtaLink}</label>
              <input required dir="ltr" className={adminInputClass} value={form.ctaLink} onChange={(e) => setForm({ ...form, ctaLink: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminImageUrlLabel}</label>
              <input required dir="ltr" className={adminInputClass} value={form.imageUrl} onChange={(e) => setForm({ ...form, imageUrl: e.target.value })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminStartsAtLabel}</label>
              <input type="datetime-local" dir="ltr" className={adminInputClass} value={toLocalInput(form.startsAt)} onChange={(e) => setForm({ ...form, startsAt: e.target.value || null })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminEndsAtLabel}</label>
              <input type="datetime-local" dir="ltr" className={adminInputClass} value={toLocalInput(form.endsAt)} onChange={(e) => setForm({ ...form, endsAt: e.target.value || null })} />
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminSortOrderLabel}</label>
              <input type="number" dir="ltr" className={adminInputClass} value={form.sortOrder} onChange={(e) => setForm({ ...form, sortOrder: Number(e.target.value) || 0 })} />
            </div>
            <div className="flex items-end gap-4 pb-2 text-xs">
              <label className="inline-flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={form.defaultBanner} onChange={(e) => setForm({ ...form, defaultBanner: e.target.checked })} />
                <span>{t.adminIsDefaultLabel}</span>
              </label>
              <label className="inline-flex items-center gap-2 cursor-pointer">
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
              <th className="px-4 py-3 font-medium">{t.adminBannersTab}</th>
              <th className="px-4 py-3 font-medium">{t.adminBannerCtaLink}</th>
              <th className="px-4 py-3 font-medium">{t.adminStatusCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {banners.length === 0 ? (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              banners.map((b) => {
                const img = sanitizeImageSrc(b.imageUrl, "");
                const title = locale === "ar" ? b.titleAr : b.titleEn;
                const subtitle = locale === "ar" ? b.subtitleAr : b.subtitleEn;
                return (
                  <tr key={b.id}>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        <div className="h-10 w-16 shrink-0 overflow-hidden rounded-[8px] bg-[var(--bg-raised)]">
                          {img && <img src={img} alt={title} className="h-full w-full object-cover" />}
                        </div>
                        <div className="min-w-0">
                          <p className="font-semibold text-[var(--text-primary)] truncate">{title}</p>
                          <p className="text-[11px] text-[var(--text-muted)] truncate">{subtitle}</p>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                      <bdi dir="ltr">{b.ctaLink}</bdi>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap items-center gap-1">
                        {b.defaultBanner && (
                          <AdminStatusPill tone="accent">{t.adminIsDefaultLabel}</AdminStatusPill>
                        )}
                        <AdminStatusPill tone={b.active ? "positive" : "neutral"}>
                          {b.active ? t.adminActiveLabel : t.adminInactiveLabel}
                        </AdminStatusPill>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-end">
                      <div className="inline-flex items-center gap-1">
                        <button type="button" onClick={() => openEdit(b)} aria-label={t.adminEditBtn} className="rounded-[8px] p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer">
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                        <button type="button" onClick={() => void handleDelete(b.id)} aria-label={t.adminDeleteBtn} className="rounded-[8px] p-1.5 text-[var(--negative)] hover:bg-[var(--bg-raised)] cursor-pointer">
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
