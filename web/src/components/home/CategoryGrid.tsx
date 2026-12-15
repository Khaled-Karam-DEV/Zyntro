"use client";

import React from "react";
import Link from "next/link";
import { ArrowUpRight } from "lucide-react";
import { categories, toIllustrationKind } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { TechIllustration } from "@/components/ui/TechIllustration";

export function CategoryGrid() {
  const { locale, t, megaMenuNodes } = useApp();

  const displayCategories =
    megaMenuNodes.length > 0
      ? megaMenuNodes.map((node) => ({
          id: node.slug,
          name: node.name,
          count: node.itemCount,
          kind: toIllustrationKind(node.iconKey),
        }))
      : categories.map((cat) => ({
          id: cat.id,
          name: locale === "ar" ? cat.nameAr : cat.nameEn,
          count: cat.count,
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

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-6">
        {displayCategories.map((cat) => (
          <Link
            key={cat.id}
            href={`/categories?dept=${encodeURIComponent(cat.id)}`}
            className="unslop-card group flex flex-col justify-between p-4 text-start"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-normal text-[var(--text-muted)]">
                <span className="font-mono-tabular">{cat.count}</span> {t.itemsLabel}
              </span>
            </div>

            <div className="my-4 flex h-24 items-center justify-center">
              <TechIllustration kind={cat.kind} className="h-24 w-24" />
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
        ))}
      </div>
    </section>
  );
}
