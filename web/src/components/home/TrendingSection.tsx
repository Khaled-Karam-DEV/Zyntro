"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { filterProductsByQuery, mapProductCardToItem, ProductItem, trendingProducts } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { zyntroApi } from "@/lib/api";

export function TrendingSection() {
  const { locale, t, searchQuery } = useApp();
  const [liveItems, setLiveItems] = useState<ProductItem[] | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    zyntroApi
      .listProducts({ featured: true, locale, page: 0, size: 8 })
      .then((res) => {
        if (active && res.data && res.data.items.length > 0) {
          setLiveItems(res.data.items.map(mapProductCardToItem));
        }
      })
      .catch(() => {
        if (active) setLiveItems(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [locale]);

  const baseList = liveItems ?? trendingProducts;
  const filtered = filterProductsByQuery(baseList, searchQuery);
  const list = filtered.length > 0 ? filtered : baseList;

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

        <Link
          href="/categories"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
        >
          <span>{t.viewAll}</span>
          <ArrowRight
            className={`h-4 w-4 text-[var(--text-muted)] ${locale === "ar" ? "rotate-180" : ""}`}
            strokeWidth={1.5}
          />
        </Link>
      </div>

      {loading ? (
        <ProductGridSkeleton count={8} />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {list.map((product, idx) => (
            <div
              key={product.id}
              className="zyntro-card-reveal"
              style={{ animationDelay: `${(idx % 4) * 25}ms` }}
            >
              <ProductCard product={product} />
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
