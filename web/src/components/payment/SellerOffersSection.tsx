"use client";

import React, { useEffect, useState } from "react";
import { ShieldCheck, Star, Store, Truck } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { ProductSellerOffersResponseDto, zyntroApi } from "@/lib/api";
import { formatPrice, formatRating } from "@/lib/format";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";

interface SellerOffersSectionProps {
  productSlug: string;
  sku: string | null | undefined;
  productTitle: string;
}

export function SellerOffersSection({
  productSlug,
  sku,
  productTitle,
}: SellerOffersSectionProps) {
  const { t, locale } = useApp();
  const { addSkuToCart, mutating } = useCart();
  const [data, setData] = useState<ProductSellerOffersResponseDto | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    zyntroApi
      .getProductOffers(productSlug, sku, locale, { signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted) {
          setData(res.data ?? null);
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setData(null);
        }
      });
    return () => controller.abort();
  }, [productSlug, sku, locale]);

  if (!data || data.offers.length === 0) {
    return null;
  }

  return (
    <section className="space-y-3">
      <div className="flex items-baseline justify-between gap-2">
        <h2 className="text-sm font-bold uppercase tracking-wider text-[var(--text-primary)]">
          {t.sellerOffersTitle}
        </h2>
        <span className="text-xs text-[var(--text-muted)]">{t.sellerOffersSubtitle}</span>
      </div>

      <div className="space-y-2.5">
        {data.offers.map((offer) => (
          <div
            key={offer.id}
            className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-[14px] bg-[var(--bg-surface)] p-4"
          >
            <div className="space-y-1.5 min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1.5 text-sm font-bold text-[var(--text-primary)]">
                  <Store className="h-4 w-4 text-[var(--accent)]" />
                  {offer.sellerName}
                </span>
                <span className="inline-flex items-center gap-1 text-xs text-[var(--text-secondary)]">
                  <Star className="h-3.5 w-3.5 text-[var(--accent)] fill-[var(--accent)]" />
                  <span className="font-mono-tabular font-semibold" dir="ltr">
                    {formatRating(offer.sellerRating)}
                  </span>
                  <span className="font-mono-tabular text-[var(--text-muted)]" dir="ltr">
                    ({offer.sellerReviewCount})
                  </span>
                </span>
              </div>

              <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-secondary)]">
                {offer.fulfilledByZyntro && (
                  <Badge variant="accent" className="rounded-full bg-[var(--bg-raised)] px-2.5 py-0.5 text-[11px]">
                    <Truck className="me-1 h-3 w-3" />
                    {t.sellerFulfilledByZyntro}
                  </Badge>
                )}
                {offer.warrantyMonths > 0 && (
                  <span className="inline-flex items-center gap-1 text-[11px] text-[var(--text-secondary)]">
                    <ShieldCheck className="h-3.5 w-3.5 text-[var(--positive)]" />
                    {t.sellerWarrantyMonths.replace("{months}", String(offer.warrantyMonths))}
                  </span>
                )}
              </div>
            </div>

            <div className="flex items-center justify-between sm:justify-end gap-4 shrink-0">
              <div className="text-start sm:text-end">
                <p className="font-mono-tabular text-base font-bold text-[var(--text-primary)]" dir="ltr">
                  {formatPrice(offer.price)} {data.currency}
                </p>
                <p className="text-[11px] text-[var(--positive)]">
                  {offer.inStock ? t.sellerInStock : t.outOfStock}
                </p>
              </div>
              <Button
                size="sm"
                disabled={mutating || !offer.inStock}
                onClick={() =>
                  void addSkuToCart(
                    offer.offerSku,
                    1,
                    `${t.addedToast}: ${productTitle} (${offer.sellerName})`
                  )
                }
              >
                {t.sellerAddToCart}
              </Button>
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
