"use client";

import React, { useState } from "react";
import Link from "next/link";
import { categories, toIllustrationKind } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { TechIllustration } from "@/components/ui/TechIllustration";

const CATEGORY_IMAGES: Record<string, string> = {
  phones: "/images/categories/phones.jpg",
  smartwatches: "/images/categories/smartwatches.jpg",
  laptops: "/images/categories/laptops.jpg",
  tvs: "/images/categories/tvs.jpg",
  appliances: "/images/categories/appliances.jpg",
  audio: "/images/categories/audio.jpg",
  gaming: "/images/categories/gaming.jpg",
};

export function CategoryGrid() {
  const { locale, t, megaMenuNodes } = useApp();
  const [failedImages, setFailedImages] = useState<Record<string, boolean>>({});

  const displayCategories =
    megaMenuNodes.length > 0
      ? megaMenuNodes.map((node) => ({
          id: node.slug,
          name: node.name,
          kind: toIllustrationKind(node.iconKey),
        }))
      : categories.map((cat) => ({
          id: cat.id,
          name: locale === "ar" ? cat.nameAr : cat.nameEn,
          kind: cat.kind,
        }));

  return (
    <section id="categories" className="mx-auto max-w-[1440px] px-4 pt-12 sm:px-8 lg:px-12">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <h2 className="font-display text-xl sm:text-2xl font-extrabold uppercase tracking-[-0.01em] text-[var(--text-primary)]">
          {t.categoriesTitle}
        </h2>
        <Link
          href="/categories"
          className="rounded-full bg-[var(--bg-raised)] px-4 py-2 text-xs font-medium text-[var(--text-primary)] hover:bg-[var(--border-hairline)] transition-colors"
        >
          {t.viewAll}
        </Link>
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-5 lg:grid-cols-6">
        {displayCategories.map((cat) => {
          const imageUrl = CATEGORY_IMAGES[cat.id];
          const showPhoto = Boolean(imageUrl) && !failedImages[cat.id];
          return (
            <Link
              key={cat.id}
              href={`/categories?dept=${encodeURIComponent(cat.id)}`}
              className="group relative flex aspect-[200/268] flex-col justify-between overflow-hidden rounded-[12px] lg:rounded-[8px] bg-[var(--bg-raised)] p-4 lg:p-5 text-start transition-transform hover:-translate-y-0.5"
            >
              <span className="relative z-10 text-sm font-medium leading-snug text-[var(--text-primary)]">
                {cat.name}
              </span>

              <div className="mt-auto flex h-[68%] w-full items-end justify-center overflow-hidden">
                {showPhoto ? (
                  <img
                    src={imageUrl}
                    alt={cat.name}
                    loading="lazy"
                    onError={() => setFailedImages((prev) => ({ ...prev, [cat.id]: true }))}
                    className="h-full w-full object-contain mix-blend-multiply dark:mix-blend-normal transition-transform duration-200 group-hover:scale-105"
                  />
                ) : (
                  <TechIllustration kind={cat.kind} className="h-24 w-24" />
                )}
              </div>
            </Link>
          );
        })}
      </div>
    </section>
  );
}
