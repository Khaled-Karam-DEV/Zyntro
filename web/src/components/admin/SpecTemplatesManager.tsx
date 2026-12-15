"use client";

import React, { useState } from "react";
import { Pencil, Trash2, Plus, FlaskConical } from "lucide-react";
import {
  AdminCatalogCategory,
  AdminSpecFieldInput,
  AdminSpecOptionInput,
  AdminSpecTemplate,
  SpecFieldType,
  SpecValidationResult,
  zyntroApi,
} from "@/lib/api";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { adminInputClass, adminLabelClass, extractErrorMessage } from "./adminStyles";

interface Props {
  templates: AdminSpecTemplate[];
  categories: AdminCatalogCategory[];
  onChanged: () => Promise<void>;
  onFeedback: (msg: string | null, err: string | null) => void;
}

interface EditableField {
  uid: string;
  key: string;
  labelEn: string;
  labelAr: string;
  groupEn: string;
  groupAr: string;
  dataType: SpecFieldType;
  unitEn: string;
  unitAr: string;
  required: boolean;
  filterable: boolean;
  comparable: boolean;
  minValue: string;
  maxValue: string;
  optionsRaw: string;
  sortOrder: number;
}

let fieldUidCounter = 0;
function nextFieldUid(): string {
  fieldUidCounter += 1;
  return `spec-field-${fieldUidCounter}`;
}

const NEW_FIELD = (sortOrder: number): EditableField => ({
  uid: nextFieldUid(),
  key: "",
  labelEn: "",
  labelAr: "",
  groupEn: "General",
  groupAr: "عام",
  dataType: "TEXT",
  unitEn: "",
  unitAr: "",
  required: false,
  filterable: true,
  comparable: true,
  minValue: "",
  maxValue: "",
  optionsRaw: "",
  sortOrder,
});

function serializeOptions(opts: AdminSpecOptionInput[]): string {
  return opts
    .map((o) => `${o.value}:${o.labelEn}:${o.labelAr}${o.deprecated ? ":deprecated" : ""}`)
    .join(", ");
}

function parseOptions(raw: string): AdminSpecOptionInput[] {
  return raw
    .split(",")
    .map((item) => item.trim())
    .filter(Boolean)
    .map((item) => {
      const parts = item.split(":").map((p) => p.trim());
      const value = parts[0] ?? "";
      return {
        value,
        labelEn: parts[1] || value,
        labelAr: parts[2] || parts[1] || value,
        deprecated: parts[3] === "deprecated",
      };
    });
}

