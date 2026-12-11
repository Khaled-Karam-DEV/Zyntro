"use client";

import React from "react";
import Link from "next/link";
import { useApp } from "@/context/AppContext";

export function Footer() {
  const { t } = useApp();

  return (
    <footer className="mt-16 border-t border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)]">
      <div className="mx-auto grid max-w-7xl grid-cols-1 gap-8 px-4 py-12 sm:grid-cols-2 lg:grid-cols-4 sm:px-6">
        <div>
          <div className="flex items-center gap-2.5">
            <span
              aria-hidden="true"
              className="flex h-8 w-8 items-center justify-center rounded-[8px] bg-[#1d4ed8] text-white dark:bg-[#eef0f5] dark:text-[#0f1116]"
            >
              <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                <path
                  d="M2.5 3H11.5L4.5 11H11.5"
                  stroke="currentColor"
                  strokeWidth="1.75"
                  strokeLinecap="square"
                  strokeLinejoin="miter"
                />
              </svg>
            </span>
            <span className="text-base font-semibold tracking-[-0.02em] text-[var(--text-primary)]">
              {t.brandName}
            </span>
          </div>
          <p className="mt-3 text-sm font-normal leading-relaxed text-[var(--text-secondary)]">
            {t.footerAbout}
          </p>
        </div>

        <div>
          <h3 className="text-sm font-medium text-[var(--text-primary)]">{t.footerShop}</h3>
          <ul className="mt-3 space-y-2 text-sm font-normal text-[var(--text-secondary)]">
            <li>
              <Link href="/#categories" className="hover:text-[var(--text-primary)] transition-colors">
                Smartphones and tablets
              </Link>
            </li>
            <li>
              <Link href="/#categories" className="hover:text-[var(--text-primary)] transition-colors">
                4K OLED TVs
              </Link>
            </li>
            <li>
              <Link href="/#categories" className="hover:text-[var(--text-primary)] transition-colors">
                Home appliances
              </Link>
            </li>
            <li>
              <Link href="/#categories" className="hover:text-[var(--text-primary)] transition-colors">
                Gaming hardware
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
                Reset password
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
          <div className="mt-3 flex flex-wrap gap-2">
            {["Visa", "Mastercard", "Meeza", "ValU 0%", "COD"].map((method) => (
              <span
                key={method}
                className="rounded-[6px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] px-2.5 py-1 text-xs font-normal text-[var(--text-secondary)]"
              >
                {method}
              </span>
            ))}
          </div>
        </div>
      </div>

      <div className="border-t border-[var(--border-hairline)] py-4 text-center text-xs font-normal text-[var(--text-muted)]">
        © <span className="font-mono-tabular">2026</span> {t.footerRights}
      </div>
    </footer>
  );
}
