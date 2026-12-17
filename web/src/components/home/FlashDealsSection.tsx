"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { Clock } from "lucide-react";
import {
  FLASH_DEAL_PRODUCT_SLUGS,
  flashDeals,
  mapDealToProduct,
  ProductItem,
} from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { FlashDealItem, ProductCard as ApiProductCard, zyntroApi } from "@/lib/api";

function resolveMatchingProductCard(
  deal: FlashDealItem,
  bySlug: Map<string, ApiProductCard>,
  allCards: ApiProductCard[]
): ApiProductCard | undefined {
  const mappedSlug = FLASH_DEAL_PRODUCT_SLUGS[deal.id];
  if (mappedSlug) {
    const exact = bySlug.get(mappedSlug);
    if (exact) return exact;
  }
  const brandLower = deal.brand.trim().toLowerCase();
  const catLower = deal.categorySlug.trim().toLowerCase();
  return (
    allCards.find(
      (c) =>
        c.categorySlug.toLowerCase() === catLower &&
        c.brandName.toLowerCase() === brandLower
    ) ?? allCards.find((c) => c.categorySlug.toLowerCase() === catLower)
  );
}

export function FlashDealsSection() {
  const { locale, t } = useApp();
  const [loading, setLoading] = useState(true);
  const [deals, setDeals] = useState<ProductItem[]>([]);
  const [hidden, setHidden] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState(5 * 3600 + 42 * 60 + 18);
  const [reloadTick, setReloadTick] = useState(0);
  const hasRefetchedForExpiry = useRef(false);

  const loadHomepageDeals = useCallback(async (currentLocale: string, isCancelled: () => boolean) => {
    setLoading(true);
    try {
      const [homepageRes, catalogPages] = await Promise.all([
        zyntroApi.getHomepage(currentLocale),
        Promise.allSettled([0, 1, 2, 3].map((p) => zyntroApi.listProducts({ locale: currentLocale, page: p, size: 48 }))),
      ]);
      if (isCancelled() || !homepageRes.data) return;
      const liveDeals = homepageRes.data.flashDeals ?? [];
      if (liveDeals.length === 0) {
        setHidden(true);
        setDeals([]);
        return;
      }

      const allCards: ApiProductCard[] = [];
      const bySlug = new Map<string, ApiProductCard>();
      for (const pageResult of catalogPages) {
        if (pageResult.status === "fulfilled" && pageResult.value.data?.items) {
          for (const card of pageResult.value.data.items) {
            allCards.push(card);
            bySlug.set(card.slug, card);
          }
        }
      }

      setHidden(false);
      setDeals(
        liveDeals.map((deal) =>
          mapDealToProduct(deal, resolveMatchingProductCard(deal, bySlug, allCards))
        )
      );

      const serverMs = Date.parse(homepageRes.data.serverTime);
      const offsetMs = Number.isNaN(serverMs) ? 0 : serverMs - Date.now();
      const endTimestamps = liveDeals
        .map((d) => Date.parse(d.endsAt))
        .filter((ms) => !Number.isNaN(ms));
      if (endTimestamps.length > 0) {
        const earliestEndMs = Math.min(...endTimestamps);
        const remainingSecs = Math.max(0, Math.floor((earliestEndMs - (Date.now() + offsetMs)) / 1000));
        setSecondsLeft(remainingSecs);
        hasRefetchedForExpiry.current = remainingSecs === 0;
      }
    } catch {
      if (isCancelled()) return;
      setHidden(false);
      setDeals(flashDeals);
    } finally {
      if (!isCancelled()) setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    hasRefetchedForExpiry.current = false;
    loadHomepageDeals(locale, () => !active);
    return () => {
      active = false;
    };
  }, [locale, reloadTick, loadHomepageDeals]);

  useEffect(() => {
    const timer = setInterval(() => {
      setSecondsLeft((prev) => {
        if (prev > 1) return prev - 1;
        if (prev === 1 && !hasRefetchedForExpiry.current) {
          hasRefetchedForExpiry.current = true;
          setReloadTick((t) => t + 1);
        }
        return 0;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  if (!loading && hidden) {
    return null;
  }

  const hours = String(Math.floor(secondsLeft / 3600)).padStart(2, "0");
  const mins = String(Math.floor((secondsLeft % 3600) / 60)).padStart(2, "0");
  const secs = String(secondsLeft % 60).padStart(2, "0");

  return (
    <section id="flash-deals" className="mx-auto max-w-7xl px-4 pt-14 sm:px-6">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-4">
        <div>
          <h2 className="text-xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-2xl">
            {t.flashTitle}
          </h2>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.flashSubtitle}
          </p>
        </div>

        <div className="flex items-center gap-2 text-xs font-normal">
          <Clock className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
          <span className="text-[var(--text-secondary)]">{t.endsIn}</span>
          <div
            dir="ltr"
            className="font-mono-tabular text-sm font-semibold text-[var(--text-primary)]"
          >
            {hours}:{mins}:{secs}
          </div>
        </div>
      </div>

      {loading ? (
        <ProductGridSkeleton count={4} />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {deals.map((product) => (
            <ProductCard key={product.id} product={product} />
          ))}
        </div>
      )}
    </section>
  );
}
