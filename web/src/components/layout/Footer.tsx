"use client";

import React from "react";
import Link from "next/link";
import { ChevronRight, Code2, Download, ExternalLink, Smartphone } from "lucide-react";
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

          {/* Right Column: Mobile Demo Links + Source Repo + Links */}
          <div className="w-full lg:w-[280px] shrink-0 space-y-4">
            <div className="grid grid-cols-2 gap-2.5">
              <a
                href="/mobile-demo/index.html"
                className="flex h-10 items-center justify-center gap-1.5 rounded-[8px] border border-white/25 bg-black px-2.5 text-[11px] font-medium text-white hover:border-white/50 hover:bg-white/10 transition-colors"
              >
                <Smartphone className="h-3.5 w-3.5 shrink-0" strokeWidth={1.75} />
                <span>{isAr ? "تطبيق الويب" : "Flutter Demo"}</span>
              </a>
              <a
                href="https://github.com/Khaled-Karam-DEV/Zyntro/releases"
                target="_blank"
                rel="noopener noreferrer"
                className="flex h-10 items-center justify-center gap-1.5 rounded-[8px] border border-white/25 bg-black px-2.5 text-[11px] font-medium text-white hover:border-white/50 hover:bg-white/10 transition-colors"
              >
                <Download className="h-3.5 w-3.5 shrink-0" strokeWidth={1.75} />
                <span>{isAr ? "نسخة Android" : "Android APK"}</span>
              </a>
            </div>

            <a
              href="https://github.com/Khaled-Karam-DEV/Zyntro"
              target="_blank"
              rel="noopener noreferrer"
              className="flex h-12 w-full items-center justify-between rounded-full border border-white/20 bg-white/5 px-5 text-sm font-medium text-white hover:bg-white/10 transition-colors"
            >
              <span>{isAr ? "كود المشروع على GitHub" : "View source on GitHub"}</span>
              <Code2 className="h-4 w-4 text-white/80" strokeWidth={1.75} />
            </a>

            <div className="flex w-full items-center justify-start gap-4 pt-1 text-xs text-[#aca7a5]">
              <a
                href="https://github.com/Khaled-Karam-DEV"
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 hover:text-white transition-colors"
              >
                <span>GitHub</span>
                <ExternalLink className="h-3 w-3" strokeWidth={1.75} />
              </a>
              <span className="text-white/20">|</span>
              <a
                href="mailto:demo@zyntro.app"
                className="inline-flex items-center gap-1.5 hover:text-white transition-colors"
              >
                <span>demo@zyntro.app</span>
              </a>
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

        {/* Brand Hero Logo */}
        <div className="pt-4 pb-2 flex justify-center sm:justify-start">
          <img
            src="/images/brand/zyntro-logo-dark.png"
            alt={t.brandName}
            className="w-full max-w-[460px] sm:max-w-[540px] h-auto object-contain opacity-95 select-none"
          />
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
