"use client";

import React from "react";
import Link from "next/link";
import { ChevronRight, Phone } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { PaymentLogos } from "@/components/ui/PaymentLogos";

export function Footer() {
  const { locale, toggleLocale, t } = useApp();
  const isAr = locale === "ar";

  const trendingLinks = [
    { href: "/categories?dept=phones", label: t.footerPhones },
    { href: "/categories?dept=smartwatches", label: isAr ? "الساعات الذكية" : "Smartwatches" },
    { href: "/categories?dept=laptops", label: isAr ? "لابتوب وكمبيوتر" : "Laptops & PCs" },
    { href: "/categories?dept=tvs", label: t.footerTvs },
    { href: "/categories?dept=appliances", label: t.footerAppliances },
    { href: "/categories?dept=audio", label: isAr ? "الصوتيات" : "Audio" },
    { href: "/categories?dept=gaming", label: t.footerGaming },
  ];

  const utilityLinks = [
    { href: "/#flash-deals", label: t.navDeals },
    { href: "/account", label: t.myAccount },
    { href: "/login", label: t.loginRegister },
    { href: "/privacy", label: t.privacyPolicy },
    { href: "/terms", label: t.termsOfService },
  ];

  return (
    <footer className="mt-20 bg-[#100400] text-white">
      <div className="mx-auto max-w-[1440px] px-6 py-12 sm:px-10 lg:px-16 lg:py-16 space-y-12 lg:space-y-14">
        {/* Top Row: Trending Categories + Hotline/Store Column */}
        <div className="flex flex-col gap-10 lg:flex-row lg:items-start lg:justify-between">
          <div className="min-w-0 flex-1 space-y-8">
            <div>
              <h3 className="text-sm font-semibold text-white">
                {isAr ? "الأقسام الأكثر طلباً" : "Trending categories"}
              </h3>
              <ul className="mt-4 flex flex-wrap gap-x-8 gap-y-3 text-sm text-[#aca7a5]">
                {trendingLinks.map((item) => (
                  <li key={item.href}>
                    <Link href={item.href} className="hover:text-white transition-colors">
                      {item.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>

            <p className="max-w-xl text-sm leading-relaxed text-[#aca7a5]">
              {t.footerAbout}
            </p>
          </div>

          {/* Right Column: Store Badges + Hotline Pill + Social Icons */}
          <div className="w-full lg:w-[280px] shrink-0 space-y-4">
            <div className="grid grid-cols-2 gap-2.5">
              <div className="flex h-10 items-center justify-center rounded-[8px] border border-white/25 bg-black px-3 text-[11px] font-medium text-white">
                App Store
              </div>
              <div className="flex h-10 items-center justify-center rounded-[8px] border border-white/25 bg-black px-3 text-[11px] font-medium text-white">
                Google Play
              </div>
            </div>

            <a
              href="tel:19966"
              className="flex h-12 w-full items-center justify-between rounded-full border border-white/10 bg-[#ff531c]/10 px-5 text-sm font-medium text-white hover:bg-[#ff531c]/20 transition-colors"
            >
              <span>{isAr ? "اتصل بنا" : "Call us"}</span>
              <span className="inline-flex items-center gap-2 font-mono-tabular" dir="ltr">
                <Phone className="h-4 w-4 text-white" strokeWidth={1.75} />
                <span>19966</span>
              </span>
            </a>

            <div className="flex items-center gap-3 pt-1">
              {[
                { label: "Instagram", text: "IG" },
                { label: "YouTube", text: "YT" },
                { label: "Facebook", text: "FB" },
              ].map((social) => (
                <span
                  key={social.label}
                  aria-label={social.label}
                  className="inline-flex h-10 w-10 items-center justify-center rounded-full border border-white/15 text-xs font-semibold text-white/90"
                >
                  {social.text}
                </span>
              ))}
            </div>
          </div>
        </div>

        {/* Utility Links Row with Orange Chevrons */}
        <div className="flex flex-wrap items-center gap-x-8 gap-y-3 text-sm font-medium text-white">
          {utilityLinks.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className="inline-flex items-center gap-1 hover:text-[#ff531c] transition-colors"
            >
              <span>{item.label}</span>
              <ChevronRight
                className="h-4 w-4 text-[#ff531c] rtl:rotate-180"
                strokeWidth={2}
              />
            </Link>
          ))}
        </div>

        {/* Full-Width Outlined Brand Watermark */}
        <div className="pt-2" dir="ltr">
          <svg
            viewBox="0 0 1200 180"
            className="w-full h-auto select-none"
            aria-hidden="true"
          >
            <text
              x="0"
              y="155"
              fontFamily="var(--font-display), Archivo, sans-serif"
              fontSize="195"
              fontWeight="900"
              letterSpacing="14"
              fill="none"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="2"
            >
              Z
            </text>
            <circle cx="195" cy="112" r="46" fill="#ff531c" />
            <text
              x="275"
              y="155"
              fontFamily="var(--font-display), Archivo, sans-serif"
              fontSize="195"
              fontWeight="900"
              letterSpacing="18"
              fill="none"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="2"
            >
              YNTRO
            </text>
          </svg>
        </div>

        {/* Bottom Bar */}
        <div className="flex flex-col gap-4 border-t border-white/10 pt-6 text-xs text-[#aca7a5] sm:flex-row sm:items-center sm:justify-between">
          <div>
            © <span className="font-mono-tabular">2026</span> {t.footerRights}
          </div>

          <PaymentLogos locale={locale} inverted />

          <button
            type="button"
            onClick={toggleLocale}
            className="inline-flex items-center gap-2 text-xs text-white hover:text-[#ff531c] cursor-pointer transition-colors self-start sm:self-auto"
          >
            <span className={locale === "en" ? "font-semibold text-white" : "text-[#aca7a5]"}>
              English
            </span>
            <span className="text-white/30">|</span>
            <span className={locale === "ar" ? "font-semibold text-white" : "text-[#aca7a5]"}>
              العربية
            </span>
          </button>
        </div>
      </div>
    </footer>
  );
}
