"use client";

import React, { useEffect, useState } from "react";
import { Clock } from "lucide-react";
import { flashDeals } from "@/data/catalog";
import { useApp } from "@/context/AppContext";
import { ProductCard } from "@/components/home/ProductCard";

export function FlashDealsSection() {
  const { t } = useApp();
  const [secondsLeft, setSecondsLeft] = useState(5 * 3600 + 42 * 60 + 18);

  useEffect(() => {
    const timer = setInterval(() => {
      setSecondsLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  const hours = String(Math.floor(secondsLeft / 3600)).padStart(2, "0");
  const mins = String(Math.floor((secondsLeft % 3600) / 60)).padStart(2, "0");
  const secs = String(secondsLeft % 60).padStart(2, "0");

  return (
    <section id="flash-deals" className="mx-auto max-w-7xl px-4 pt-14 sm:px-6">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-[var(--border-hairline)] pb-4">
        <div>
          <h2 className="text-xl font-medium tracking-[-0.02em] text-[var(--text-primary)] sm:text-2xl">
            {t.flashTitle}
          </h2>
          <p className="mt-1 text-sm font-normal text-[var(--text-secondary)]">
            {t.flashSubtitle}
          </p>
        </div>

        <div className="flex items-center gap-2 text-xs font-normal">
          <Clock className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
          <span className="text-[var(--text-secondary)]">{t.endsIn}</span>
          <div
            dir="ltr"
            className="flex items-center gap-1 font-mono-tabular text-xs font-medium text-[var(--text-primary)]"
          >
            {[hours, mins, secs].map((unit, idx) => (
              <React.Fragment key={idx}>
                <span className="rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] px-2 py-1">
                  {unit}
                </span>
                {idx < 2 && <span className="text-[var(--text-muted)]">:</span>}
              </React.Fragment>
            ))}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {flashDeals.map((product) => (
          <ProductCard key={product.id} product={product} />
        ))}
      </div>
    </section>
  );
}
