"use client";

import React from "react";
import Link from "next/link";
import { Truck, Percent, ShieldCheck, RotateCcw } from "lucide-react";
import { useApp } from "@/context/AppContext";

export function TrustStrip() {
  const { locale, t } = useApp();
  const isAr = locale === "ar";

  const items = [
    { icon: Truck, title: t.trust1Title, desc: t.trust1Desc },
    { icon: Percent, title: t.trust2Title, desc: t.trust2Desc },
    { icon: ShieldCheck, title: t.trust3Title, desc: t.trust3Desc },
    { icon: RotateCcw, title: t.trust4Title, desc: t.trust4Desc },
  ];

  return (
    <section className="mx-auto max-w-[1440px] px-4 pt-12 sm:px-8 lg:px-12">
      <div className="grid grid-cols-1 overflow-hidden rounded-[24px] bg-[#ff531c] text-white lg:grid-cols-12">
        {/* Left Orange Promo Block */}
        <div className="lg:col-span-7 p-8 sm:p-10 lg:p-12 space-y-5 flex flex-col justify-center">
          <div className="inline-flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-white/95">
            <ShieldCheck className="h-5 w-5" strokeWidth={2.25} />
            <span>{isAr ? "زينترو كير" : "ZYNTRO CARE"}</span>
          </div>

          <h2 className="font-display text-2xl sm:text-3xl font-extrabold uppercase leading-tight text-white">
            {isAr ? "حماية وضمان لأجهزتك" : "DEVICE PROTECTION & CARE"}
          </h2>

          <ul className="space-y-2 text-sm sm:text-[15px] text-white/95">
            {items.map((item) => (
              <li key={item.title} className="flex items-center gap-2.5">
                <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-white" aria-hidden="true" />
                <span>{item.title}</span>
              </li>
            ))}
          </ul>

          <div className="pt-2">
            <Link
              href="/categories"
              className="inline-flex h-11 items-center justify-center rounded-full bg-white px-7 text-sm font-semibold text-[#100400] hover:bg-[#f5f2f0] transition-colors"
            >
              {isAr ? "تسوّق الآن" : "Explore Protection"}
            </Link>
          </div>
        </div>

        {/* Right Value Tiles Grid */}
        <div className="lg:col-span-5 grid grid-cols-2 gap-4 bg-[#100400]/15 p-6 sm:p-8 lg:p-10 items-center">
          {items.map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.title}
                className="flex h-full flex-col justify-between gap-3 rounded-[16px] bg-white/15 p-4 backdrop-blur-sm"
              >
                <Icon className="h-6 w-6 text-white" strokeWidth={1.75} />
                <div className="space-y-1">
                  <h3 className="text-sm font-semibold leading-snug text-white">
                    {item.title}
                  </h3>
                  <p className="text-xs leading-relaxed text-white/85">
                    {item.desc}
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
}