export function SpecTemplatesManager({ templates, categories, onChanged, onFeedback }: Props) {
  const [editing, setEditing] = useState<AdminSpecTemplate | null>(null);
  const [slug, setSlug] = useState("");
  const [nameEn, setNameEn] = useState("");
  const [nameAr, setNameAr] = useState("");
  const [descriptionEn, setDescriptionEn] = useState("");
  const [descriptionAr, setDescriptionAr] = useState("");
  const [active, setActive] = useState(true);
  const [fields, setFields] = useState<EditableField[]>([NEW_FIELD(1)]);
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);

  const [dryRunCategoryId, setDryRunCategoryId] = useState(categories[0]?.id ?? "");
  const [dryRunJson, setDryRunJson] = useState(
    '{\n  "screen_size_inch": 6.8,\n  "display_type": "LTPO_OLED",\n  "ram_gb": 12,\n  "storage_gb": 512,\n  "battery_mah": 5000\n}'
  );
  const [dryRunResult, setDryRunResult] = useState<SpecValidationResult | null>(null);
  const [validating, setValidating] = useState(false);

  function startCreate() {
    setEditing(null);
    setSlug("");
    setNameEn("");
    setNameAr("");
    setDescriptionEn("");
    setDescriptionAr("");
    setActive(true);
    setFields([NEW_FIELD(1)]);
  }

  function startEdit(tmpl: AdminSpecTemplate) {
    setEditing(tmpl);
    setSlug(tmpl.slug);
    setNameEn(tmpl.nameEn);
    setNameAr(tmpl.nameAr);
    setDescriptionEn(tmpl.descriptionEn ?? "");
    setDescriptionAr(tmpl.descriptionAr ?? "");
    setActive(tmpl.active);
    setFields(
      tmpl.fields.map((f) => ({
        uid: nextFieldUid(),
        key: f.key,
        labelEn: f.labelEn,
        labelAr: f.labelAr,
        groupEn: f.groupEn,
        groupAr: f.groupAr,
        dataType: f.dataType,
        unitEn: f.unitEn ?? "",
        unitAr: f.unitAr ?? "",
        required: f.required,
        filterable: f.filterable,
        comparable: f.comparable,
        minValue: f.minValue !== null ? String(f.minValue) : "",
        maxValue: f.maxValue !== null ? String(f.maxValue) : "",
        optionsRaw: serializeOptions(f.allowedValues),
        sortOrder: f.sortOrder,
      }))
    );
  }

  function updateField(index: number, patch: Partial<EditableField>) {
    setFields((prev) => prev.map((f, i) => (i === index ? { ...f, ...patch } : f)));
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const convertedFields: AdminSpecFieldInput[] = fields.map((f, idx) => ({
        key: f.key.trim(),
        labelEn: f.labelEn.trim(),
        labelAr: f.labelAr.trim(),
        groupEn: f.groupEn.trim(),
        groupAr: f.groupAr.trim(),
        dataType: f.dataType,
        unitEn: f.unitEn.trim() || null,
        unitAr: f.unitAr.trim() || null,
        required: f.required,
        filterable: f.filterable,
        comparable: f.comparable,
        allowedValues:
          f.dataType === "ENUM" || f.dataType === "MULTI_ENUM" ? parseOptions(f.optionsRaw) : [],
        minValue: f.dataType === "NUMBER" && f.minValue.trim() ? Number(f.minValue) : null,
        maxValue: f.dataType === "NUMBER" && f.maxValue.trim() ? Number(f.maxValue) : null,
        sortOrder: Number(f.sortOrder) || idx + 1,
      }));
      const payload = {
        slug: slug.trim(),
        nameEn: nameEn.trim(),
        nameAr: nameAr.trim(),
        descriptionEn: descriptionEn.trim() || null,
        descriptionAr: descriptionAr.trim() || null,
        active,
        fields: convertedFields,
      };
      if (editing) {
        await zyntroApi.adminUpdateSpecTemplate(editing.id, { ...payload, version: editing.version });
        onFeedback(`Updated template "${payload.slug}".`, null);
      } else {
        await zyntroApi.adminCreateSpecTemplate(payload);
        onFeedback(`Created template "${payload.slug}".`, null);
      }
      startCreate();
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete(tmpl: AdminSpecTemplate) {
    if (!window.confirm(`Delete spec template "${tmpl.slug}"?`)) return;
    setBusyId(tmpl.id);
    onFeedback(null, null);
    try {
      await zyntroApi.adminDeleteSpecTemplate(tmpl.id);
      onFeedback(`Deleted template "${tmpl.slug}".`, null);
      if (editing?.id === tmpl.id) startCreate();
      await onChanged();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDryRun() {
    const targetId = dryRunCategoryId || categories[0]?.id;
    if (!targetId) return;
    setValidating(true);
    setDryRunResult(null);
    onFeedback(null, null);
    try {
      const parsed: unknown = JSON.parse(dryRunJson);
      if (typeof parsed !== "object" || parsed === null || Array.isArray(parsed)) {
        onFeedback(null, 'Specs payload must be a JSON object (e.g. {"ram_gb": 12}).');
        return;
      }
      const res = await zyntroApi.adminValidateCategorySpecs(targetId, {
        specs: parsed as Record<string, unknown>,
        strict: true,
      });
      if (res.data) setDryRunResult(res.data);
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Invalid JSON payload or validation error."));
    } finally {
      setValidating(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="lg:col-span-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-medium text-[var(--text-primary)]">
              Spec Templates ({templates.length})
            </h2>
            {editing && (
              <Button size="sm" variant="outline" onClick={startCreate}>
                <Plus className="h-3.5 w-3.5" />
                <span>New template</span>
              </Button>
            )}
          </div>

          <div className="space-y-2">
            {templates.map((tmpl) => (
              <div
                key={tmpl.id}
                className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-3"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-medium text-[var(--text-primary)]">{tmpl.nameEn}</span>
                      <Badge variant="accent">v{tmpl.schemaVersion}</Badge>
                    </div>
                    <p className="font-mono-tabular text-[11px] text-[var(--text-muted)]">
                      {tmpl.slug} · {tmpl.fields.length} fields
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => startEdit(tmpl)}
                      className="rounded p-1.5 text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] cursor-pointer"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      disabled={busyId === tmpl.id}
                      onClick={() => handleDelete(tmpl)}
                      className="rounded p-1.5 text-[var(--negative)] hover:bg-red-500/10 cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>

        <form
          onSubmit={handleSave}
          className="lg:col-span-7 rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-4"
        >
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-medium text-[var(--text-primary)]">
              {editing ? `Edit Template (${editing.slug})` : "Create Spec Template"}
            </h3>
            <label className="flex items-center gap-1.5 text-xs text-[var(--text-secondary)]">
              <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} />
              <span>Active</span>
            </label>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className={adminLabelClass}>Slug</label>
              <input required value={slug} onChange={(e) => setSlug(e.target.value)} className={adminInputClass} />
            </div>
            <div>
              <label className={adminLabelClass}>Name (EN)</label>
              <input required value={nameEn} onChange={(e) => setNameEn(e.target.value)} className={adminInputClass} />
            </div>
            <div>
              <label className={adminLabelClass}>Name (AR)</label>
              <input required dir="rtl" value={nameAr} onChange={(e) => setNameAr(e.target.value)} className={adminInputClass} />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className={adminLabelClass}>Description (EN)</label>
              <input value={descriptionEn} onChange={(e) => setDescriptionEn(e.target.value)} className={adminInputClass} />
            </div>
            <div>
              <label className={adminLabelClass}>Description (AR)</label>
              <input dir="rtl" value={descriptionAr} onChange={(e) => setDescriptionAr(e.target.value)} className={adminInputClass} />
            </div>
          </div>

          <div className="space-y-2.5">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-[var(--text-primary)]">Dynamic Spec Fields</span>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => setFields((prev) => [...prev, NEW_FIELD(prev.length + 1)])}
              >
                <Plus className="h-3.5 w-3.5" />
                <span>Add field</span>
              </Button>
            </div>

            {fields.map((field, idx) => (
              <div
                key={field.uid}
                className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3 space-y-2"
              >
                <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                  <input
                    required
                    placeholder="snake_key"
                    value={field.key}
                    onChange={(e) => updateField(idx, { key: e.target.value })}
                    className={adminInputClass}
                  />
                  <input
                    required
                    placeholder="Label EN"
                    value={field.labelEn}
                    onChange={(e) => updateField(idx, { labelEn: e.target.value })}
                    className={adminInputClass}
                  />
                  <input
                    required
                    dir="rtl"
                    placeholder="Label AR"
                    value={field.labelAr}
                    onChange={(e) => updateField(idx, { labelAr: e.target.value })}
                    className={adminInputClass}
                  />
                  <select
                    value={field.dataType}
                    onChange={(e) => updateField(idx, { dataType: e.target.value as SpecFieldType })}
                    className={adminInputClass}
                  >
                    <option value="TEXT">TEXT</option>
                    <option value="NUMBER">NUMBER</option>
                    <option value="BOOLEAN">BOOLEAN</option>
                    <option value="ENUM">ENUM</option>
                    <option value="MULTI_ENUM">MULTI_ENUM</option>
                  </select>
                </div>

                <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                  <input
                    required
                    placeholder="Group EN"
                    value={field.groupEn}
                    onChange={(e) => updateField(idx, { groupEn: e.target.value })}
                    className={adminInputClass}
                  />
                  <input
                    required
                    dir="rtl"
                    placeholder="Group AR"
                    value={field.groupAr}
                    onChange={(e) => updateField(idx, { groupAr: e.target.value })}
                    className={adminInputClass}
                  />
                  <input
                    placeholder="Unit EN (optional)"
                    value={field.unitEn}
                    onChange={(e) => updateField(idx, { unitEn: e.target.value })}
                    className={adminInputClass}
                  />
                  <input
                    dir="rtl"
                    placeholder="Unit AR (optional)"
                    value={field.unitAr}
                    onChange={(e) => updateField(idx, { unitAr: e.target.value })}
                    className={adminInputClass}
                  />
                </div>

                {field.dataType === "NUMBER" && (
                  <div className="grid grid-cols-2 gap-2">
                    <input
                      type="number"
                      step="any"
                      placeholder="Min value"
                      value={field.minValue}
                      onChange={(e) => updateField(idx, { minValue: e.target.value })}
                      className={adminInputClass}
                    />
                    <input
                      type="number"
                      step="any"
                      placeholder="Max value"
                      value={field.maxValue}
                      onChange={(e) => updateField(idx, { maxValue: e.target.value })}
                      className={adminInputClass}
                    />
                  </div>
                )}

                {(field.dataType === "ENUM" || field.dataType === "MULTI_ENUM") && (
                  <input
                    placeholder="Options: VAL:Label EN:Label AR[:deprecated], ..."
                    value={field.optionsRaw}
                    onChange={(e) => updateField(idx, { optionsRaw: e.target.value })}
                    className={adminInputClass}
                  />
                )}

                <div className="flex flex-wrap items-center gap-3 text-[11px] text-[var(--text-secondary)]">
                  <label className="flex items-center gap-1">
                    <input
                      type="checkbox"
                      checked={field.required}
                      onChange={(e) => updateField(idx, { required: e.target.checked })}
                    />
                    <span>Required</span>
                  </label>
                  <label className="flex items-center gap-1">
                    <input
                      type="checkbox"
                      checked={field.filterable}
                      onChange={(e) => updateField(idx, { filterable: e.target.checked })}
                    />
                    <span>Filterable</span>
                  </label>
                  <label className="flex items-center gap-1">
                    <input
                      type="checkbox"
                      checked={field.comparable}
                      onChange={(e) => updateField(idx, { comparable: e.target.checked })}
                    />
                    <span>Comparable</span>
                  </label>
                  {fields.length > 1 && (
                    <button
                      type="button"
                      onClick={() => setFields((prev) => prev.filter((_, i) => i !== idx))}
                      className="ms-auto text-[var(--negative)] hover:underline cursor-pointer"
                    >
                      Remove
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>

          <div className="flex gap-2">
            <Button type="submit" disabled={saving} className="flex-1">
              {saving ? "Saving..." : editing ? "Save template" : "Create template"}
            </Button>
            {editing && (
              <Button type="button" variant="outline" onClick={startCreate}>
                Cancel
              </Button>
            )}
          </div>
        </form>
      </div>

      {/* Dry-Run Spec Payload Validator */}
      <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <FlaskConical className="h-4 w-4 text-[var(--accent)]" />
            <h3 className="text-sm font-medium text-[var(--text-primary)]">Dry-Run Product Spec Validator</h3>
          </div>
          <div className="flex items-center gap-2">
            <select
              value={dryRunCategoryId || categories[0]?.id || ""}
              onChange={(e) => setDryRunCategoryId(e.target.value)}
              className="h-8 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-2.5 text-xs text-[var(--text-primary)]"
            >
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.slug} ({cat.nameEn})
                </option>
              ))}
            </select>
            <Button size="sm" disabled={validating || categories.length === 0} onClick={handleDryRun}>
              {validating ? "Validating..." : "Validate JSON"}
            </Button>
          </div>
        </div>

        <textarea
          rows={4}
          value={dryRunJson}
          onChange={(e) => setDryRunJson(e.target.value)}
          className="w-full rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3 font-mono-tabular text-xs text-[var(--text-primary)] focus:outline-none focus:border-[var(--accent)]"
        />

        {dryRunResult && (
          <div className="rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] p-3 space-y-2 text-xs">
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant={dryRunResult.valid ? "positive" : "negative"}>
                {dryRunResult.valid ? "VALID PAYLOAD" : "VALIDATION FAILED"}
              </Badge>
              <span className="font-mono-tabular text-[var(--text-secondary)]">
                Template: {dryRunResult.specTemplateSlug} v{dryRunResult.schemaVersion}
              </span>
              {dryRunResult.inheritedFromCategorySlug && (
                <Badge variant="neutral">Inherited from {dryRunResult.inheritedFromCategorySlug}</Badge>
              )}
            </div>
            {Object.entries(dryRunResult.fieldErrors).map(([k, msg]) => (
              <div key={k} className="text-[var(--negative)] font-mono-tabular">
                {k}: {msg}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
