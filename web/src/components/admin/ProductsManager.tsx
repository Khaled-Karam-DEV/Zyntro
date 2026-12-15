"use client";

import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Plus, Trash2, Upload } from "lucide-react";
import { Button } from "@/components/ui/Button";
import {
  AdminCatalogBrand,
  AdminCatalogCategory,
  AdminProductMediaInput,
  AdminProductSummary,
  AdminProductVariantInput,
  AdminSpecTemplate,
  ProductKeyFeatureGroup,
  ProductStatus,
  WarrantyType,
  zyntroApi,
} from "@/lib/api";
import { AdminPagination } from "./AdminPagination";
import { adminInputClass, adminLabelClass, extractErrorMessage } from "./adminStyles";
import { formatPrice } from "@/lib/format";

interface ProductsManagerProps {
  categories: AdminCatalogCategory[];
  brands: AdminCatalogBrand[];
  templates: AdminSpecTemplate[];
  onFeedback: (msg: string | null, err: string | null) => void;
}

type VariantRowState = AdminProductVariantInput & { _uid: string };

let variantUidSeq = 0;
function nextVariantUid(): string {
  variantUidSeq += 1;
  return `variant-row-${variantUidSeq}`;
}

const emptyVariant = (idx: number): VariantRowState => ({
  _uid: nextVariantUid(),
  sku: `ZYN-SKU-${idx + 1}`,
  labelEn: "Standard",
  labelAr: "قياسي",
  options: [],
  price: 9999,
  compareAtPrice: null,
  stockQuantity: 10,
  active: true,
  defaultVariant: idx === 0,
  imageKeys: [],
});

