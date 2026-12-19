"use client";

import React, { useState } from "react";
import Link from "next/link";
import { ArrowUpRight } from "lucide-react";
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
    <section id="categories" className="mx-auto max-w-7xl px-4 pt-12 sm:px-6">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 className="text-xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-2xl">
            {t.categoriesTitle}
          </h2>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.categoriesSubtitle}
          </p>
        </div>
        <Link
          href="/categories"
          className="text-sm font-medium text-[var(--accent)] hover:underline"
        >
          {t.browseDepartments}
        </Link>
      </div>

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 lg:grid-cols-7">
        {displayCategories.map((cat) => {
          const imageUrl = CATEGORY_IMAGES[cat.id];
          const showPhoto = Boolean(imageUrl) && !failedImages[cat.id];
          return (
            <Link
              key={cat.id}
              href={`/categories?dept=${encodeURIComponent(cat.id)}`}
              className="unslop-card group flex flex-col justify-between p-4 text-start"
            >
              <div className="mb-3.5 flex aspect-square w-full items-center justify-center overflow-hidden rounded-[10px] bg-[#f1f4f8]">
                {showPhoto ? (
                  <img
                    src={imageUrl}
                    alt={cat.name}
                    loading="lazy"
                    onError={() => setFailedImages((prev) => ({ ...prev, [cat.id]: true }))}
                    className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.04]"
                  />
                ) : (
                  <TechIllustration kind={cat.kind} className="h-24 w-24" />
                )}
              </div>

              <div className="flex items-end justify-between gap-2">
                <span className="text-sm font-medium leading-tight text-[var(--text-primary)]">
                  {cat.name}
                </span>
                <ArrowUpRight
                  className={`h-4 w-4 shrink-0 text-[var(--text-muted)] group-hover:text-[var(--text-primary)] transition-colors ${
                    locale === "ar" ? "-scale-x-100" : ""
                  }`}
                  strokeWidth={1.5}
                />
              </div>
            </Link>
          );
        })}
      </div>
    </section>
  );
}
