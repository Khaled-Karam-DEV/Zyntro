"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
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
  const { user, authReady } = useApp();
  const isCatalogAdmin = user?.role === "CATALOG_MANAGER" || user?.role === "SUPER_ADMIN";

  const [tab, setTab] = useState<AdminTab>("categories");
  const [categories, setCategories] = useState<AdminCatalogCategory[]>([]);
  const [brands, setBrands] = useState<AdminCatalogBrand[]>([]);
  const [templates, setTemplates] = useState<AdminSpecTemplate[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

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
      setErrorMsg(extractErrorMessage(err, "Failed to load admin catalog."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!authReady) {
      return;
    }
    if (isCatalogAdmin) {
      refreshAll();
    } else {
      setLoading(false);
    }
  }, [authReady, isCatalogAdmin, refreshAll]);

  const handleFeedback = useCallback((msg: string | null, err: string | null) => {
    setStatusMsg(msg);
    setErrorMsg(err);
  }, []);

  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1 mx-auto w-full max-w-7xl px-4 py-8 sm:px-6 space-y-6">
        {!authReady ? (
          <div className="mx-auto max-w-md rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-6 text-center text-xs text-[var(--text-muted)]">
            Checking session...
          </div>
        ) : !isCatalogAdmin ? (
          <div className="mx-auto max-w-md rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-6 text-center space-y-4">
            <h1 className="text-lg font-medium text-[var(--text-primary)]">Catalog Admin Access Required</h1>
            <p className="text-xs text-[var(--text-secondary)]">
              Sign in with a Catalog Manager or Super Admin account to manage MongoDB categories, brands, and spec templates.
            </p>
            <div className="flex justify-center gap-2">
              <Link href={user ? "/account" : "/login"}>
                <Button>{user ? "Back to account" : "Sign in"}</Button>
              </Link>
            </div>
          </div>
        ) : (
          <>
            <div className="flex flex-wrap items-center justify-between gap-4 border-b border-[var(--border-hairline)] pb-4">
              <div>
                <h1 className="text-2xl font-medium tracking-[-0.02em] text-[var(--text-primary)]">
                  MongoDB Catalog Studio
                </h1>
                <p className="text-xs text-[var(--text-secondary)] mt-1">
                  Manage 3-level category trees, official hardware brands, dynamic spec templates, products, and reviews.
                </p>
              </div>
              <div className="flex flex-wrap rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] p-1 gap-1">
                {(
                  [
                    ["categories", "Categories"],
                    ["brands", "Brands"],
                    ["templates", "Spec Templates"],
                    ["products", "Products"],
                    ["reviews", "Reviews"],
                    ["search", "Search Index"],
                  ] as const
                ).map(([key, label]) => (
                  <button
                    key={key}
                    type="button"
                    onClick={() => setTab(key)}
                    className={`rounded-[8px] px-3 py-1.5 text-xs font-medium cursor-pointer transition-colors ${
                      tab === key
                        ? "bg-[var(--bg-surface)] text-[var(--text-primary)] border border-[var(--border-hairline)] shadow-[var(--shadow-sm)]"
                        : "text-[var(--text-muted)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            {statusMsg && (
              <p className="text-xs font-medium text-[var(--positive)]">
                {statusMsg}
              </p>
            )}
            {errorMsg && (
              <p className="text-xs font-medium text-[var(--negative)]">
                {errorMsg}
              </p>
            )}

            {loading ? (
              <div className="text-xs text-[var(--text-muted)] py-10 text-center">Loading MongoDB catalog...</div>
            ) : tab === "categories" ? (
              <CategoriesManager
                categories={categories}
                templates={templates}
                onChanged={refreshAll}
                onFeedback={handleFeedback}
              />
            ) : tab === "brands" ? (
              <BrandsManager brands={brands} onChanged={refreshAll} onFeedback={handleFeedback} />
            ) : tab === "templates" ? (
              <SpecTemplatesManager
                templates={templates}
                categories={categories}
                onChanged={refreshAll}
                onFeedback={handleFeedback}
              />
            ) : tab === "products" ? (
              <ProductsManager
                categories={categories}
                brands={brands}
                templates={templates}
                onFeedback={handleFeedback}
              />
            ) : tab === "reviews" ? (
              <ReviewsManager onFeedback={handleFeedback} />
            ) : (
              <SearchIndexManager onFeedback={handleFeedback} />
            )}
          </>
        )}
      </main>
      <Footer />
    </div>
  );
}
