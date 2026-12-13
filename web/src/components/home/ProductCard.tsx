"use client";

import React, { useState } from "react";
import { Heart, Star } from "lucide-react";
import { ProductItem } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { TechIllustration } from "@/components/ui/TechIllustration";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";

export function ProductCard({ product }: { product: ProductItem }) {
  const { locale, t, addToCart } = useApp();
  const [liked, setLiked] = useState(false);

  const title = product.title ?? (locale === "ar" ? product.titleAr : product.titleEn);

  return (
    <article className="unslop-card flex flex-col justify-between p-3">
      <div>
        <div className="unslop-media relative flex h-44 items-center justify-center rounded-[8px] p-4 overflow-hidden">
          {product.discountBadge && (
            <div className="absolute start-2.5 top-2.5 z-10">
              <Badge variant="accent">{product.discountBadge}</Badge>
            </div>
          )}

          <button
            type="button"
            onClick={() => setLiked((prev) => !prev)}
            aria-label={t.ariaWishlist}
            className="absolute end-2.5 top-2.5 z-10 flex h-8 w-8 items-center justify-center rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-muted)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
          >
            <Heart
              className={`h-4 w-4 ${liked ? "fill-[var(--accent)] text-[var(--accent)]" : ""}`}
              strokeWidth={1.5}
            />
          </button>

          <TechIllustration kind={product.kind} className="h-32 w-32" />
        </div>

        <div className="mt-3 flex items-center justify-between text-xs">
          <span className="font-normal text-[var(--text-muted)]">{product.brand}</span>
          <span className="inline-flex items-center gap-1 font-normal text-[var(--text-secondary)]">
            <Star className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
            <span className="font-mono-tabular">{product.rating.toFixed(1)}</span>
          </span>
        </div>

        <h3 className="mt-1 line-clamp-2 min-h-[2.5rem] text-sm font-medium leading-snug text-[var(--text-primary)]">
          {title}
        </h3>
        <p className="mt-1 text-xs font-normal text-[var(--text-secondary)] truncate">
          {product.specChip}
        </p>
      </div>

      <div className="mt-4 space-y-3">
        <div>
          <div className="flex items-baseline gap-2">
            <span className="font-mono-tabular text-base font-medium text-[var(--text-primary)]">
              {product.priceEgp.toLocaleString()} {t.currency}
            </span>
            {product.oldPriceEgp && (
              <span className="font-mono-tabular text-xs font-normal line-through text-[var(--text-muted)]">
                {product.oldPriceEgp.toLocaleString()}
              </span>
            )}
          </div>
          <p className="mt-1 text-xs font-normal text-[var(--text-secondary)]">
            {t.fromText}{" "}
            <span className="font-mono-tabular">
              {product.monthlyInstallmentEgp.toLocaleString()}
            </span>{" "}
            {t.currency}
            {t.perMonth}
          </p>
        </div>

        <Button onClick={() => addToCart(title)} className="w-full" size="md">
          {t.addToCart}
        </Button>
      </div>
    </article>
  );
}
