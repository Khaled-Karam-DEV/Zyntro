"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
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
      .listProducts({ featured: true, locale, page: 0, size: 10 })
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
    <section id="trending" className="mx-auto max-w-[1440px] px-4 pt-12 sm:px-8 lg:px-12">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <h2 className="font-display text-xl sm:text-2xl font-extrabold uppercase tracking-[-0.01em] text-[var(--text-primary)]">
          {t.trendingTitle}
        </h2>

        <Link
          href="/categories"
          className="rounded-full bg-[var(--bg-raised)] px-4 py-2 text-xs font-medium text-[var(--text-primary)] hover:bg-[var(--border-hairline)] transition-colors"
        >
          {t.viewAll}
        </Link>
      </div>

      {loading ? (
        <ProductGridSkeleton count={5} />
      ) : (
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5 lg:gap-5">
          {list.map((product, idx) => (
            <div
              key={product.id}
              className="zyntro-card-reveal h-full"
              style={{ animationDelay: `${(idx % 5) * 25}ms` }}
            >
              <ProductCard product={product} />
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
