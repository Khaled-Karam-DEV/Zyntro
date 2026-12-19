"use client";

import React, { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Heart, Scale, ShieldCheck, Star } from "lucide-react";
import { ProductItem } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { useWishlist } from "@/context/WishlistContext";
import { useCompare } from "@/context/CompareContext";
import { TechIllustration } from "@/components/ui/TechIllustration";
import { Button } from "@/components/ui/Button";
import { formatPrice, formatRating, sanitizeImageSrc } from "@/lib/format";

function computeSavingsBadgeLabel(
  product: ProductItem,
  locale: "en" | "ar",
  currency: string
): string | null {
  const pctMatch = product.discountBadge?.match(/\d+/);
  const pct = pctMatch ? Number(pctMatch[0]) : 0;

  let savedAmount = 0;
  if (product.oldPriceEgp && product.oldPriceEgp > product.priceEgp) {
    const rawDiff = Math.round(product.oldPriceEgp - product.priceEgp);
    const rawPct = Math.round((rawDiff / product.oldPriceEgp) * 100);
    if (pct > 0 && product.hasVariants && rawPct > pct + 2) {
      savedAmount = Math.round((product.oldPriceEgp * pct) / 100);
    } else {
      savedAmount = rawDiff;
    }
  } else if (pct > 0 && pct < 100 && product.priceEgp > 0) {
    savedAmount = Math.round((product.priceEgp * pct) / (100 - pct));
  }

  if (savedAmount > 0) {
    const formatted = formatPrice(savedAmount);
    return locale === "ar" ? `وفّر ${formatted} ${currency}` : `Save ${formatted} ${currency}`;
  }
  return product.discountBadge ? product.discountBadge.replace(/^-/, "") : null;
}