export function ProductsManager({ categories, brands, templates, onFeedback }: ProductsManagerProps) {
  const [products, setProducts] = useState<AdminProductSummary[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalItems, setTotalItems] = useState(0);
  const [filterStatus, setFilterStatus] = useState<ProductStatus | "">("");
  const [filterCategory, setFilterCategory] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [loadingList, setLoadingList] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);
  const listSeqRef = useRef(0);
  const editSeqRef = useRef(0);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [version, setVersion] = useState<number | null>(null);
  const [slug, setSlug] = useState("");
  const [categoryId, setCategoryId] = useState(categories[0]?.id ?? "");
  const [brandId, setBrandId] = useState(brands[0]?.id ?? "");
  const [modelNumber, setModelNumber] = useState("");
  const [nameEn, setNameEn] = useState("");
  const [nameAr, setNameAr] = useState("");
  const [shortDescriptionEn, setShortDescriptionEn] = useState("");
  const [shortDescriptionAr, setShortDescriptionAr] = useState("");
  const [descriptionEn, setDescriptionEn] = useState("");
  const [descriptionAr, setDescriptionAr] = useState("");
  const [status, setStatus] = useState<ProductStatus>("DRAFT");
  const [featured, setFeatured] = useState(false);

  const [gallery, setGallery] = useState<AdminProductMediaInput[]>([]);
  const [variants, setVariants] = useState<VariantRowState[]>(() => [emptyVariant(0)]);
  const [specs, setSpecs] = useState<Record<string, unknown>>({});
  const [keyFeatures, setKeyFeatures] = useState<ProductKeyFeatureGroup[]>([]);

  const [hasWarranty, setHasWarranty] = useState(true);
  const [durationMonths, setDurationMonths] = useState(12);
  const [warrantyType, setWarrantyType] = useState<WarrantyType>("MANUFACTURER");
  const [providerEn, setProviderEn] = useState("Authorized Service Egypt");
  const [providerAr, setProviderAr] = useState("الوكيل الرسمي المعتمد في مصر");
  const [notesEn, setNotesEn] = useState("");
  const [notesAr, setNotesAr] = useState("");

  const [uploading, setUploading] = useState(false);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(searchQuery.trim());
    }, 300);
    return () => window.clearTimeout(timer);
  }, [searchQuery]);

  const loadProducts = useCallback(async () => {
    const reqSeq = ++listSeqRef.current;
    setLoadingList(true);
    try {
      const res = await zyntroApi.adminListProducts({
        status: filterStatus === "" ? undefined : filterStatus,
        categoryId: filterCategory || undefined,
        query: debouncedQuery || undefined,
        page,
        size: 12,
      });
      if (reqSeq !== listSeqRef.current) return;
      if (res.data) {
        setProducts(res.data.items);
        setTotalPages(Math.max(1, res.data.totalPages));
        setTotalItems(res.data.totalItems);
      }
    } catch (err) {
      if (reqSeq !== listSeqRef.current) return;
      onFeedback(null, extractErrorMessage(err, "Failed to load products."));
    } finally {
      if (reqSeq === listSeqRef.current) {
        setLoadingList(false);
      }
    }
  }, [filterStatus, filterCategory, debouncedQuery, page, onFeedback]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  // Resolve nearest-ancestor spec template for the chosen category.
  const resolvedTemplate = useMemo(() => {
    const byId = new Map(categories.map((c) => [c.id, c]));
    let cur = byId.get(categoryId);
    let guard = 0;
    while (cur && guard++ < 5) {
      if (cur.specTemplateId) {
        const found = templates.find((t) => t.id === cur?.specTemplateId);
        if (found) return found;
      }
      cur = cur.parentId ? byId.get(cur.parentId) : undefined;
    }
    return null;
  }, [categories, templates, categoryId]);

  const resetForm = () => {
    setEditingId(null);
    setVersion(null);
    setSlug("");
    setCategoryId(categories[0]?.id ?? "");
    setBrandId(brands[0]?.id ?? "");
    setModelNumber("");
    setNameEn("");
    setNameAr("");
    setShortDescriptionEn("");
    setShortDescriptionAr("");
    setDescriptionEn("");
    setDescriptionAr("");
    setStatus("DRAFT");
    setFeatured(false);
    setGallery([]);
    setVariants([emptyVariant(0)]);
    setSpecs({});
    setKeyFeatures([]);
    setHasWarranty(true);
    setDurationMonths(12);
    setWarrantyType("MANUFACTURER");
    setProviderEn("Authorized Service Egypt");
    setProviderAr("الوكيل الرسمي المعتمد في مصر");
    setNotesEn("");
    setNotesAr("");
  };

  const handleEdit = async (id: string) => {
    const reqSeq = ++editSeqRef.current;
    try {
      const res = await zyntroApi.adminGetProduct(id);
      if (reqSeq !== editSeqRef.current) return;
      const p = res.data;
      if (!p) return;
      setEditingId(p.id);
      setVersion(p.version);
      setSlug(p.slug);
      setCategoryId(p.categoryId);
      setBrandId(p.brandId);
      setModelNumber(p.modelNumber ?? "");
      setNameEn(p.nameEn);
      setNameAr(p.nameAr);
      setShortDescriptionEn(p.shortDescriptionEn ?? "");
      setShortDescriptionAr(p.shortDescriptionAr ?? "");
      setDescriptionEn(p.descriptionEn ?? "");
      setDescriptionAr(p.descriptionAr ?? "");
      setStatus(p.status);
      setFeatured(p.featured);
      setGallery(p.gallery ?? []);
      setVariants(
        p.variants.length > 0
          ? p.variants.map((v) => ({ ...v, _uid: v.id ?? nextVariantUid() }))
          : [emptyVariant(0)]
      );
      setSpecs(p.specs ?? {});
      setKeyFeatures(p.keyFeatures ?? []);
      if (p.warranty) {
        setHasWarranty(true);
        setDurationMonths(p.warranty.durationMonths);
        setWarrantyType(p.warranty.type);
        setProviderEn(p.warranty.providerEn);
        setProviderAr(p.warranty.providerAr);
        setNotesEn(p.warranty.notesEn ?? "");
        setNotesAr(p.warranty.notesAr ?? "");
      } else {
        setHasWarranty(false);
      }
      onFeedback(null, null);
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Failed to load product detail."));
    }
  };

  const ALLOWED_IMAGE_MIME_TYPES = new Set([
    "image/jpeg",
    "image/png",
    "image/webp",
    "image/avif",
  ]);
  const MAX_MEDIA_FILE_BYTES = 5 * 1024 * 1024;
  const MAX_GALLERY_ITEMS = 12;

  const handleUploadImage = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    if (!ALLOWED_IMAGE_MIME_TYPES.has(file.type)) {
      onFeedback(null, "Unsupported image type. Use JPEG, PNG, WebP, or AVIF.");
      return;
    }
    if (file.size <= 0 || file.size > MAX_MEDIA_FILE_BYTES) {
      onFeedback(null, "Image file size must be between 1 byte and 5 MB.");
      return;
    }
    if (gallery.length >= MAX_GALLERY_ITEMS) {
      onFeedback(null, `Gallery supports at most ${MAX_GALLERY_ITEMS} images per product.`);
      return;
    }
    setUploading(true);
    onFeedback(null, null);
    try {
      const presignRes = await zyntroApi.adminPresignMediaUpload({
        filename: file.name,
        contentType: file.type,
        fileSizeBytes: file.size,
      });
      const presign = presignRes.data;
      if (!presign) throw new Error("Missing presign response.");
      if (!/^https?:\/\//i.test(presign.uploadUrl)) {
        throw new Error("Invalid presigned upload URL scheme.");
      }

      const putResp = await fetch(presign.uploadUrl, {
        method: "PUT",
        credentials: "omit",
        signal: AbortSignal.timeout(30000),
        headers: presign.requiredHeaders,
        body: file,
      });
      if (!putResp.ok) {
        throw new Error(`MinIO upload failed (HTTP ${putResp.status}).`);
      }

      setGallery((prev) => [
        ...prev,
        {
          objectKey: presign.objectKey,
          url: presign.publicUrl,
          altEn: nameEn || file.name,
          altAr: nameAr || file.name,
          sortOrder: prev.length,
          primary: prev.length === 0,
        },
      ]);
      onFeedback(`Uploaded image to MinIO: ${presign.objectKey}`, null);
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "MinIO upload failed."));
    } finally {
      setUploading(false);
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    onFeedback(null, null);
    try {
      const payload = {
        slug,
        categoryId,
        brandId,
        modelNumber: modelNumber.trim() || null,
        nameEn,
        nameAr,
        shortDescriptionEn: shortDescriptionEn.trim() || null,
        shortDescriptionAr: shortDescriptionAr.trim() || null,
        descriptionEn: descriptionEn.trim() || null,
        descriptionAr: descriptionAr.trim() || null,
        status,
        featured,
        gallery: gallery.map((g, idx) => ({
          objectKey: g.objectKey,
          altEn: g.altEn ?? null,
          altAr: g.altAr ?? null,
          sortOrder: idx,
          primary: g.primary,
        })),
        variants: variants.map(({ _uid, ...rest }) => {
          void _uid;
          return rest;
        }),
        specs,
        keyFeatures,
        warranty: hasWarranty
          ? {
              durationMonths,
              type: warrantyType,
              providerEn,
              providerAr,
              notesEn: notesEn.trim() || null,
              notesAr: notesAr.trim() || null,
            }
          : null,
        version,
      };
      if (editingId) {
        await zyntroApi.adminUpdateProduct(editingId, payload);
        onFeedback("Product updated in MongoDB.", null);
      } else {
        await zyntroApi.adminCreateProduct(payload);
        onFeedback("Product created in MongoDB.", null);
      }
      resetForm();
      await loadProducts();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Failed to save product."));
    } finally {
      setSaving(false);
    }
  };

  const handleQuickStatus = async (item: AdminProductSummary, nextStatus: ProductStatus) => {
    setBusyId(item.id);
    try {
      await zyntroApi.adminUpdateProductStatus(item.id, nextStatus, item.version);
      onFeedback(`Updated '${item.slug}' to ${nextStatus}.`, null);
      await loadProducts();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Status toggle failed."));
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (id: string, targetSlug: string) => {
    if (!window.confirm(`Delete product "${targetSlug}"?`)) return;
    setBusyId(id);
    try {
      await zyntroApi.adminDeleteProduct(id);
      if (editingId === id) resetForm();
      onFeedback(`Deleted product '${targetSlug}'.`, null);
      await loadProducts();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Failed to delete product."));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
      {/* Left: Paginated Products Table */}
      <div className="lg:col-span-6 space-y-3">
        <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-medium text-[var(--text-primary)]">
              Products ({totalItems})
            </h2>
            <Button size="sm" variant="secondary" onClick={resetForm}>
              + New Product
            </Button>
          </div>

          <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
            <input
              type="text"
              placeholder="Search name, slug, SKU..."
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setPage(0);
              }}
              className={adminInputClass}
            />
            <select
              value={filterStatus}
              onChange={(e) => {
                setFilterStatus(e.target.value as ProductStatus | "");
                setPage(0);
              }}
              className={adminInputClass}
            >
              <option value="">All statuses</option>
              <option value="PUBLISHED">PUBLISHED</option>
              <option value="DRAFT">DRAFT</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
            <select
              value={filterCategory}
              onChange={(e) => {
                setFilterCategory(e.target.value);
                setPage(0);
              }}
              className={adminInputClass}
            >
              <option value="">All categories</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nameEn}
                </option>
              ))}
            </select>
          </div>

          {loadingList ? (
            <div className="py-8 text-center text-xs text-[var(--text-muted)]">Loading products...</div>
          ) : (
            <div className="space-y-2 max-h-[680px] overflow-y-auto pe-1">
              {products.map((item) => (
                <div
                  key={item.id}
                  className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3 flex flex-wrap items-center justify-between gap-2"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    {item.primaryImageUrl ? (
                      <img
                        src={item.primaryImageUrl}
                        alt={item.nameEn}
                        className="h-11 w-14 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] object-contain shrink-0"
                      />
                    ) : (
                      <div className="h-11 w-14 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] shrink-0" />
                    )}
                    <div className="min-w-0">
                      <div className="text-xs font-medium text-[var(--text-primary)] truncate">
                        {item.nameEn}
                      </div>
                      <div className="text-[11px] text-[var(--text-muted)] truncate">
                        {item.brandNameEn} · {item.categoryNameEn} · {formatPrice(item.minPrice)} EGP ·{" "}
                        {item.variantCount} SKU(s) · {item.totalStock} stock
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center gap-1.5">
                    <select
                      disabled={busyId === item.id}
                      value={item.status}
                      onChange={(e) => handleQuickStatus(item, e.target.value as ProductStatus)}
                      className="h-7 rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-2 text-[11px] disabled:opacity-40"
                    >
                      <option value="DRAFT">DRAFT</option>
                      <option value="PUBLISHED">PUBLISHED</option>
                      <option value="ARCHIVED">ARCHIVED</option>
                    </select>
                    <Button size="sm" variant="secondary" disabled={busyId === item.id} onClick={() => handleEdit(item.id)}>
                      Edit
                    </Button>
                    <button
                      type="button"
                      disabled={busyId === item.id}
                      onClick={() => handleDelete(item.id, item.slug)}
                      className="p-1.5 rounded-[6px] text-[var(--negative)] hover:bg-red-500/10 cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                      aria-label={`Delete ${item.slug}`}
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </div>
      </div>

      {/* Right: Create / Edit Product Studio Form */}
      <form
        onSubmit={handleSave}
        className="lg:col-span-6 rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-5 space-y-4"
      >
        <h2 className="text-sm font-medium text-[var(--text-primary)]">
          {editingId ? `Edit Product (${slug})` : "Create Product"}
        </h2>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={adminLabelClass}>Slug (kebab-case)</label>
            <input required value={slug} onChange={(e) => setSlug(e.target.value)} className={adminInputClass} />
          </div>
          <div>
            <label className={adminLabelClass}>Model Number</label>
            <input value={modelNumber} onChange={(e) => setModelNumber(e.target.value)} className={adminInputClass} />
          </div>
          <div>
            <label className={adminLabelClass}>Category</label>
            <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className={adminInputClass}>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {"— ".repeat(Math.max(0, c.level - 1))}{c.nameEn}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className={adminLabelClass}>Brand</label>
            <select value={brandId} onChange={(e) => setBrandId(e.target.value)} className={adminInputClass}>
              {brands.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.nameEn}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className={adminLabelClass}>Name (EN)</label>
            <input required value={nameEn} onChange={(e) => setNameEn(e.target.value)} className={adminInputClass} />
          </div>
          <div>
            <label className={adminLabelClass}>Name (AR)</label>
            <input required dir="rtl" value={nameAr} onChange={(e) => setNameAr(e.target.value)} className={adminInputClass} />
          </div>
          <div>
            <label className={adminLabelClass}>Short Desc (EN)</label>
            <input value={shortDescriptionEn} onChange={(e) => setShortDescriptionEn(e.target.value)} className={adminInputClass} />
          </div>
          <div>
            <label className={adminLabelClass}>Short Desc (AR)</label>
            <input dir="rtl" value={shortDescriptionAr} onChange={(e) => setShortDescriptionAr(e.target.value)} className={adminInputClass} />
          </div>
          <div className="sm:col-span-2">
            <label className={adminLabelClass}>Description (EN)</label>
            <textarea
              rows={2}
              value={descriptionEn}
              onChange={(e) => setDescriptionEn(e.target.value)}
              className="w-full rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-3 py-2 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors"
            />
          </div>
          <div className="sm:col-span-2">
            <label className={adminLabelClass}>Description (AR)</label>
            <textarea
              rows={2}
              dir="rtl"
              value={descriptionAr}
              onChange={(e) => setDescriptionAr(e.target.value)}
              className="w-full rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-3 py-2 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors"
            />
          </div>
          <div>
            <label className={adminLabelClass}>Status</label>
            <select value={status} onChange={(e) => setStatus(e.target.value as ProductStatus)} className={adminInputClass}>
              <option value="DRAFT">DRAFT</option>
              <option value="PUBLISHED">PUBLISHED</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
          </div>
          <label className="flex items-center gap-2 pt-5 text-xs text-[var(--text-secondary)]">
            <input type="checkbox" checked={featured} onChange={(e) => setFeatured(e.target.checked)} />
            Featured on storefront
          </label>
        </div>

        {/* MinIO Presigned Gallery Upload */}
        <div className="space-y-2 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-[var(--text-primary)]">Gallery (MinIO Presigned PUT)</span>
            <label className="inline-flex items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-2.5 py-1 text-xs cursor-pointer hover:border-[var(--border-strong)]">
              <Upload className="h-3.5 w-3.5" />
              <span>{uploading ? "Uploading..." : "Upload Image"}</span>
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp,image/avif"
                disabled={uploading}
                onChange={handleUploadImage}
                className="hidden"
              />
            </label>
          </div>

          {gallery.length > 0 && (
            <div className="flex flex-wrap gap-2">
              {gallery.map((g, idx) => (
                <div
                  key={g.objectKey}
                  className="rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-2 text-[10px] space-y-1 w-32"
                >
                  {g.url && <img src={g.url} alt={g.objectKey} className="h-14 w-full object-contain" />}
                  <div className="truncate font-mono-tabular text-[var(--text-muted)]">{g.objectKey}</div>
                  <div className="flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() =>
                        setGallery((prev) =>
                          prev.map((item, i) => ({ ...item, primary: i === idx }))
                        )
                      }
                      className={`cursor-pointer ${g.primary ? "text-[var(--accent)] font-semibold" : "text-[var(--text-muted)]"}`}
                    >
                      {g.primary ? "Primary" : "Set primary"}
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        const removedKey = g.objectKey;
                        setGallery((prev) => {
                          const remaining = prev.filter((_, i) => i !== idx);
                          if (remaining.length > 0 && !remaining.some((item) => item.primary)) {
                            return remaining.map((item, i) => ({ ...item, primary: i === 0 }));
                          }
                          return remaining;
                        });
                        if (removedKey) {
                          setVariants((prev) =>
                            prev.map((v) => ({
                              ...v,
                              imageKeys: (v.imageKeys ?? []).filter((k) => k !== removedKey),
                            }))
                          );
                        }
                      }}
                      className="text-[var(--negative)] cursor-pointer"
                    >
                      ×
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Dynamic Specs from Category's Spec Template */}
        {resolvedTemplate && (
          <div className="space-y-2 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3">
            <div className="text-xs font-medium text-[var(--text-primary)]">
              Specs ({resolvedTemplate.nameEn} v{resolvedTemplate.schemaVersion})
            </div>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              {resolvedTemplate.fields.map((field) => {
                const val = specs[field.key];
                return (
                  <div key={field.key}>
                    <label className={adminLabelClass}>
                      {field.labelEn} {field.required ? "*" : ""} {field.unitEn ? `(${field.unitEn})` : ""}
                    </label>
                    {field.dataType === "BOOLEAN" ? (
                      <label className="flex items-center gap-2 text-xs h-9">
                        <input
                          type="checkbox"
                          checked={Boolean(val)}
                          onChange={(e) => setSpecs((s) => ({ ...s, [field.key]: e.target.checked }))}
                        />
                        Enabled
                      </label>
                    ) : field.dataType === "ENUM" ? (
                      <select
                        value={typeof val === "string" ? val : ""}
                        onChange={(e) => setSpecs((s) => ({ ...s, [field.key]: e.target.value }))}
                        className={adminInputClass}
                      >
                        <option value="">Select...</option>
                        {field.allowedValues.map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.labelEn}
                          </option>
                        ))}
                      </select>
                    ) : field.dataType === "NUMBER" ? (
                      <input
                        type="number"
                        step="any"
                        value={typeof val === "number" ? val : ""}
                        onChange={(e) =>
                          setSpecs((s) => ({
                            ...s,
                            [field.key]: e.target.value === "" ? undefined : Number(e.target.value),
                          }))
                        }
                        className={adminInputClass}
                      />
                    ) : (
                      <input
                        type="text"
                        value={Array.isArray(val) ? val.join(",") : String(val ?? "")}
                        onChange={(e) =>
                          setSpecs((s) => ({
                            ...s,
                            [field.key]:
                              field.dataType === "MULTI_ENUM"
                                ? e.target.value.split(",").map((x) => x.trim()).filter(Boolean)
                                : e.target.value,
                          }))
                        }
                        className={adminInputClass}
                      />
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* Variants Builder (Text Option Pairs Only — No Hex Swatches) */}
        <div className="space-y-2 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-[var(--text-primary)]">Variants / SKUs ({variants.length})</span>
            <button
              type="button"
              onClick={() => setVariants((prev) => [...prev, emptyVariant(prev.length)])}
              className="inline-flex items-center gap-1 text-xs text-[var(--accent)] cursor-pointer"
            >
              <Plus className="h-3.5 w-3.5" /> Add SKU
            </button>
          </div>
          {variants.map((v, idx) => (
            <div key={v._uid} className="rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-2.5 space-y-2">
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                <input
                  required
                  placeholder="SKU"
                  value={v.sku}
                  onChange={(e) =>
                    setVariants((prev) => prev.map((x, i) => (i === idx ? { ...x, sku: e.target.value } : x)))
                  }
                  className={adminInputClass}
                />
                <input
                  required
                  type="number"
                  min={0.01}
                  step="0.01"
                  placeholder="Price"
                  value={v.price}
                  onChange={(e) =>
                    setVariants((prev) =>
                      prev.map((x, i) => (i === idx ? { ...x, price: Number(e.target.value) } : x))
                    )
                  }
                  className={adminInputClass}
                />
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  placeholder="Compare At"
                  value={v.compareAtPrice ?? ""}
                  onChange={(e) =>
                    setVariants((prev) =>
                      prev.map((x, i) =>
                        i === idx
                          ? { ...x, compareAtPrice: e.target.value === "" ? null : Number(e.target.value) }
                          : x
                      )
                    )
                  }
                  className={adminInputClass}
                />
                <input
                  required
                  type="number"
                  min={0}
                  placeholder="Stock"
                  value={v.stockQuantity}
                  onChange={(e) =>
                    setVariants((prev) =>
                      prev.map((x, i) => (i === idx ? { ...x, stockQuantity: Number(e.target.value) } : x))
                    )
                  }
                  className={adminInputClass}
                />
              </div>
              <div className="flex items-center justify-between text-[11px]">
                <label className="flex items-center gap-1.5">
                  <input
                    type="checkbox"
                    checked={v.defaultVariant}
                    onChange={() =>
                      setVariants((prev) => prev.map((x, i) => ({ ...x, defaultVariant: i === idx })))
                    }
                  />
                  Default SKU
                </label>
                {variants.length > 1 && (
                  <button
                    type="button"
                    onClick={() => setVariants((prev) => prev.filter((_, i) => i !== idx))}
                    className="text-[var(--negative)] cursor-pointer"
                  >
                    Remove
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>

        {/* Optional Structured Warranty */}
        <div className="space-y-2 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3">
          <label className="flex items-center gap-2 text-xs font-medium text-[var(--text-primary)]">
            <input type="checkbox" checked={hasWarranty} onChange={(e) => setHasWarranty(e.target.checked)} />
            Include structured warranty
          </label>
          {hasWarranty && (
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              <div>
                <label className={adminLabelClass}>Duration (Months)</label>
                <input
                  type="number"
                  min={1}
                  max={120}
                  value={durationMonths}
                  onChange={(e) => setDurationMonths(Number(e.target.value))}
                  className={adminInputClass}
                />
              </div>
              <div>
                <label className={adminLabelClass}>Type</label>
                <select
                  value={warrantyType}
                  onChange={(e) => setWarrantyType(e.target.value as WarrantyType)}
                  className={adminInputClass}
                >
                  <option value="MANUFACTURER">MANUFACTURER</option>
                  <option value="EXTENDED">EXTENDED</option>
                  <option value="DISTRIBUTOR">DISTRIBUTOR</option>
                </select>
              </div>
              <input
                required
                placeholder="Provider (EN)"
                value={providerEn}
                onChange={(e) => setProviderEn(e.target.value)}
                className={adminInputClass}
              />
              <input
                required
                dir="rtl"
                placeholder="Provider (AR)"
                value={providerAr}
                onChange={(e) => setProviderAr(e.target.value)}
                className={adminInputClass}
              />
              <input
                placeholder="Coverage notes (EN)"
                value={notesEn}
                onChange={(e) => setNotesEn(e.target.value)}
                className={adminInputClass}
              />
              <input
                dir="rtl"
                placeholder="Coverage notes (AR)"
                value={notesAr}
                onChange={(e) => setNotesAr(e.target.value)}
                className={adminInputClass}
              />
            </div>
          )}
        </div>

        <Button type="submit" disabled={saving} className="w-full">
          {saving ? "Saving..." : editingId ? "Update Product" : "Create Product"}
        </Button>
      </form>
    </div>
  );
}
