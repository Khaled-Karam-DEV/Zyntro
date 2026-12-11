"use client";

import React from "react";
import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { Button } from "@/components/ui/Button";

export function HeroSection() {
  const { t, locale } = useApp();

  return (
    <section className="mx-auto max-w-7xl px-4 pt-10 pb-4 sm:px-6 lg:pt-14 lg:pb-6">
      <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-12 lg:gap-12">
        <div className="lg:col-span-6 space-y-5">
          <h1 className="text-4xl font-medium tracking-[-0.03em] text-[var(--text-primary)] lg:text-[56px] lg:leading-[1.06]">
            <span className="block">{t.heroTitleLine1}</span>
            <span className="block">{t.heroTitleLine2}</span>
          </h1>

          <p className="max-w-xl text-lg font-normal leading-relaxed text-[var(--text-secondary)]">
            {t.heroSubtitle}
          </p>

          <div className="flex flex-wrap items-center gap-3 pt-1">
            <Link href="#trending">
              <Button size="lg" variant="primary">
                <span>{t.heroCtaPrimary}</span>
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
          <div className="rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] shadow-[var(--shadow-md)] overflow-hidden">
            <img
              src="/images/hero-hardware.jpg"
              alt="Zyntro studio hardware"
              className="w-full h-auto object-cover"
            />
          </div>
        </div>
      </div>
    </section>
  );
}
