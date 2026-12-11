"use client";

import React, { useEffect, useState } from "react";
import { Clock } from "lucide-react";
import { flashDeals, IllustrationKind, ProductItem } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";
import { FlashDealItem, zyntroApi } from "@/lib/api";

const VALID_KINDS: Set<string> = new Set([
  "smartphone",
  "laptop",
  "tv",
  "appliance",
  "audio",
  "gaming",
  "smartwatch",
  "speaker",
]);

function toIllustrationKind(iconKey: string): IllustrationKind {
  return VALID_KINDS.has(iconKey) ? (iconKey as IllustrationKind) : "smartphone";
}

function mapDealToProduct(deal: FlashDealItem): ProductItem {
  return {
    id: deal.id,
    titleEn: deal.title,
    titleAr: deal.title,
    brand: deal.brand,
    specChip: deal.specSummary,
    priceEgp: deal.dealPrice,
    oldPriceEgp: deal.originalPrice > deal.dealPrice ? deal.originalPrice : undefined,
    monthlyInstallmentEgp: deal.monthlyInstallment,
    rating: deal.rating,
    discountBadge: deal.discountPercent > 0 ? `-${deal.discountPercent}%` : undefined,
    kind: toIllustrationKind(deal.iconKey),
  };
}

export function FlashDealsSection() {
  const { locale, t } = useApp();
  const [loading, setLoading] = useState(true);
  const [deals, setDeals] = useState<ProductItem[]>([]);
  const [hidden, setHidden] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState(5 * 3600 + 42 * 60 + 18);

  useEffect(() => {
    let active = true;
    setLoading(true);

    zyntroApi
      .getHomepage(locale)
      .then((res) => {
        if (!active || !res.data) return;
        const liveDeals = res.data.flashDeals ?? [];
        if (liveDeals.length === 0) {
          setHidden(true);
          setDeals([]);
          return;
        }
        setHidden(false);
        setDeals(liveDeals.map(mapDealToProduct));

        const serverMs = Date.parse(res.data.serverTime);
        const offsetMs = Number.isNaN(serverMs) ? 0 : serverMs - Date.now();
        const endTimestamps = liveDeals
          .map((d) => Date.parse(d.endsAt))
          .filter((ms) => !Number.isNaN(ms));
        if (endTimestamps.length > 0) {
          const earliestEndMs = Math.min(...endTimestamps);
          const remainingSecs = Math.max(0, Math.floor((earliestEndMs - (Date.now() + offsetMs)) / 1000));
          setSecondsLeft(remainingSecs);
        }
      })
      .catch(() => {
        if (!active) return;
        setHidden(false);
        setDeals(flashDeals);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [locale]);

  useEffect(() => {
    const timer = setInterval(() => {
      setSecondsLeft((prev) => (prev > 0 ? prev - 1 : 0));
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
            className="flex items-center gap-1 font-mono-tabular text-xs font-medium text-[var(--text-primary)]"
          >
            {[hours, mins, secs].map((unit, idx) => (
              <React.Fragment key={idx}>
                <span className="rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] px-2 py-1">
                  {unit}
                </span>
                {idx < 2 && <span className="text-[var(--text-muted)]">:</span>}
              </React.Fragment>
            ))}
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
