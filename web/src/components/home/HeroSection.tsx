"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { Button } from "@/components/ui/Button";
import { HeroSkeleton } from "@/components/ui/Skeleton";
import { HeroBannerItem, zyntroApi } from "@/lib/api";
import { sanitizeHref, sanitizeImageSrc } from "@/lib/format";

export function HeroSection() {
  const { t, locale } = useApp();
  const [banners, setBanners] = useState<HeroBannerItem[]>([]);
  const [activeIdx, setActiveIdx] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    zyntroApi
      .getHomepage(locale)
      .then((res) => {
        if (!active) return;
        const list = res.data?.banners ?? [];
        setBanners(list);
        setActiveIdx(0);
      })
      .catch(() => {
        if (active) setBanners([]);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [locale]);

  useEffect(() => {
    if (banners.length <= 1) return;
    const timer = setInterval(() => {
      setActiveIdx((prev) => (prev + 1) % banners.length);
    }, 6000);
    return () => clearInterval(timer);
  }, [banners.length]);

  if (loading) {
    return <HeroSkeleton />;
  }

  const banner = banners[activeIdx] ?? null;
  const ctaLabel = banner?.ctaLabel || t.heroCtaPrimary;
  const ctaLink = sanitizeHref(banner?.ctaLink, "#trending");
  const imageUrl = sanitizeImageSrc(banner?.imageUrl, "/images/hero-hardware.jpg");

  return (
    <section className="mx-auto max-w-[1440px] px-4 pt-5 pb-2 sm:px-8 lg:px-12">
      <div className="relative overflow-hidden rounded-[20px] lg:rounded-[24px] min-h-[300px] sm:min-h-[380px] lg:min-h-[440px] bg-[#100400] flex items-center">
        <img
          src={imageUrl}
          alt={banner?.title || "Zyntro studio hardware"}
          className="absolute inset-0 h-full w-full object-cover object-center"
        />

        {/* Directional Dark Gradient Scrim for Crisp White Text */}
        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-r from-[#100400]/85 via-[#100400]/45 to-transparent rtl:bg-gradient-to-l"
        />

        {/* Overlay Content */}
        <div className="relative z-10 max-w-xl p-7 sm:p-12 lg:p-16 space-y-4">
          <h1 className="font-display text-3xl sm:text-4xl lg:text-[46px] font-extrabold leading-[1.08] tracking-[-0.02em] text-white">
            {banner?.title ? (
              <span className="block">{banner.title}</span>
            ) : (
              <>
                <span className="block">{t.heroTitleLine1}</span>
                <span className="block">{t.heroTitleLine2}</span>
              </>
            )}
          </h1>

          <p className="max-w-md text-sm sm:text-base font-normal leading-relaxed text-white/85">
            {banner?.subtitle || t.heroSubtitle}
          </p>

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <Link href={ctaLink}>
              <Button
                size="md"
                className="rounded-full bg-white hover:bg-[#f5f2f0] active:bg-[#e2ddd9] text-[#100400] px-7 h-11 font-semibold"
              >
                {ctaLabel}
              </Button>
            </Link>
          </div>
        </div>

        {/* Carousel Prev/Next Controls */}
        {banners.length > 1 && (
          <>
            <button
              type="button"
              onClick={() => setActiveIdx((prev) => (prev - 1 + banners.length) % banners.length)}
              aria-label={locale === "ar" ? "السابق" : "Previous banner"}
              className="hidden sm:flex absolute start-4 top-1/2 -translate-y-1/2 z-10 h-10 w-10 items-center justify-center rounded-full bg-white/90 text-[#100400] shadow-[var(--shadow-sm)] hover:bg-white cursor-pointer transition-colors"
            >
              <ChevronLeft className="h-5 w-5 rtl:rotate-180" />
            </button>
            <button
              type="button"
              onClick={() => setActiveIdx((prev) => (prev + 1) % banners.length)}
              aria-label={locale === "ar" ? "التالي" : "Next banner"}
              className="hidden sm:flex absolute end-4 top-1/2 -translate-y-1/2 z-10 h-10 w-10 items-center justify-center rounded-full bg-white/90 text-[#100400] shadow-[var(--shadow-sm)] hover:bg-white cursor-pointer transition-colors"
            >
              <ChevronRight className="h-5 w-5 rtl:rotate-180" />
            </button>

            {/* Bottom-Center Pill Dots */}
            <div className="absolute bottom-4 start-1/2 -translate-x-1/2 rtl:translate-x-1/2 z-10 flex items-center gap-1.5 rounded-full bg-black/35 px-3 py-1.5 backdrop-blur-sm">
              {banners.map((b, idx) => (
                <button
                  key={b.id}
                  type="button"
                  onClick={() => setActiveIdx(idx)}
                  aria-label={`${idx + 1} / ${banners.length}`}
                  className={`h-1.5 rounded-full cursor-pointer transition-all ${
                    idx === activeIdx ? "w-6 bg-white" : "w-1.5 bg-white/50 hover:bg-white/80"
                  }`}
                />
              ))}
            </div>
          </>
        )}
      </div>
    </section>
  );
}
