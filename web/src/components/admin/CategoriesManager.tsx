"use client";

import React, { useMemo, useState } from "react";
import { Pencil, Trash2, ArrowUpDown, Power, Plus } from "lucide-react";
import { AdminCatalogCategory, AdminSpecTemplate, zyntroApi } from "@/lib/api";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { adminInputClass, adminLabelClass, extractErrorMessage } from "./adminStyles";

interface Props {
  categories: AdminCatalogCategory[];
  templates: AdminSpecTemplate[];
  onChanged: () => Promise<void>;
  onFeedback: (msg: string | null, err: string | null) => void;
}

const EMPTY_FORM = {
  slug: "",
  parentId: "",
  nameEn: "",
  nameAr: "",
  descriptionEn: "",
  descriptionAr: "",
  iconKey: "smartphone",
  imageUrl: "",
  specTemplateId: "",
  sortOrder: 0,
  active: true,
};

export function CategoriesManager({ categories, templates, onChanged, onFeedback }: Props) {
  const [editing, setEditing] = useState<AdminCatalogCategory | null>(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [moveTargetId, setMoveTargetId] = useState<string | null>(null);
  const [moveParentId, setMoveParentId] = useState<string>("");
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);

  const templateMap = useMemo(() => {
    const map = new Map<string, AdminSpecTemplate>();
    templates.forEach((t) => map.set(t.id, t));
    return map;
  }, [templates]);

  const orderedCategories = useMemo(() => {
    const byParent = new Map<string, AdminCatalogCategory[]>();
    categories.forEach((cat) => {
      const key = cat.parentId ?? "__root__";
      const list = byParent.get(key) ?? [];
      list.push(cat);
      byParent.set(key, list);
    });
    const out: AdminCatalogCategory[] = [];
    const visit = (parentKey: string) => {
      const children = (byParent.get(parentKey) ?? []).slice().sort((a, b) => a.sortOrder - b.sortOrder);
      children.forEach((c) => {
        out.push(c);
        visit(c.id);
      });
    };
    visit("__root__");
    return out.length === categories.length ? out : categories;
  }, [categories]);

  function startCreate() {
    setEditing(null);
    setForm(EMPTY_FORM);
  }

  function startEdit(cat: AdminCatalogCategory) {
    setEditing(cat);
    setForm({
      slug: cat.slug,
      parentId: cat.parentId ?? "",
      nameEn: cat.nameEn,
      nameAr: cat.nameAr,
      descriptionEn: cat.descriptionEn ?? "",
      descriptionAr: cat.descriptionAr ?? "",
      iconKey: cat.iconKey,
      imageUrl: cat.imageUrl ?? "",
      specTemplateId: cat.specTemplateId ?? "",
      sortOrder: cat.sortOrder,
      active: cat.active,
    });
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const payload = {
        slug: form.slug.trim(),
        parentId: form.parentId || null,
        nameEn: form.nameEn.trim(),
        nameAr: form.nameAr.trim(),
        descriptionEn: form.descriptionEn.trim() || null,
        descriptionAr: form.descriptionAr.trim() || null,
        iconKey: form.iconKey.trim(),
        imageUrl: form.imageUrl.trim() || null,
        specTemplateId: form.specTemplateId || null,
        sortOrder: Number(form.sortOrder) || 0,
        active: form.active,
      };
      if (editing) {
        await zyntroApi.adminUpdateCategory(editing.id, { ...payload, version: editing.version });
        onFeedback(`Updated category "${payload.slug}".`, null);
      } else {
        await zyntroApi.adminCreateCategory(payload);
        onFeedback(`Created category "${payload.slug}".`, null);
      }
      startCreate();
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function handleMove(cat: AdminCatalogCategory) {
    setSaving(true);
    onFeedback(null, null);
    try {
      await zyntroApi.adminMoveCategory(cat.id, {
        newParentId: moveParentId || null,
        version: cat.version,
      });
      setMoveTargetId(null);
      onFeedback(`Moved "${cat.slug}".`, null);
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function handleToggleActive(cat: AdminCatalogCategory, cascade: boolean) {
    setBusyId(cat.id);
    onFeedback(null, null);
    try {
      await zyntroApi.adminSetCategoryActive(cat.id, !cat.active, cascade, cat.version);
      onFeedback(`${!cat.active ? "Enabled" : "Disabled"} "${cat.slug}".`, null);
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(cat: AdminCatalogCategory) {
    if (!window.confirm(`Delete category "${cat.slug}"?`)) return;
    setBusyId(cat.id);
    onFeedback(null, null);
    try {
      await zyntroApi.adminDeleteCategory(cat.id);
      onFeedback(`Deleted "${cat.slug}".`, null);
      if (editing?.id === cat.id) startCreate();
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
            Category Hierarchy ({categories.length})
          </h2>
          {editing && (
            <Button size="sm" variant="outline" onClick={startCreate}>
              <Plus className="h-3.5 w-3.5" />
              <span>New category</span>
            </Button>
          )}
        </div>

        <div className="overflow-x-auto rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)]">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[var(--border-hairline)] bg-[var(--bg-raised)] text-[var(--text-muted)]">
              <tr>
                <th className="px-3 py-2.5 font-medium">Category</th>
                <th className="px-3 py-2.5 font-medium">Spec Template</th>
                <th className="px-3 py-2.5 font-medium">Status</th>
                <th className="px-3 py-2.5 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--border-hairline)]">
              {orderedCategories.map((cat) => {
                const tmpl = cat.specTemplateId ? templateMap.get(cat.specTemplateId) : null;
                return (
                  <React.Fragment key={cat.id}>
                    <tr className="hover:bg-[var(--bg-raised)]/40">
                      <td className="px-3 py-2.5">
                        <div style={{ paddingInlineStart: `${(cat.level - 1) * 16}px` }}>
                          <div className="flex items-center gap-1.5 font-medium text-[var(--text-primary)]">
                            <span className="font-mono-tabular text-[10px] text-[var(--text-muted)]">
                              L{cat.level}
                            </span>
                            <span>{cat.nameEn}</span>
                          </div>
                          <div className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
                            {cat.slug}
                          </div>
                        </div>
                      </td>
                      <td className="px-3 py-2.5 text-[var(--text-secondary)]">
                        {tmpl ? (
                          <Badge variant="accent">{tmpl.slug}</Badge>
                        ) : (
                          <span className="text-[11px] text-[var(--text-muted)]">Inherited / none</span>
                        )}
                      </td>
                      <td className="px-3 py-2.5">
                        <Badge variant={cat.active ? "positive" : "neutral"}>
                          {cat.active ? "Active" : "Disabled"}
                        </Badge>
                      </td>
                      <td className="px-3 py-2.5">
                        <div className="flex items-center justify-end gap-1">
                          <button
                            type="button"
                            title="Edit"
                            onClick={() => startEdit(cat)}
                            className="rounded p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer"
                          >
                            <Pencil className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            title="Move parent"
                            onClick={() => {
                              setMoveTargetId(moveTargetId === cat.id ? null : cat.id);
                              setMoveParentId(cat.parentId ?? "");
                            }}
                            className="rounded p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer"
                          >
                            <ArrowUpDown className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={busyId === cat.id}
                            title={cat.active ? "Disable (with children)" : "Enable"}
                            onClick={() => handleToggleActive(cat, cat.active)}
                            className="rounded p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                          >
                            <Power className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={busyId === cat.id}
                            title="Delete"
                            onClick={() => handleDelete(cat)}
                            className="rounded p-1.5 text-[var(--negative)] hover:bg-red-500/10 cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </td>
                    </tr>
                    {moveTargetId === cat.id && (
                      <tr className="bg-[var(--bg-raised)]/60">
                        <td colSpan={4} className="px-3 py-2">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="text-[11px] font-medium text-[var(--text-secondary)]">
                              Move &ldquo;{cat.slug}&rdquo; under:
                            </span>
                            <select
                              value={moveParentId}
                              onChange={(e) => setMoveParentId(e.target.value)}
                              className="h-8 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-2 text-xs text-[var(--text-primary)]"
                            >
                              <option value="">(Root Department - Level 1)</option>
                              {categories
                                .filter((c) => c.id !== cat.id && c.level < 3)
                                .map((c) => (
                                  <option key={c.id} value={c.id}>
                                    L{c.level} {c.nameEn} ({c.slug})
                                  </option>
                                ))}
                            </select>
                            <Button size="sm" disabled={saving} onClick={() => handleMove(cat)}>
                              Apply move
                            </Button>
                            <Button size="sm" variant="ghost" onClick={() => setMoveTargetId(null)}>
                              Cancel
                            </Button>
                          </div>
                        </td>
                      </tr>
                    )}
                  </React.Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      <form
        onSubmit={handleSubmit}
        className="lg:col-span-5 h-fit rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-3"
      >
        <h3 className="text-sm font-medium text-[var(--text-primary)]">
          {editing ? `Edit Category (${editing.slug})` : "Create Category"}
        </h3>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={adminLabelClass}>Slug</label>
            <input
              required
              value={form.slug}
              onChange={(e) => setForm({ ...form, slug: e.target.value })}
              placeholder="gaming-monitors"
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Parent Category</label>
            <select
              value={form.parentId}
              onChange={(e) => setForm({ ...form, parentId: e.target.value })}
              className={adminInputClass}
            >
              <option value="">Root (Level 1)</option>
              {categories
                .filter((c) => c.id !== editing?.id && c.level < 3)
                .map((c) => (
                  <option key={c.id} value={c.id}>
                    L{c.level} - {c.nameEn}
                  </option>
                ))}
            </select>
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
            <label className={adminLabelClass}>Description (EN)</label>
            <input
              value={form.descriptionEn}
              onChange={(e) => setForm({ ...form, descriptionEn: e.target.value })}
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Description (AR)</label>
            <input
              dir="rtl"
              value={form.descriptionAr}
              onChange={(e) => setForm({ ...form, descriptionAr: e.target.value })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3">
          <div>
            <label className={adminLabelClass}>Icon Key</label>
            <input
              required
              value={form.iconKey}
              onChange={(e) => setForm({ ...form, iconKey: e.target.value })}
              className={adminInputClass}
            />
          </div>
          <div>
            <label className={adminLabelClass}>Spec Template</label>
            <select
              value={form.specTemplateId}
              onChange={(e) => setForm({ ...form, specTemplateId: e.target.value })}
              className={adminInputClass}
            >
              <option value="">Inherit from parent</option>
              {templates.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.slug}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className={adminLabelClass}>Sort Order</label>
            <input
              type="number"
              value={form.sortOrder}
              onChange={(e) => setForm({ ...form, sortOrder: Number(e.target.value) })}
              className={adminInputClass}
            />
          </div>
        </div>

        <div>
          <label className={adminLabelClass}>Image URL (optional, / or https://)</label>
          <input
            value={form.imageUrl}
            onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
            placeholder="/images/categories/phones.jpg"
            className={adminInputClass}
          />
        </div>

        <label className="flex items-center gap-2 text-xs text-[var(--text-secondary)]">
          <input
            type="checkbox"
            checked={form.active}
            onChange={(e) => setForm({ ...form, active: e.target.checked })}
          />
          <span>Active in public catalog</span>
        </label>

        <div className="flex gap-2 pt-1">
          <Button type="submit" disabled={saving} className="flex-1">
            {saving ? "Saving..." : editing ? "Save category" : "Create category"}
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
