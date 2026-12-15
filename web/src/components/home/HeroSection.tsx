"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { Button } from "@/components/ui/Button";
import { HeroSkeleton } from "@/components/ui/Skeleton";
import { HeroBannerItem, zyntroApi } from "@/lib/api";
import { sanitizeHref, sanitizeImageSrc } from "@/lib/format";

export function HeroSection() {
  const { t, locale } = useApp();
  const [banner, setBanner] = useState<HeroBannerItem | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    zyntroApi
      .getHomepage(locale)
      .then((res) => {
        if (!active) return;
        const first = res.data?.banners?.[0] ?? null;
        setBanner(first);
      })
      .catch(() => {
        if (active) setBanner(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [locale]);

  if (loading) {
    return <HeroSkeleton />;
  }

  const ctaLabel = banner?.ctaLabel || t.heroCtaPrimary;
  const ctaLink = sanitizeHref(banner?.ctaLink, "#trending");
  const imageUrl = sanitizeImageSrc(banner?.imageUrl, "/images/hero-hardware.jpg");

  return (
    <section className="mx-auto max-w-7xl px-4 pt-10 pb-4 sm:px-6 lg:pt-14 lg:pb-6">
      <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-12 lg:gap-12">
        <div className="lg:col-span-6 space-y-5">
          <h1 className="text-4xl font-medium tracking-[-0.03em] text-[var(--text-primary)] lg:text-[56px] lg:leading-[1.06]">
            {banner?.title ? (
              <span className="block">{banner.title}</span>
            ) : (
              <>
                <span className="block">{t.heroTitleLine1}</span>
                <span className="block">{t.heroTitleLine2}</span>
              </>
            )}
          </h1>

          <p className="max-w-xl text-lg font-normal leading-relaxed text-[var(--text-secondary)]">
            {banner?.subtitle || t.heroSubtitle}
          </p>

          <div className="flex flex-wrap items-center gap-3 pt-1">
            <Link href={ctaLink}>
              <Button size="lg" variant="primary">
                <span>{ctaLabel}</span>
                <ArrowRight
                  className={`h-4 w-4 ${locale === "ar" ? "rotate-180" : ""}`}
                  strokeWidth={1.5}
                />
              </Button>
            </Link>
            <Link href="#flash-deals">
              <Button size="lg" variant="secondary">
                <span>{t.heroCtaSecondary}</span>
              </Button>
            </Link>
          </div>
        </div>

        <div className="lg:col-span-6">
          <div className="rounded-[14px] bg-[var(--bg-surface)] overflow-hidden">
            <img
              src={imageUrl}
              alt={banner?.title || "Zyntro studio hardware"}
              className="w-full h-auto object-cover"
            />
          </div>
        </div>
      </div>
    </section>
  );
}
