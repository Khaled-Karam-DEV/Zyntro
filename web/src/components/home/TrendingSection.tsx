"use client";

import React from "react";
import { ArrowRight } from "lucide-react";
import { filterProductsByQuery, trendingProducts } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";

export function TrendingSection() {
  const { locale, t, searchQuery, setSearchQuery } = useApp();

  const filtered = filterProductsByQuery(trendingProducts, searchQuery);
  const list = filtered.length > 0 ? filtered : trendingProducts;

  return (
    <section id="trending" className="mx-auto max-w-7xl px-4 pt-14 sm:px-6">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-4">
        <div>
          <h2 className="text-xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-2xl">
            {t.trendingTitle}
          </h2>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.trendingSubtitle}
          </p>
        </div>

        <button
          type="button"
          onClick={() => setSearchQuery("")}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
        >
          <span>{t.viewAll}</span>
          <ArrowRight
            className={`h-4 w-4 text-[var(--text-muted)] ${locale === "ar" ? "rotate-180" : ""}`}
            strokeWidth={1.5}
          />
        </button>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
        {list.map((product) => (
          <ProductCard key={product.id} product={product} />
        ))}
      </div>
    </section>
  );
}
