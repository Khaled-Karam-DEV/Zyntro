"use client";

import React, { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Heart, ShieldCheck, Star } from "lucide-react";
import { ProductItem } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { TechIllustration } from "@/components/ui/TechIllustration";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { formatPrice, formatRating } from "@/lib/format";

export function ProductCard({ product }: { product: ProductItem }) {
  const { t, locale, addToCart } = useApp();
  const [liked, setLiked] = useState(false);
  const [imgFailed, setImgFailed] = useState(false);
  const [loadedSrc, setLoadedSrc] = useState<string | null>(null);
  const imgRef = useRef<HTMLImageElement | null>(null);

  useEffect(() => {
    setImgFailed(false);
    const img = imgRef.current;
    if (product.imageUrl && img && img.complete && img.naturalWidth > 0) {
      setLoadedSrc(product.imageUrl);
    } else if (!product.imageUrl) {
      setLoadedSrc(null);
    }
  }, [product.imageUrl]);

  const title = product.title ?? product.titleEn;
  const inStock = product.inStock !== false;
  const href = product.slug ? `/products/${encodeURIComponent(product.slug)}` : null;

  const mediaContent = (
    <div className="unslop-media relative flex h-44 items-center justify-center rounded-[12px] p-2.5 overflow-hidden">
      {product.discountBadge && (
        <div className="absolute start-2.5 top-2.5 z-10">
          <Badge variant="accent" className="font-semibold">
            {product.discountBadge}
          </Badge>
        </div>
      )}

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
          setLiked((prev) => !prev);
        }}
        aria-label={t.ariaWishlist}
        className="absolute end-2.5 top-2.5 z-10 flex h-8 w-8 items-center justify-center rounded-full bg-[var(--bg-surface)] text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
      >
        <Heart
          className={`h-4 w-4 ${liked ? "fill-[var(--accent)] text-[var(--accent)]" : ""}`}
          strokeWidth={1.5}
        />
      </button>

      {product.imageUrl && !imgFailed ? (
        <>
          {loadedSrc !== product.imageUrl && (
            <div className="absolute inset-0 bg-[var(--bg-raised)] animate-pulse" />
          )}
          <img
            ref={imgRef}
            src={product.imageUrl}
            alt={title}
            loading="lazy"
            onLoad={() => setLoadedSrc(product.imageUrl ?? null)}
            onError={() => setImgFailed(true)}
            className={`relative z-[1] h-full w-full object-contain transition-all duration-300 group-hover:scale-[1.03] ${
              loadedSrc === product.imageUrl ? "opacity-100" : "opacity-0"
            }`}
          />
        </>
      ) : (
        <TechIllustration kind={product.kind} className="h-32 w-32" />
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
          onClick={() => addToCart(title)}
          disabled={!inStock}
          className="w-full"
          size="md"
        >
          {inStock ? t.addToCart : t.outOfStock}
        </Button>
      </div>
    </article>
  );
}
