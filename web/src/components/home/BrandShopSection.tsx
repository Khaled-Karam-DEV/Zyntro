"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useApp } from "@/context/AppContext";
import { CatalogBrand, zyntroApi } from "@/lib/api";
import { sanitizeImageSrc } from "@/lib/format";

const LOCAL_BRAND_LOGOS: Record<string, string> = {
  samsung: "/images/brands/samsung.svg",
  apple: "/images/brands/apple.svg",
  lg: "/images/brands/lg.svg",
  sony: "/images/brands/sony.svg",
  asus: "/images/brands/asus.svg",
  xiaomi: "/images/brands/xiaomi.svg",
  tornado: "/images/brands/tornado.svg",
  sonos: "/images/brands/sonos.svg",
  bosch: "/images/brands/bosch.svg",
  hp: "/images/brands/hp.svg",
};

const COMPACT_LOGO_SLUGS = new Set(["apple", "hp", "xiaomi", "lg", "bosch"]);

const FALLBACK_BRANDS = [
  { slug: "samsung", name: "Samsung" },
  { slug: "apple", name: "Apple" },
  { slug: "lg", name: "LG" },
  { slug: "sony", name: "Sony" },
  { slug: "asus", name: "ASUS" },
  { slug: "xiaomi", name: "Xiaomi" },
  { slug: "tornado", name: "Tornado" },
  { slug: "sonos", name: "Sonos" },
  { slug: "bosch", name: "Bosch" },
  { slug: "hp", name: "HP" },
];

export function BrandShopSection() {
  const { locale } = useApp();
  const [brands, setBrands] = useState<CatalogBrand[]>([]);
  const [brokenLogos, setBrokenLogos] = useState<Record<string, boolean>>({});

  useEffect(() => {
    const controller = new AbortController();
    zyntroApi
      .getCatalogBrands(undefined, locale, { signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted && res.data && res.data.length > 0) {
          setBrands(res.data);
          setBrokenLogos({});
        }
      })
      .catch((err: unknown) => {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (!controller.signal.aborted) setBrands([]);
      });
    return () => {
      controller.abort();
    };
  }, [locale]);

  const displayBrands =
    brands.length > 0
      ? brands.map((b) => {
          const slugKey = b.slug.toLowerCase();
          return {
            slug: b.slug,
            name: b.name,
            logoUrl: sanitizeImageSrc(b.logoUrl, "") || LOCAL_BRAND_LOGOS[slugKey] || "",
          };
        })
      : FALLBACK_BRANDS.map((b) => ({
          slug: b.slug,
          name: b.name,
          logoUrl: LOCAL_BRAND_LOGOS[b.slug] || "",
        }));

  return (
    <section className="mx-auto max-w-[1440px] px-4 pt-10 sm:px-8 lg:px-12">
      <h2 className="font-display text-xl sm:text-2xl font-extrabold uppercase tracking-[-0.01em] text-[var(--text-primary)] mb-5">
        {locale === "ar" ? "تسوق حسب الماركة" : "BRAND SHOP"}
      </h2>

      <div className="flex items-center gap-4 sm:gap-6 overflow-x-auto pb-2">
        {displayBrands.map((brand) => {
          const showLogo = Boolean(brand.logoUrl) && !brokenLogos[brand.slug];
          const isCompact = COMPACT_LOGO_SLUGS.has(brand.slug.toLowerCase());
          return (
            <Link
              key={brand.slug}
              href={`/search?brand=${encodeURIComponent(brand.slug)}`}
              aria-label={brand.name}
              title={brand.name}
              className="group flex h-20 w-20 sm:h-[108px] sm:w-[108px] shrink-0 items-center justify-center rounded-full border border-[var(--border-hairline)] bg-white p-4 sm:p-5 shadow-[var(--shadow-sm)] transition-[border-color,transform] duration-150 hover:border-[var(--accent)] hover:scale-[1.03]"
            >
              {showLogo ? (
                <img
                  src={brand.logoUrl}
                  alt={brand.name}
                  loading="lazy"
                  onError={() =>
                    setBrokenLogos((prev) => ({ ...prev, [brand.slug]: true }))
                  }
                  className={
                    isCompact
                      ? "max-h-10 sm:max-h-11 max-w-[70%] w-auto object-contain"
                      : "max-h-9 sm:max-h-12 max-w-[88%] w-auto object-contain"
                  }
                />
              ) : (
                <span className="font-display text-xs sm:text-sm font-extrabold uppercase tracking-[-0.02em] text-[#100400] group-hover:text-[var(--accent)] transition-colors line-clamp-2 text-center">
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
