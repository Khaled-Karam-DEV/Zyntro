"use client";

import React from "react";
import { Truck, Percent, ShieldCheck, RotateCcw } from "lucide-react";
import { useApp } from "@/context/AppContext";

export function TrustStrip() {
  const { t } = useApp();

  const items = [
    { icon: Truck, title: t.trust1Title, desc: t.trust1Desc },
    { icon: Percent, title: t.trust2Title, desc: t.trust2Desc },
    { icon: ShieldCheck, title: t.trust3Title, desc: t.trust3Desc },
    { icon: RotateCcw, title: t.trust4Title, desc: t.trust4Desc },
  ];

  return (
    <section className="mx-auto max-w-7xl px-4 pt-8 sm:px-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <div
              key={item.title}
              className="flex flex-col justify-center gap-3 rounded-[4px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-6 sm:p-7 min-h-[180px] sm:min-h-[200px] shadow-none"
            >
              <Icon
                className="h-7 w-7 shrink-0 text-[var(--accent)]"
                strokeWidth={1.6}
              />
              <div className="min-w-0 space-y-1">
                <h3 className="text-[15px] font-semibold leading-snug tracking-[-0.01em] text-[var(--text-primary)]">
                  {item.title}
                </h3>
                <p className="text-[13px] font-normal leading-relaxed text-[var(--text-secondary)]">
                  {item.desc}
                </p>
              </div>
            </div>
          );
        })}
      </div>
    </section>
  );
}
