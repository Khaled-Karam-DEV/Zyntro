"use client";

import React, { Suspense, useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import {
  AlertTriangle,
  ArrowUpRight,
  Plus,
  Scale,
  Star,
  Trash2,
  X,
} from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { AddCompareProductModal, ModalCandidate } from "@/components/compare/AddCompareProductModal";
import { useApp } from "@/context/AppContext";
import { MAX_COMPARE_ITEMS, useCompare } from "@/context/CompareContext";
import { ComparedProduct, ProductComparisonResponse, zyntroApi } from "@/lib/api";
import { formatPrice, formatRating, sanitizeImageSrc } from "@/lib/format";

function parseSlugsParam(raw: string | null): string[] {
  if (!raw) return [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const part of raw.split(",")) {
    const slug = part.trim().toLowerCase();
    if (!slug || seen.has(slug)) continue;
    seen.add(slug);
    out.push(slug);
    if (out.length >= MAX_COMPARE_ITEMS) break;
  }
  return out;
}

function ComparePageContent() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const { locale, t } = useApp();
  const {
    items: trayItems,
    addItem: addTrayItem,
    removeItem: removeTrayItem,
    clearAll: clearTray,
    resolveCompareGroup,
  } = useCompare();

  const urlSlugsKey = searchParams.get("slugs");
  const activeSlugs = useMemo(() => {
    const fromUrl = parseSlugsParam(urlSlugsKey);
    if (fromUrl.length > 0) return fromUrl;
    return trayItems.map((i) => i.slug);
  }, [urlSlugsKey, trayItems]);

  const [data, setData] = useState<ProductComparisonResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [highlightDiffs, setHighlightDiffs] = useState(true);
  const [onlyDiffs, setOnlyDiffs] = useState(false);
  const [addModalOpen, setAddModalOpen] = useState(false);

  const slugsSignature = activeSlugs.join(",");

  useEffect(() => {
    const slugsToFetch = slugsSignature ? slugsSignature.split(",") : [];
    if (slugsToFetch.length === 0) {
      setData(null);
      setError(null);
      setLoading(false);
      return;
    }

    const controller = new AbortController();
    setLoading(true);
    setError(null);

    zyntroApi
      .compareProducts(slugsToFetch, locale, { signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted) return;
        const payload = res.data ?? null;
        setData(payload);

        if (payload && Object.keys(payload.resolvedRedirects ?? {}).length > 0) {
          const canonicalSlugs = payload.products.map((p) => p.slug);
          if (canonicalSlugs.length > 0) {
            const nextQuery = `?slugs=${encodeURIComponent(canonicalSlugs.join(","))}`;
            if (typeof window !== "undefined" && window.location.search !== nextQuery) {
              router.replace(`/compare${nextQuery}`, { scroll: false });
            }
          }
        }
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted) return;
        setError(err instanceof Error ? err.message : t.searchStatusUnavailable);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [slugsSignature, locale, router, t.searchStatusUnavailable]);

  const updateUrlSlugs = useCallback(
    (nextSlugs: string[]) => {
      if (nextSlugs.length === 0) {
        router.replace("/compare", { scroll: false });
        return;
      }
      router.replace(`/compare?slugs=${encodeURIComponent(nextSlugs.join(","))}`, {
        scroll: false,
      });
    },
    [router]
  );

  const handleRemoveProduct = useCallback(
    (slug: string) => {
      removeTrayItem(slug);
      const next = activeSlugs.filter((s) => s !== slug.toLowerCase());
      updateUrlSlugs(next);
    },
    [activeSlugs, removeTrayItem, updateUrlSlugs]
  );

  const handleAddProduct = useCallback(
    (candidate: ModalCandidate) => {
      const normalized = candidate.slug.trim().toLowerCase();
      if (!normalized || activeSlugs.includes(normalized) || activeSlugs.length >= MAX_COMPARE_ITEMS) {
        return;
      }
      addTrayItem({
        slug: normalized,
        name: candidate.name,
        imageUrl: candidate.primaryImageUrl,
        categorySlug: candidate.categorySlug,
        categoryName: candidate.categoryName,
        priceEgp: candidate.minPrice,
      });
      updateUrlSlugs([...activeSlugs, normalized]);
    },
    [activeSlugs, addTrayItem, updateUrlSlugs]
  );

  const handleClearAll = useCallback(() => {
    clearTray();
    setData(null);
    updateUrlSlugs([]);
  }, [clearTray, updateUrlSlugs]);

  const products: ComparedProduct[] = useMemo(() => data?.products ?? [], [data]);
  const filteredGroups = useMemo(() => {
    if (!data) return [];
    if (!onlyDiffs) return data.specGroups;
    return data.specGroups
      .map((group) => ({
        ...group,
        rows: group.rows.filter((row) => row.hasDifference),
      }))
      .filter((group) => group.rows.length > 0);
  }, [data, onlyDiffs]);

  const variantOptionNames = useMemo(() => {
    const names = new Set<string>();
    for (const p of products) {
      for (const k of Object.keys(p.variantOptionsSummary ?? {})) {
        names.add(k);
      }
    }
    return Array.from(names);
  }, [products]);

  const showAddColumn = products.length > 0 && products.length < MAX_COMPARE_ITEMS;
  const activeGroup = useMemo(() => {
    const first = products[0];
    if (!first) return null;
    return resolveCompareGroup(first.categorySlug, first.categoryName);
  }, [products, resolveCompareGroup]);

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />

      <main className="mx-auto w-full max-w-[1440px] flex-1 px-4 sm:px-6 lg:px-8 py-8 space-y-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className="space-y-1">
            <div className="inline-flex items-center gap-2 text-xs font-medium text-[var(--accent)]">
              <Scale className="h-4 w-4" strokeWidth={1.75} />
              <span>{t.compareTitle}</span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-[var(--text-primary)]">
              {t.compareTitle}
            </h1>
            <p className="text-sm text-[var(--text-secondary)]">{t.compareSubtitle}</p>
          </div>

          {products.length > 0 && (
            <div className="flex flex-wrap items-center gap-2">
              {products.length >= 2 && (
                <>
                  <button
                    type="button"
                    onClick={() => setHighlightDiffs((v) => !v)}
                    className={`rounded-full px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
                      highlightDiffs
                        ? "bg-[var(--accent)] text-white"
                        : "bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    {t.compareHighlightDiffs}
                  </button>
                  <button
                    type="button"
                    onClick={() => setOnlyDiffs((v) => !v)}
                    className={`rounded-full px-3.5 py-2 text-xs font-medium cursor-pointer transition-colors ${
                      onlyDiffs
                        ? "bg-[var(--accent)] text-white"
                        : "bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    {t.compareOnlyDiffs}
                  </button>
                </>
              )}
              {showAddColumn && (
                <Button size="sm" variant="secondary" onClick={() => setAddModalOpen(true)}>
                  <Plus className="h-3.5 w-3.5" />
                  <span>{t.compareAddProduct}</span>
                </Button>
              )}
              <button
                type="button"
                onClick={handleClearAll}
                className="inline-flex items-center gap-1.5 rounded-full px-3 py-2 text-xs font-medium text-[var(--text-muted)] hover:bg-[var(--bg-raised)] hover:text-[var(--negative)] cursor-pointer transition-colors"
              >
                <Trash2 className="h-3.5 w-3.5" />
                <span>{t.compareClearAll}</span>
              </button>
            </div>
          )}
        </div>

        {data?.droppedSlugs && data.droppedSlugs.length > 0 && (
          <div className="flex items-start gap-2.5 rounded-2xl bg-amber-500/10 px-4 py-3 text-xs text-[var(--text-primary)]">
            <AlertTriangle className="h-4 w-4 shrink-0 text-amber-500 mt-0.5" />
            <div>
              <span>{t.compareDroppedNotice} </span>
              <span className="font-mono-tabular font-medium" dir="ltr">
                {data.droppedSlugs.join(", ")}
              </span>
            </div>
          </div>
        )}

        {data?.categoryMismatchWarning && (
          <div className="flex items-start gap-2.5 rounded-2xl bg-[var(--bg-raised)] px-4 py-3 text-xs text-[var(--text-primary)]">
            <Scale className="h-4 w-4 shrink-0 text-[var(--accent)] mt-0.5" />
            <span>{t.compareMismatchNotice}</span>
          </div>
        )}

        {error && (
          <div className="rounded-2xl bg-[var(--negative)]/10 px-4 py-3 text-sm text-[var(--negative)]">
            {error}
          </div>
        )}

        {loading ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            {[0, 1, 2].map((i) => (
              <div
                key={i}
                className="h-64 rounded-2xl bg-[var(--bg-surface)] animate-pulse"
              />
            ))}
          </div>
        ) : products.length === 0 ? (
          <div className="rounded-3xl bg-[var(--bg-surface)] px-6 py-16 text-center space-y-4">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-[var(--bg-raised)] text-[var(--accent)]">
              <Scale className="h-7 w-7" strokeWidth={1.6} />
            </div>
            <div className="space-y-1.5">
              <h2 className="text-lg font-semibold text-[var(--text-primary)]">
                {t.compareEmptyTitle}
              </h2>
              <p className="text-sm text-[var(--text-secondary)] max-w-md mx-auto">
                {t.compareEmptySubtitle}
              </p>
            </div>
            <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
              <Button onClick={() => setAddModalOpen(true)}>
                <Plus className="h-4 w-4" />
                <span>{t.compareAddProduct}</span>
              </Button>
              <Link
                href="/categories"
                className="inline-flex items-center justify-center rounded-full bg-[var(--bg-raised)] px-5 py-2.5 text-sm font-medium text-[var(--text-primary)] hover:opacity-85 transition-opacity"
              >
                {t.compareBrowseCatalog}
              </Link>
            </div>
          </div>
        ) : (
          <div className="space-y-4">
            {products.length === 1 && (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-[var(--bg-raised)] px-4 py-3 text-xs text-[var(--text-secondary)]">
                <span>{t.compareNeedMoreHint}</span>
                <Button size="sm" onClick={() => setAddModalOpen(true)}>
                  <Plus className="h-3.5 w-3.5" />
                  <span>{t.compareAddProduct}</span>
                </Button>
              </div>
            )}

            <div className="overflow-x-auto rounded-3xl bg-[var(--bg-surface)]">
              <table className="w-full min-w-[680px] border-separate border-spacing-0 text-sm">
                <thead>
                  <tr>
                    <th className="sticky start-0 top-0 z-20 w-[180px] min-w-[160px] bg-[var(--bg-surface)] p-4 text-start align-bottom border-b border-[var(--border-hairline)]">
                      <span className="text-xs font-medium uppercase tracking-wider text-[var(--text-muted)]">
                        {t.compareOverviewGroup}
                      </span>
                    </th>
                    {products.map((product) => {
                      const safeImg = sanitizeImageSrc(product.primaryImageUrl, "");
                      return (
                        <th
                          key={product.slug}
                          className="sticky top-0 z-10 min-w-[220px] max-w-[280px] bg-[var(--bg-surface)] p-4 text-start align-top border-b border-[var(--border-hairline)]"
                        >
                          <div className="relative space-y-3">
                            <button
                              type="button"
                              onClick={() => handleRemoveProduct(product.slug)}
                              aria-label={`${t.compareRemove} ${product.name}`}
                              className="absolute top-0 end-0 flex h-7 w-7 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-muted)] hover:text-[var(--negative)] cursor-pointer transition-colors"
                            >
                              <X className="h-3.5 w-3.5" />
                            </button>

                            <Link
                              href={`/products/${encodeURIComponent(product.slug)}`}
                              className="flex h-32 w-full items-center justify-center rounded-2xl bg-[var(--bg-raised)]/70 p-3"
                            >
                              {safeImg ? (
                                <img
                                  src={safeImg}
                                  alt={product.name}
                                  className="h-full w-full object-contain"
                                />
                              ) : (
                                <Scale className="h-8 w-8 text-[var(--text-muted)]" />
                              )}
                            </Link>

                            <div className="space-y-1">
                              <div className="flex items-center justify-between gap-2 text-[11px] font-normal text-[var(--text-muted)]">
                                <span>{product.brandName}</span>
                                {product.reviewCount > 0 && (
                                  <span className="inline-flex items-center gap-1" dir="ltr">
                                    <Star className="h-3 w-3 text-[var(--accent)] fill-[var(--accent)]" />
                                    <span className="font-mono-tabular">
                                      {formatRating(product.averageRating)}
                                    </span>
                                  </span>
                                )}
                              </div>
                              <Link
                                href={`/products/${encodeURIComponent(product.slug)}`}
                                className="line-clamp-2 text-sm font-semibold leading-snug text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
                              >
                                {product.name}
                              </Link>
                            </div>

                            <div className="flex flex-wrap items-baseline gap-2">
                              <span
                                className="font-mono-tabular text-base font-bold text-[var(--text-primary)]"
                                dir="ltr"
                              >
                                {formatPrice(product.minPrice)} {t.currency}
                              </span>
                              {product.compareAtPrice && product.compareAtPrice > product.minPrice && (
                                <span
                                  className="font-mono-tabular text-xs font-normal line-through text-[var(--text-muted)]"
                                  dir="ltr"
                                >
                                  {formatPrice(product.compareAtPrice)}
                                </span>
                              )}
                            </div>

                            <div className="flex items-center justify-between gap-2 text-[11px]">
                              <span
                                className={
                                  product.inStock
                                    ? "font-medium text-[var(--positive)]"
                                    : "font-medium text-[var(--negative)]"
                                }
                              >
                                {product.inStock ? t.inStockOnly : t.outOfStock}
                              </span>
                              <Link
                                href={`/products/${encodeURIComponent(product.slug)}`}
                                className="inline-flex items-center gap-0.5 font-medium text-[var(--accent)] hover:underline"
                              >
                                <span>{t.compareViewProduct}</span>
                                <ArrowUpRight className="h-3 w-3" />
                              </Link>
                            </div>
                          </div>
                        </th>
                      );
                    })}
                    {showAddColumn && (
                      <th className="sticky top-0 z-10 min-w-[180px] bg-[var(--bg-surface)] p-4 align-middle border-b border-[var(--border-hairline)]">
                        <button
                          type="button"
                          onClick={() => setAddModalOpen(true)}
                          className="flex h-44 w-full flex-col items-center justify-center gap-2 rounded-2xl border border-dashed border-[var(--border-strong)] bg-[var(--bg-raised)]/40 text-xs font-medium text-[var(--text-secondary)] hover:border-[var(--accent)] hover:text-[var(--accent)] cursor-pointer transition-colors"
                        >
                          <Plus className="h-5 w-5" />
                          <span>{t.compareAddProduct}</span>
                        </button>
                      </th>
                    )}
                  </tr>
                </thead>

                <tbody>
                  {/* Overview Rows */}
                  <tr>
                    <td className="sticky start-0 z-10 bg-[var(--bg-surface)] px-4 py-3 text-xs font-medium text-[var(--text-secondary)] border-b border-[var(--border-hairline)]">
                      {t.modelLabel}
                    </td>
                    {products.map((p) => (
                      <td
                        key={`${p.slug}-model`}
                        className="px-4 py-3 text-xs text-[var(--text-primary)] border-b border-[var(--border-hairline)]"
                      >
                        <span className="font-mono-tabular" dir="ltr">
                          {p.modelNumber || "—"}
                        </span>
                      </td>
                    ))}
                    {showAddColumn && <td className="border-b border-[var(--border-hairline)]" />}
                  </tr>

                  <tr>
                    <td className="sticky start-0 z-10 bg-[var(--bg-surface)] px-4 py-3 text-xs font-medium text-[var(--text-secondary)] border-b border-[var(--border-hairline)]">
                      {t.warrantyLabel}
                    </td>
                    {products.map((p) => (
                      <td
                        key={`${p.slug}-warranty`}
                        className="px-4 py-3 text-xs text-[var(--text-primary)] border-b border-[var(--border-hairline)]"
                      >
                        {p.warrantySummary || t.compareNoWarranty}
                      </td>
                    ))}
                    {showAddColumn && <td className="border-b border-[var(--border-hairline)]" />}
                  </tr>

                  {variantOptionNames.map((optName) => (
                    <tr key={`opt-${optName}`}>
                      <td className="sticky start-0 z-10 bg-[var(--bg-surface)] px-4 py-3 text-xs font-medium text-[var(--text-secondary)] border-b border-[var(--border-hairline)]">
                        {optName}
                      </td>
                      {products.map((p) => {
                        const vals = p.variantOptionsSummary?.[optName] ?? [];
                        return (
                          <td
                            key={`${p.slug}-opt-${optName}`}
                            className="px-4 py-3 text-xs text-[var(--text-primary)] border-b border-[var(--border-hairline)]"
                          >
                            {vals.length > 0 ? (
                              <div className="flex flex-wrap gap-1.5">
                                {vals.map((val) => (
                                  <span
                                    key={val}
                                    dir="ltr"
                                    className="rounded-full bg-[var(--bg-raised)] px-2.5 py-0.5 text-[11px] text-[var(--text-secondary)]"
                                  >
                                    {val}
                                  </span>
                                ))}
                              </div>
                            ) : (
                              "—"
                            )}
                          </td>
                        );
                      })}
                      {showAddColumn && <td className="border-b border-[var(--border-hairline)]" />}
                    </tr>
                  ))}

                  {/* Grouped Spec Rows */}
                  {filteredGroups.map((group) => (
                    <React.Fragment key={group.groupLabel}>
                      <tr>
                        <td
                          colSpan={products.length + 1 + (showAddColumn ? 1 : 0)}
                          className="sticky start-0 bg-[var(--bg-raised)] px-4 py-2.5 text-xs font-semibold tracking-wide text-[var(--text-primary)]"
                        >
                          {group.groupLabel}
                        </td>
                      </tr>
                      {group.rows.map((row) => {
                        const highlight = highlightDiffs && row.hasDifference;
                        const rowBg = highlight
                          ? "bg-[var(--bg-raised)]/65"
                          : "bg-[var(--bg-surface)]";
                        return (
                          <tr key={row.key}>
                            <td
                              className={`sticky start-0 z-10 px-4 py-3 text-xs font-medium border-b border-[var(--border-hairline)] ${rowBg} ${
                                highlight
                                  ? "font-semibold text-[var(--text-primary)]"
                                  : "text-[var(--text-secondary)]"
                              }`}
                            >
                              <span className="inline-flex items-center gap-2">
                                {highlight && (
                                  <span
                                    aria-hidden="true"
                                    className="h-1.5 w-1.5 shrink-0 rounded-full bg-[var(--accent)]"
                                  />
                                )}
                                <span>{row.label}</span>
                              </span>
                            </td>
                            {row.values.map((val, colIdx) => (
                              <td
                                key={`${row.key}-${colIdx}`}
                                className={`px-4 py-3 text-xs border-b border-[var(--border-hairline)] ${rowBg} ${
                                  val.missing
                                    ? "text-[var(--text-muted)]"
                                    : highlight
                                      ? "font-semibold text-[var(--text-primary)]"
                                      : "text-[var(--text-primary)]"
                                }`}
                              >
                                <span
                                  className={row.dataType === "NUMBER" ? "font-mono-tabular" : ""}
                                  dir={val.missing ? undefined : "ltr"}
                                >
                                  {val.display}
                                </span>
                              </td>
                            ))}
                            {showAddColumn && (
                              <td className={`border-b border-[var(--border-hairline)] ${rowBg}`} />
                            )}
                          </tr>
                        );
                      })}
                    </React.Fragment>
                  ))}

                  {onlyDiffs && filteredGroups.length === 0 && (
                    <tr>
                      <td
                        colSpan={products.length + 1 + (showAddColumn ? 1 : 0)}
                        className="px-4 py-10 text-center text-sm text-[var(--text-secondary)]"
                      >
                        {t.compareAllSpecsMatch}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </main>

      <Footer />

      <AddCompareProductModal
        open={addModalOpen}
        existingSlugs={activeSlugs}
        activeGroup={activeGroup}
        onClose={() => setAddModalOpen(false)}
        onSelect={handleAddProduct}
      />
    </div>
  );
}

export default function ComparePage() {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-[var(--bg-canvas)] text-[var(--text-primary)]">
          <Navbar />
        </div>
      }
    >
      <ComparePageContent />
    </Suspense>
  );
}
