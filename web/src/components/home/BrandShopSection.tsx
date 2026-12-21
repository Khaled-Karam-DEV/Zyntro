"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useApp } from "@/context/AppContext";
import { CatalogBrand, zyntroApi } from "@/lib/api";
import { sanitizeImageSrc } from "@/lib/format";

const FALLBACK_BRANDS = [
  { slug: "samsung", name: "Samsung" },
  { slug: "apple", name: "Apple" },
  { slug: "lg", name: "LG" },
  { slug: "sony", name: "Sony" },
  { slug: "xiaomi", name: "Xiaomi" },
  { slug: "hp", name: "HP" },
  { slug: "dell", name: "Dell" },
  { slug: "lenovo", name: "Lenovo" },
];

export function BrandShopSection() {
  const { locale } = useApp();
  const [brands, setBrands] = useState<CatalogBrand[]>([]);
  const [brokenLogos, setBrokenLogos] = useState<Record<string, boolean>>({});

  useEffect(() => {
    let active = true;
    zyntroApi
      .getCatalogBrands(undefined, locale)
      .then((res) => {
        if (active && res.data && res.data.length > 0) {
          setBrands(res.data);
          setBrokenLogos({});
        }
      })
      .catch(() => {
        if (active) setBrands([]);
      });
    return () => {
      active = false;
    };
  }, [locale]);

  const displayBrands =
    brands.length > 0
      ? brands.map((b) => ({
          slug: b.slug,
          name: b.name,
          logoUrl: sanitizeImageSrc(b.logoUrl, ""),
        }))
      : FALLBACK_BRANDS.map((b) => ({ slug: b.slug, name: b.name, logoUrl: "" }));

  return (
    <section className="mx-auto max-w-[1440px] px-4 pt-10 sm:px-8 lg:px-12">
      <h2 className="font-display text-xl sm:text-2xl font-extrabold uppercase tracking-[-0.01em] text-[var(--text-primary)] mb-5">
        {locale === "ar" ? "تسوق حسب الماركة" : "BRAND SHOP"}
      </h2>

      <div className="flex items-center gap-4 sm:gap-7 overflow-x-auto pb-2">
        {displayBrands.map((brand) => {
          const showLogo = Boolean(brand.logoUrl) && !brokenLogos[brand.slug];
          return (
            <Link
              key={brand.slug}
              href={`/search?brand=${encodeURIComponent(brand.slug)}`}
              className="group flex h-20 w-20 sm:h-[104px] sm:w-[104px] shrink-0 items-center justify-center rounded-full border border-[var(--border-hairline)] bg-[var(--bg-raised)] p-3 text-center hover:border-[var(--text-primary)] transition-colors"
              title={brand.name}
            >
              {showLogo ? (
                <img
                  src={brand.logoUrl}
                  alt={brand.name}
                  loading="lazy"
                  onError={() =>
                    setBrokenLogos((prev) => ({ ...prev, [brand.slug]: true }))
                  }
                  className="max-h-full max-w-full object-contain mix-blend-multiply dark:mix-blend-normal"
                />
              ) : (
                <span className="font-display text-xs sm:text-sm font-extrabold uppercase tracking-[-0.02em] text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors line-clamp-2">
                  {brand.name}
                </span>
              )}
            </Link>
          );
        })}
      </div>
    </section>
  );
}
