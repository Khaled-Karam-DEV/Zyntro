"use client";

import React from "react";
import Link from "next/link";
import { useApp } from "@/context/AppContext";
import { BrandMark } from "@/components/ui/BrandMark";
import { PaymentLogos } from "@/components/ui/PaymentLogos";

export function Footer() {
  const { locale, t } = useApp();

  return (
    <footer className="mt-16 border-t border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)]">
      <div className="mx-auto grid max-w-7xl grid-cols-1 gap-8 px-4 py-12 sm:grid-cols-2 lg:grid-cols-4 sm:px-6">
        <div>
          <BrandMark label={t.brandName} />
          <p className="mt-3 text-sm font-normal leading-relaxed text-[var(--text-secondary)]">
            {t.footerAbout}
          </p>
        </div>

        <div>
          <h3 className="text-sm font-medium text-[var(--text-primary)]">{t.footerShop}</h3>
          <ul className="mt-3 space-y-2 text-sm font-normal text-[var(--text-secondary)]">
            <li>
              <Link href="/categories?dept=phones" className="hover:text-[var(--text-primary)] transition-colors">
                {t.footerPhones}
              </Link>
            </li>
            <li>
              <Link href="/categories?dept=tvs" className="hover:text-[var(--text-primary)] transition-colors">
                {t.footerTvs}
              </Link>
            </li>
            <li>
              <Link href="/categories?dept=appliances" className="hover:text-[var(--text-primary)] transition-colors">
                {t.footerAppliances}
              </Link>
            </li>
            <li>
              <Link href="/categories?dept=gaming" className="hover:text-[var(--text-primary)] transition-colors">
                {t.footerGaming}
              </Link>
            </li>
          </ul>
        </div>

        <div>
          <h3 className="text-sm font-medium text-[var(--text-primary)]">{t.footerCustomer}</h3>
          <ul className="mt-3 space-y-2 text-sm font-normal text-[var(--text-secondary)]">
            <li>
              <Link href="/login" className="hover:text-[var(--text-primary)] transition-colors">
                {t.loginRegister}
              </Link>
            </li>
            <li>
              <Link href="/account" className="hover:text-[var(--text-primary)] transition-colors">
                {t.myAccount}
              </Link>
            </li>
            <li>
              <Link href="/forgot-password" className="hover:text-[var(--text-primary)] transition-colors">
                {t.resetPassword}
              </Link>
            </li>
            <li>
              <Link href="/#flash-deals" className="hover:text-[var(--text-primary)] transition-colors">
                {t.navDeals}
              </Link>
            </li>
          </ul>
        </div>

        <div>
          <h3 className="text-sm font-medium text-[var(--text-primary)]">{t.footerPayments}</h3>
          <PaymentLogos locale={locale} />
          <div className="mt-5">
            <h4 className="text-xs font-medium text-[var(--text-primary)]">{t.footerLegal}</h4>
            <ul className="mt-2 space-y-1.5 text-xs font-normal text-[var(--text-secondary)]">
              <li>
                <Link href="/privacy" className="hover:text-[var(--text-primary)] transition-colors">
                  {t.privacyPolicy}
                </Link>
              </li>
              <li>
                <Link href="/terms" className="hover:text-[var(--text-primary)] transition-colors">
                  {t.termsOfService}
                </Link>
              </li>
            </ul>
          </div>
        </div>
      </div>

      <div className="border-t border-[var(--border-hairline)] py-4 text-center text-xs font-normal text-[var(--text-muted)]">
        © <span className="font-mono-tabular">2026</span> {t.footerRights}
      </div>
    </footer>
  );
}
