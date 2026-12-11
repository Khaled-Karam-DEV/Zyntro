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
      <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2 lg:grid-cols-4">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <div key={item.title} className="unslop-card flex items-start gap-3 p-4">
              <Icon
                className="mt-0.5 h-4 w-4 shrink-0 text-[var(--text-muted)]"
                strokeWidth={1.5}
              />
              <div className="min-w-0">
                <h3 className="text-sm font-medium text-[var(--text-primary)] truncate">
                  {item.title}
                </h3>
                <p className="mt-0.5 text-xs font-normal text-[var(--text-secondary)] truncate">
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