export function ProductCard({ product }: { product: ProductItem }) {
  const { t, locale, addToCart } = useApp();
  const { addProductToCartBySlug } = useCart();
  const { isWishlisted, toggleWishlist } = useWishlist();
  const { isInCompare, toggleItem } = useCompare();
  const [adding, setAdding] = useState(false);
  const liked = isWishlisted(product.id);
  const inCompare = isInCompare(product.slug);
  const [imgFailed, setImgFailed] = useState(false);
  const [loadedSrc, setLoadedSrc] = useState<string | null>(null);
  const imgRef = useRef<HTMLImageElement | null>(null);
  const safeImageUrl = sanitizeImageSrc(product.imageUrl, "");

  useEffect(() => {
    setImgFailed(false);
    const img = imgRef.current;
    if (safeImageUrl && img && img.complete && img.naturalWidth > 0) {
      setLoadedSrc(safeImageUrl);
    } else if (!safeImageUrl) {
      setLoadedSrc(null);
    }
  }, [safeImageUrl]);

  const title = product.title ?? product.titleEn;
  const inStock = product.inStock !== false;
  const href = product.slug ? `/products/${encodeURIComponent(product.slug)}` : null;
  const savingsLabel = computeSavingsBadgeLabel(product, locale, t.currency);

  const mediaContent = (
    <div className="relative h-44 select-none">
      <div className="unslop-media relative flex h-full w-full items-center justify-center overflow-hidden rounded-[12px] p-2.5">
        {!inStock && (
          <div className="absolute start-2.5 bottom-2.5 z-10 text-[11px] font-medium text-[var(--negative)]">
            {t.outOfStock}
          </div>
        )}

        <button
          type="button"
          onClick={(e) => {
            e.preventDefault();
            e.stopPropagation();
            void toggleWishlist(product.id, null, product.slug);
          }}
          aria-label={t.ariaWishlist}
          className="absolute right-2.5 top-2.5 z-10 flex h-8 w-8 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
        >
          <Heart
            className={`h-4 w-4 ${liked ? "fill-[var(--accent)] text-[var(--accent)]" : ""}`}
            strokeWidth={1.5}
          />
        </button>

        {product.slug && (
          <button
            type="button"
            onClick={(e) => {
              e.preventDefault();
              e.stopPropagation();
              toggleItem({
                slug: product.slug!,
                name: title,
                imageUrl: safeImageUrl || null,
                categorySlug: product.categorySlug ?? "",
                categoryName: product.categoryName ?? "",
                priceEgp: product.priceEgp,
              });
            }}
            aria-label={inCompare ? t.comparedAction : t.compareAction}
            aria-pressed={inCompare}
            title={inCompare ? t.comparedAction : t.compareAction}
            className={`absolute right-2.5 top-12 z-10 flex h-8 w-8 items-center justify-center rounded-full cursor-pointer transition-colors ${
              inCompare
                ? "bg-[var(--accent)] text-white"
                : "bg-[var(--bg-surface)] text-[var(--text-muted)] hover:text-[var(--accent)]"
            }`}
          >
            <Scale className="h-4 w-4" strokeWidth={1.6} />
          </button>
        )}

        {safeImageUrl && !imgFailed ? (
          <>
            {loadedSrc !== safeImageUrl && (
              <div className="absolute inset-0 bg-[var(--bg-raised)] animate-pulse" />
            )}
            <img
              ref={imgRef}
              src={safeImageUrl}
              alt={title}
              loading="lazy"
              onLoad={() => setLoadedSrc(safeImageUrl || null)}
              onError={() => setImgFailed(true)}
              className={`relative z-[1] h-full w-full object-contain transition-all duration-300 group-hover:scale-[1.03] ${
                loadedSrc === safeImageUrl ? "opacity-100" : "opacity-0"
              }`}
            />
          </>
        ) : (
          <TechIllustration kind={product.kind} className="h-32 w-32" />
        )}
      </div>

      {savingsLabel && (
        <div
          aria-label={savingsLabel}
          className="pointer-events-none absolute -top-1.5 -left-1.5 z-20 h-[92px] w-[92px] overflow-hidden"
        >
          {/* 3D folded shadow tabs tucked behind top and left edges */}
          <span
            aria-hidden="true"
            className="absolute top-0 right-0 h-[6px] w-[6px] bg-[#7f1d1d]"
            style={{ clipPath: "polygon(100% 0, 100% 100%, 0 100%)" }}
          />
          <span
            aria-hidden="true"
            className="absolute bottom-0 left-0 h-[6px] w-[6px] bg-[#7f1d1d]"
            style={{ clipPath: "polygon(0 100%, 100% 0, 100% 100%)" }}
          />
          {/* 3D textured diagonal ribbon with top-left corner gap */}
          <div
            dir={locale === "ar" ? "rtl" : "ltr"}
            className="absolute top-[27px] -left-[36px] flex h-[22px] w-[148px] -rotate-45 items-center justify-center px-8 text-center text-[10px] font-bold tracking-[0.01em] text-white whitespace-nowrap"
            style={{
              background:
                "linear-gradient(180deg, #f87171 0%, #ef4444 16%, #dc2626 52%, #b91c1c 88%, #991b1b 100%)",
              boxShadow:
                "inset 0 1px 0 rgba(255,255,255,0.45), inset 0 -1px 0 rgba(0,0,0,0.35), 0 4px 10px rgba(127,29,29,0.42)",
              textShadow: "0 1px 1px rgba(0,0,0,0.45)",
              borderTop: "1px dashed rgba(255,255,255,0.35)",
              borderBottom: "1px dashed rgba(255,255,255,0.35)",
            }}
          >
            <span className="truncate">{savingsLabel}</span>
          </div>
        </div>
      )}
    </div>
  );

  return (
    <article className="unslop-card group flex flex-col justify-between p-3">
      <div>
        {href ? (
          <Link href={href} className="block">
            {mediaContent}
          </Link>
        ) : (
          mediaContent
        )}

        <div className="mt-3 flex items-center justify-between text-xs">
          <span className="font-normal text-[var(--text-muted)]">{product.brand}</span>
          {(product.reviewCount ?? 0) > 0 || product.rating > 0 ? (
            <span className="inline-flex items-center gap-1 font-normal text-[var(--text-secondary)]">
              <Star className="h-3.5 w-3.5 text-[var(--accent)] fill-[var(--accent)]" strokeWidth={1.5} />
              <span className="font-mono-tabular" dir="ltr">
                {formatRating(product.rating)}
              </span>
              {product.reviewCount !== undefined && product.reviewCount > 0 && (
                <span className="font-mono-tabular text-[11px] text-[var(--text-muted)]" dir="ltr">
                  ({product.reviewCount})
                </span>
              )}
            </span>
          ) : (
            <span className="text-[11px] text-[var(--text-muted)]">
              {locale === "ar" ? "جديد" : "New"}
            </span>
          )}
        </div>

        {href ? (
          <Link href={href} className="block hover:text-[var(--accent)] transition-colors">
            <h3 className="mt-1 line-clamp-2 min-h-[2.5rem] text-sm font-medium leading-snug text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors">
              {title}
            </h3>
          </Link>
        ) : (
          <h3 className="mt-1 line-clamp-2 min-h-[2.5rem] text-sm font-medium leading-snug text-[var(--text-primary)]">
            {title}
          </h3>
        )}

        <p className="mt-1 text-xs font-normal text-[var(--text-secondary)] truncate" dir="ltr">
          {product.specChip}
        </p>

        {(product.hasVariants || product.hasWarranty) && (
          <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px]">
            {product.hasVariants && (
              <span className="text-[var(--text-muted)]">
                {t.multipleOptions}
              </span>
            )}
            {product.hasWarranty && (
              <span className="inline-flex items-center gap-1 text-[var(--text-secondary)]">
                <ShieldCheck className="h-3.5 w-3.5 text-[var(--positive)]" />
                {t.officialWarrantyBadge}
              </span>
            )}
          </div>
        )}
      </div>

      <div className="mt-4 space-y-3">
        <div>
          <div className="flex items-baseline gap-2">
            <span className="font-mono-tabular text-base font-medium text-[var(--text-primary)]" dir="ltr">
              {formatPrice(product.priceEgp)} {t.currency}
            </span>
            {product.oldPriceEgp && (
              <span className="font-mono-tabular text-xs font-normal line-through text-[var(--text-muted)]" dir="ltr">
                {formatPrice(product.oldPriceEgp)}
              </span>
            )}
          </div>
          <p className="mt-1 text-xs font-normal text-[var(--text-secondary)]">
            {t.fromText}{" "}
            <span className="font-mono-tabular" dir="ltr">
              {formatPrice(product.monthlyInstallmentEgp)}
            </span>{" "}
            {t.currency}
            {t.perMonth}
          </p>
        </div>

        <Button
          onClick={async () => {
            if (adding || !inStock) return;
            if (product.slug) {
              setAdding(true);
              try {
                await addProductToCartBySlug(product.slug, `${t.addedToast}: ${title}`);
              } finally {
                setAdding(false);
              }
            } else {
              addToCart(title);
            }
          }}
          disabled={!inStock || adding}
          className="w-full"
          size="md"
        >
          {!inStock ? t.outOfStock : adding ? "..." : t.addToCart}
        </Button>
      </div>
    </article>
  );
}
