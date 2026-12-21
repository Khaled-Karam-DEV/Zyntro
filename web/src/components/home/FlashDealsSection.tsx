"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Clock } from "lucide-react";
import {
  flashDeals,
  mapDealToProduct,
  ProductItem,
} from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { zyntroApi } from "@/lib/api";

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
      const homepageRes = await zyntroApi.getHomepage(currentLocale);
      if (isCancelled() || !homepageRes.data) return;
      const liveDeals = homepageRes.data.flashDeals ?? [];
      if (liveDeals.length === 0) {
        setHidden(true);
        setDeals([]);
        return;
      }

      setHidden(false);
      setDeals(liveDeals.map(mapDealToProduct));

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
    <section id="flash-deals" className="mx-auto max-w-[1440px] px-4 pt-12 sm:px-8 lg:px-12">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="font-display text-xl sm:text-2xl font-extrabold uppercase tracking-[-0.01em] text-[var(--text-primary)]">
            {t.flashTitle}
          </h2>
          <div className="inline-flex items-center gap-1.5 rounded-full bg-[var(--accent-soft)] px-3.5 py-1.5 text-xs font-bold text-[var(--accent)]">
            <Clock className="h-3.5 w-3.5" strokeWidth={2} />
            <span className="font-mono-tabular" dir="ltr">
              {hours}:{mins}:{secs}
            </span>
          </div>
        </div>

        <Link
          href="/search?discounted=true"
          className="rounded-full bg-[var(--bg-raised)] px-4 py-2 text-xs font-medium text-[var(--text-primary)] hover:bg-[var(--border-hairline)] transition-colors"
        >
          {t.viewAll}
        </Link>
      </div>

      {loading ? (
        <ProductGridSkeleton count={5} />
      ) : (
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5 lg:gap-5">
          {deals.map((product) => (
            <ProductCard key={product.id} product={product} />
          ))}
        </div>
      )}
    </section>
  );
}
