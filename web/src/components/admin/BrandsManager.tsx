"use client";

import React, { useState } from "react";
import { Pencil, Trash2, Plus } from "lucide-react";
import { AdminCatalogBrand, zyntroApi } from "@/lib/api";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { adminInputClass, adminLabelClass, extractErrorMessage } from "./adminStyles";

interface Props {
  brands: AdminCatalogBrand[];
  onChanged: () => Promise<void>;
  onFeedback: (msg: string | null, err: string | null) => void;
}

const EMPTY_BRAND = {
  slug: "",
  nameEn: "",
  nameAr: "",
  logoUrl: "",
  countryOfOrigin: "",
  officialWarrantyEn: "",
  officialWarrantyAr: "",
  categorySlugsRaw: "",
  featured: false,
  sortOrder: 0,
  active: true,
};

export function BrandsManager({ brands, onChanged, onFeedback }: Props) {
  const [editing, setEditing] = useState<AdminCatalogBrand | null>(null);
  const [form, setForm] = useState(EMPTY_BRAND);
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);

  function startCreate() {
    setEditing(null);
    setForm(EMPTY_BRAND);
  }

  function startEdit(brand: AdminCatalogBrand) {
    setEditing(brand);
    setForm({
      slug: brand.slug,
      nameEn: brand.nameEn,
      nameAr: brand.nameAr,
      logoUrl: brand.logoUrl ?? "",
      countryOfOrigin: brand.countryOfOrigin ?? "",
      officialWarrantyEn: brand.officialWarrantyEn ?? "",
      officialWarrantyAr: brand.officialWarrantyAr ?? "",
      categorySlugsRaw: brand.categorySlugs.join(", "),
      featured: brand.featured,
      sortOrder: brand.sortOrder,
      active: brand.active,
    });
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const categorySlugs = form.categorySlugsRaw
        .split(",")
        .map((s) => s.trim())
        .filter(Boolean);
      const payload = {
        slug: form.slug.trim(),
        nameEn: form.nameEn.trim(),
        nameAr: form.nameAr.trim(),
        logoUrl: form.logoUrl.trim() || null,
        countryOfOrigin: form.countryOfOrigin.trim() || null,
        officialWarrantyEn: form.officialWarrantyEn.trim() || null,
        officialWarrantyAr: form.officialWarrantyAr.trim() || null,
        categorySlugs,
        featured: form.featured,
        sortOrder: Number(form.sortOrder) || 0,
        active: form.active,
      };
      if (editing) {
        await zyntroApi.adminUpdateBrand(editing.id, { ...payload, version: editing.version });
        onFeedback(`Updated brand "${payload.slug}".`, null);
      } else {
        await zyntroApi.adminCreateBrand(payload);
        onFeedback(`Created brand "${payload.slug}".`, null);
      }
      startCreate();
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete(brand: AdminCatalogBrand) {
    setBusyId(brand.id);
    onFeedback(null, null);
    try {
      await zyntroApi.adminDeleteBrand(brand.id);
      onFeedback(`Deleted brand "${brand.slug}".`, null);
      if (editing?.id === brand.id) startCreate();
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
      <div className="lg:col-span-7 space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-medium text-[var(--text-primary)]">
            Official Brands ({brands.length})
          </h2>
          {editing && (
            <Button size="sm" variant="outline" onClick={startCreate}>
              <Plus className="h-3.5 w-3.5" />
              <span>New brand</span>
            </Button>
          )}
        </div>

        <div className="overflow-x-auto rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)]">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[var(--border-hairline)] bg-[var(--bg-raised)] text-[var(--text-muted)]">
              <tr>
                <th className="px-3 py-2.5 font-medium">Brand</th>
                <th className="px-3 py-2.5 font-medium">Categories</th>
                <th className="px-3 py-2.5 font-medium">Status</th>
                <th className="px-3 py-2.5 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--border-hairline)]">
              {brands.map((brand) => (
                <tr key={brand.id} className="hover:bg-[var(--bg-raised)]/40">
                  <td className="px-3 py-2.5">
                    <div className="font-medium text-[var(--text-primary)]">
                      {brand.nameEn} <span className="text-[var(--text-muted)]">/ {brand.nameAr}</span>
                    </div>
                    <div className="font-mono-tabular text-[11px] text-[var(--text-muted)]">{brand.slug}</div>
                  </td>
                  <td className="px-3 py-2.5">
                    <div className="flex flex-wrap gap-1">
                      {brand.categorySlugs.map((slug) => (
                        <Badge key={slug} variant="neutral">
                          {slug}
                        </Badge>
                      ))}
                    </div>
                  </td>
                  <td className="px-3 py-2.5">
                    <Badge variant={brand.active ? "positive" : "neutral"}>
                      {brand.active ? (brand.featured ? "Featured" : "Active") : "Disabled"}
                    </Badge>
                  </td>
                  <td className="px-3 py-2.5 text-right">
                    <div className="inline-flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => startEdit(brand)}
                        className="rounded p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        disabled={busyId === brand.id}
                        onClick={() => handleDelete(brand)}
                        className="rounded p-1.5 text-[var(--negative)] hover:bg-red-500/10 cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <form
        onSubmit={handleSubmit}
        className="lg:col-span-5 h-fit rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-3"
      >
        <h3 className="text-sm font-medium text-[var(--text-primary)]">
          {editing ? `Edit Brand (${editing.slug})` : "Create Brand"}
        </h3>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={adminLabelClass}>Slug</label>
            <input
              required
              value={form.slug}
              onChange={(e) => setForm({ ...form, slug: e.target.value })}
              placeholder="lenovo"
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Country of Origin</label>
            <input
              value={form.countryOfOrigin}
              onChange={(e) => setForm({ ...form, countryOfOrigin: e.target.value })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={adminLabelClass}>Name (EN)</label>
            <input
              required
              value={form.nameEn}
              onChange={(e) => setForm({ ...form, nameEn: e.target.value })}
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Name (AR)</label>
            <input
              required
              dir="rtl"
              value={form.nameAr}
              onChange={(e) => setForm({ ...form, nameAr: e.target.value })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={adminLabelClass}>Warranty (EN)</label>
            <input
              value={form.officialWarrantyEn}
              onChange={(e) => setForm({ ...form, officialWarrantyEn: e.target.value })}
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Warranty (AR)</label>
            <input
              dir="rtl"
              value={form.officialWarrantyAr}
              onChange={(e) => setForm({ ...form, officialWarrantyAr: e.target.value })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={adminLabelClass}>Category Slugs (comma separated)</label>
            <input
              value={form.categorySlugsRaw}
              onChange={(e) => setForm({ ...form, categorySlugsRaw: e.target.value })}
              placeholder="phones, laptops"
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Logo URL (/ or https://)</label>
            <input
              value={form.logoUrl}
              onChange={(e) => setForm({ ...form, logoUrl: e.target.value })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-4 text-xs text-[var(--text-secondary)]">
          <label className="flex items-center gap-1.5">
            <input
              type="checkbox"
              checked={form.featured}
              onChange={(e) => setForm({ ...form, featured: e.target.checked })}
            />
            <span>Featured</span>
          </label>
          <label className="flex items-center gap-1.5">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
            />
            <span>Active</span>
          </label>
          <div className="flex items-center gap-2 ms-auto">
            <span className="text-[11px] text-[var(--text-muted)]">Order:</span>
            <input
              type="number"
              value={form.sortOrder}
              onChange={(e) => setForm({ ...form, sortOrder: Number(e.target.value) })}
              className="h-8 w-16 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-2 text-xs"
            />
          </div>
        </div>

        <div className="flex gap-2 pt-1">
          <Button type="submit" disabled={saving} className="flex-1">
            {saving ? "Saving..." : editing ? "Save brand" : "Create brand"}
          </Button>
          {editing && (
            <Button type="button" variant="outline" onClick={startCreate}>
              Cancel
            </Button>
          )}
        </div>
      </form>
    </div>
  );
}
