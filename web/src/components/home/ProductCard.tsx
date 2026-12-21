"use client";

import React, { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Heart, Plus, Scale, Star } from "lucide-react";
import { ProductItem } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { useWishlist } from "@/context/WishlistContext";
import { useCompare } from "@/context/CompareContext";
import { TechIllustration } from "@/components/ui/TechIllustration";
import { formatPrice, formatRating, sanitizeImageSrc } from "@/lib/format";

function computeSavingsLabel(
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
  const savingsLabel = computeSavingsLabel(product, locale, t.currency);

  const handleAdd = async (e: React.MouseEvent<HTMLButtonElement>) => {
    e.preventDefault();
    e.stopPropagation();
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
  };

  const imageStage = (
    <>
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
            className={`relative z-[1] h-full w-full object-contain mix-blend-multiply dark:mix-blend-normal transition-opacity duration-200 ${
              loadedSrc === safeImageUrl ? "opacity-100" : "opacity-0"
            }`}
          />
        </>
      ) : (
        <TechIllustration kind={product.kind} className="h-32 w-32" />
      )}
    </>
  );

  const mediaContent = (
    <div className="relative aspect-square w-full overflow-hidden rounded-[16px] lg:rounded-[20px] bg-[var(--bg-raised)] select-none">
      {href ? (
        <Link
          href={href}
          className="flex h-full w-full items-center justify-center p-5"
        >
          {imageStage}
        </Link>
      ) : (
        <div className="flex h-full w-full items-center justify-center p-5">
          {imageStage}
        </div>
      )}

      {!inStock && (
        <div className="pointer-events-none absolute start-3 bottom-3 z-10 rounded-full bg-[var(--bg-surface)] px-2.5 py-0.5 text-[11px] font-medium text-[var(--negative)]">
          {t.outOfStock}
        </div>
      )}

      {/* Top-right Ghost Heart Button */}
      <button
        type="button"
        onClick={(e) => {
          e.stopPropagation();
          void toggleWishlist(product.id, null, product.slug);
        }}
        aria-label={t.ariaWishlist}
        className="absolute end-2.5 top-2.5 z-10 flex h-10 w-10 items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-surface)]/70 cursor-pointer transition-colors"
      >
        <Heart
          className={`h-5 w-5 ${liked ? "fill-[var(--accent)] text-[var(--accent)]" : ""}`}
          strokeWidth={1.5}
        />
      </button>

      {/* Top-left Subtle Compare Button */}
      {product.slug && (
        <button
          type="button"
          onClick={(e) => {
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
          className={`absolute start-2.5 top-2.5 z-10 flex h-8 w-8 items-center justify-center rounded-full cursor-pointer transition-colors ${
            inCompare
              ? "bg-[var(--accent)] text-white"
              : "bg-[var(--bg-surface)]/80 text-[var(--text-secondary)] hover:text-[var(--accent)]"
          }`}
        >
          <Scale className="h-4 w-4" strokeWidth={1.6} />
        </button>
      )}

      {/* Bottom-right Signature B.TECH Orange Circular + Quick-Add */}
      <button
        type="button"
        onClick={handleAdd}
        disabled={!inStock || adding}
        aria-label={!inStock ? t.outOfStock : t.addToCart}
        title={!inStock ? t.outOfStock : t.addToCart}
        className="absolute end-3 bottom-3 z-10 flex h-9 w-9 sm:h-10 sm:w-10 items-center justify-center rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] active:bg-[var(--accent-pressed)] text-white shadow-sm cursor-pointer transition-[background-color,transform] active:scale-95 disabled:bg-[#e2ddd9] disabled:text-[#aca7a5] disabled:cursor-not-allowed"
      >
        {adding ? (
          <span className="text-xs font-bold">…</span>
        ) : (
          <Plus className="h-5 w-5" strokeWidth={2.25} />
        )}
      </button>
    </div>
  );

  return (
    <article className="group flex h-full flex-col rounded-[20px] lg:rounded-[24px] border border-[var(--bg-raised)] bg-[var(--bg-surface)] p-3 transition-shadow hover:shadow-[var(--shadow-sm)]">
      {mediaContent}

      <div className="mt-4 flex flex-1 flex-col px-1">
        {/* Bold Price + Strikethrough */}
        <div className="flex flex-wrap items-baseline gap-2">
          <span
            className="font-display font-mono-tabular text-[18px] font-bold leading-tight tracking-[-0.02em] text-[var(--text-primary)]"
            dir="ltr"
          >
            {formatPrice(product.priceEgp)} {t.currency}
          </span>
          {product.oldPriceEgp && product.oldPriceEgp > product.priceEgp && (
            <span
              className="font-mono-tabular text-xs font-normal line-through text-[var(--text-muted)]"
              dir="ltr"
            >
              {formatPrice(product.oldPriceEgp)}
            </span>
          )}
        </div>

        {/* Installment Line */}
        <p className="mt-1 text-xs font-normal text-[var(--text-muted)]">
          {t.fromText}{" "}
          <span className="font-mono-tabular" dir="ltr">
            {formatPrice(product.monthlyInstallmentEgp)}
          </span>{" "}
          {t.currency}
          {t.perMonth}
        </p>

        {/* B.TECH Inline Orange Promo/Savings Text */}
        {savingsLabel && (
          <p className="mt-1 text-xs font-medium text-[var(--accent)]">
            {savingsLabel}
          </p>
        )}

        {/* Brand + Rating */}
        <div className="mt-2.5 flex items-center justify-between gap-2 text-xs">
          <span className="font-semibold text-[var(--text-primary)] truncate">
            {product.brand}
          </span>
          {(product.reviewCount ?? 0) > 0 || product.rating > 0 ? (
            <span className="inline-flex shrink-0 items-center gap-1 text-[var(--text-secondary)]">
              <Star className="h-3.5 w-3.5 text-[var(--accent)] fill-[var(--accent)]" strokeWidth={1.5} />
              <span className="font-mono-tabular" dir="ltr">
                {formatRating(product.rating)}
              </span>
            </span>
          ) : null}
        </div>

        {/* 2-Line Clamped Product Title */}
        {href ? (
          <Link href={href} className="mt-0.5 block">
            <h3 className="line-clamp-2 min-h-[2.5rem] text-sm font-normal leading-snug text-[var(--text-secondary)] group-hover:text-[var(--text-primary)] transition-colors">
              {title}
            </h3>
          </Link>
        ) : (
          <h3 className="mt-0.5 line-clamp-2 min-h-[2.5rem] text-sm font-normal leading-snug text-[var(--text-secondary)]">
            {title}
          </h3>
        )}

        {/* Pill Spec/Variant Chip */}
        {product.specChip && (
          <div className="mt-auto pt-3">
            <span
              dir="ltr"
              className="inline-block max-w-full truncate rounded-full border border-[var(--border-hairline)] px-2.5 py-0.5 text-[11px] font-medium text-[var(--text-primary)]"
            >
              {product.specChip}
            </span>
          </div>
        )}
      </div>
    </article>
  );
}
