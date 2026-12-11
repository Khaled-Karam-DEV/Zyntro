"use client";

import React from "react";
import { ArrowUpRight } from "lucide-react";
import { categories } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { TechIllustration } from "@/components/ui/TechIllustration";

export function CategoryGrid() {
  const { locale, t, setSearchQuery } = useApp();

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
      </div>

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-6">
        {categories.map((cat) => {
          const name = locale === "ar" ? cat.nameAr : cat.nameEn;
          return (
            <button
              key={cat.id}
              type="button"
              onClick={() => setSearchQuery(cat.nameEn.split(" ")[0])}
              className="unslop-card group flex flex-col justify-between p-4 text-start cursor-pointer"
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
                  {name}
                </span>
                <ArrowUpRight
                  className={`h-4 w-4 shrink-0 text-[var(--text-muted)] group-hover:text-[var(--text-primary)] transition-colors ${
                    locale === "ar" ? "-scale-x-100" : ""
                  }`}
                  strokeWidth={1.5}
                />
              </div>
            </button>
          );
        })}
      </div>
    </section>
  );
}
