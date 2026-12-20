"use client";

import React, { useCallback, useEffect, useState } from "react";
import { useApp } from "@/context/AppContext";
import { AdminCatalogBrand, AdminCatalogCategory, AdminSpecTemplate, zyntroApi } from "@/lib/api";
import { CategoriesManager } from "@/components/admin/CategoriesManager";
import { BrandsManager } from "@/components/admin/BrandsManager";
import { SpecTemplatesManager } from "@/components/admin/SpecTemplatesManager";
import { ProductsManager } from "@/components/admin/ProductsManager";
import { ReviewsManager } from "@/components/admin/ReviewsManager";
import { SearchIndexManager } from "@/components/admin/SearchIndexManager";
import { extractErrorMessage } from "@/components/admin/adminStyles";

type AdminTab = "categories" | "brands" | "templates" | "products" | "reviews" | "search";

export default function AdminCatalogPage() {
  const { user, authReady, t } = useApp();
  const isCatalogAdmin = user?.role === "CATALOG_MANAGER" || user?.role === "SUPER_ADMIN";
  const isSupport = user?.role === "SUPPORT";

  const [tab, setTab] = useState<AdminTab>(() => (isCatalogAdmin ? "categories" : "reviews"));
  const [categories, setCategories] = useState<AdminCatalogCategory[]>([]);
  const [brands, setBrands] = useState<AdminCatalogBrand[]>([]);
  const [templates, setTemplates] = useState<AdminSpecTemplate[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isSupport && !isCatalogAdmin) {
      setTab("reviews");
    }
  }, [isSupport, isCatalogAdmin]);

  const refreshAll = useCallback(async () => {
    setLoading(true);
    try {
      const [catsRes, brandsRes, tmplRes] = await Promise.all([
        zyntroApi.adminListCategories(),
        zyntroApi.adminListBrands(),
        zyntroApi.adminListSpecTemplates(),
      ]);
      setCategories(catsRes.data ?? []);
      setBrands(brandsRes.data ?? []);
      setTemplates(tmplRes.data ?? []);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      setLoading(false);
    }
  }, [t.adminLoadFailedError]);

  useEffect(() => {
    if (!authReady) return;
    if (isCatalogAdmin) {
      void refreshAll();
    } else {
      setLoading(false);
    }
  }, [authReady, isCatalogAdmin, refreshAll]);

  const handleFeedback = useCallback((msg: string | null, err: string | null) => {
    setStatusMsg(msg);
    setErrorMsg(err);
  }, []);

  const tabs: [AdminTab, string][] = isCatalogAdmin
    ? [
        ["categories", t.adminCatalogTabCategories],
        ["brands", t.adminCatalogTabBrands],
        ["templates", t.adminCatalogTabTemplates],
        ["products", t.adminCatalogTabProducts],
        ["reviews", t.adminCatalogTabReviews],
        ["search", t.adminCatalogTabSearch],
      ]
    : [["reviews", t.adminCatalogTabReviews]];

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminNavCatalog}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">
            {isSupport && !isCatalogAdmin ? t.adminCatalogSupportNotice : t.adminCatalogSubtitle}
          </p>
        </div>
        <div className="flex flex-wrap rounded-[12px] bg-[var(--bg-surface)] p-1 gap-1">
          {tabs.map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`rounded-[8px] px-3 py-1.5 text-xs font-medium cursor-pointer transition-colors ${
                tab === key
                  ? "bg-[var(--accent)] text-[var(--accent-ink)]"
                  : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {loading ? (
        <div className="rounded-[16px] bg-[var(--bg-surface)] py-10 text-center text-xs text-[var(--text-muted)]">
          {t.adminLoadingText}
        </div>
      ) : tab === "categories" && isCatalogAdmin ? (
        <CategoriesManager
          categories={categories}
          templates={templates}
          onChanged={refreshAll}
          onFeedback={handleFeedback}
        />
      ) : tab === "brands" && isCatalogAdmin ? (
        <BrandsManager brands={brands} onChanged={refreshAll} onFeedback={handleFeedback} />
      ) : tab === "templates" && isCatalogAdmin ? (
        <SpecTemplatesManager
          templates={templates}
          categories={categories}
          onChanged={refreshAll}
          onFeedback={handleFeedback}
        />
      ) : tab === "products" && isCatalogAdmin ? (
        <ProductsManager
          categories={categories}
          brands={brands}
          templates={templates}
          onFeedback={handleFeedback}
        />
      ) : tab === "reviews" ? (
        <ReviewsManager onFeedback={handleFeedback} canVerify={isCatalogAdmin} />
      ) : tab === "search" && isCatalogAdmin ? (
        <SearchIndexManager onFeedback={handleFeedback} />
      ) : null}
    </div>
  );
}
