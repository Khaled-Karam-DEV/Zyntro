"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import {
  Search,
  ShoppingCart,
  User,
  Sun,
  Moon,
  Languages,
  Menu,
  X,
  ChevronDown,
  ChevronRight,
} from "lucide-react";
import { useApp } from "@/context/AppContext";
import { MegaMenuNode, zyntroApi } from "@/lib/api";
import { categories } from "@/data/catalog";

export function Navbar() {
  const {
    theme,
    toggleTheme,
    locale,
    toggleLocale,
    t,
    cartCount,
    searchQuery,
    setSearchQuery,
    user,
  } = useApp();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [megaMenuOpen, setMegaMenuOpen] = useState(false);
  const [megaMenuNodes, setMegaMenuNodes] = useState<MegaMenuNode[]>([]);

  useEffect(() => {
    let active = true;
    const fallbackNodes: MegaMenuNode[] = categories.map((cat) => ({
      id: cat.id,
      slug: cat.id,
      name: locale === "ar" ? cat.nameAr : cat.nameEn,
      iconKey: cat.kind,
      itemCount: cat.count,
      children: cat.subcategories.map((sub) => ({
        id: sub.slug,
        slug: sub.slug,
        name: locale === "ar" ? sub.nameAr : sub.nameEn,
        iconKey: cat.kind,
        itemCount: Math.max(12, Math.floor(cat.count / 3)),
        children: [],
      })),
    }));

    zyntroApi
      .getMegaMenu(locale)
      .then((res) => {
        if (!active) return;
        if (res.data && res.data.length > 0) {
          setMegaMenuNodes(res.data);
        } else {
          setMegaMenuNodes(fallbackNodes);
        }
      })
      .catch(() => {
        if (active) {
          setMegaMenuNodes(fallbackNodes);
        }
      });

    return () => {
      active = false;
    };
  }, [locale]);

  return (
    <header className="sticky top-0 z-40">
      {/* Quiet Top Utility Bar */}
      <div className="border-b border-[var(--border-hairline)] bg-[var(--bg-raised)] text-xs font-normal text-[var(--text-secondary)]">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 px-4 py-2 sm:px-6">
          <div className="hidden md:flex items-center gap-6">
            <span>{t.announcementShipping}</span>
            <span>{t.announcementInstallments}</span>
            <span>{t.announcementWarranty}</span>
          </div>
          <div className="flex md:hidden min-w-0 items-center truncate">
            <span className="truncate">{t.announcementInstallments}</span>
          </div>
          <Link
            href={user ? "/account" : "/login"}
            className="shrink-0 font-medium text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
          >
            {user ? `${user.fullName.split(" ")[0]} · ${t.myAccount}` : t.loginRegister}
          </Link>
        </div>
      </div>

      {/* Main Sticky Header */}
      <div className="border-b border-[var(--border-hairline)] bg-[var(--bg-surface)]/95 backdrop-blur-md">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-2 sm:gap-4 px-4 py-3 sm:px-6">
          {/* Flat Solid-Color Mark + Wordmark */}
          <Link href="/" className="flex items-center gap-2.5 shrink-0">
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
          </Link>

          {/* Desktop Nav Links */}
          <nav className="hidden lg:flex items-center gap-6 text-sm font-medium">
            <Link
              href="/"
              className="text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
            >
              {t.navHome}
            </Link>
            <div
              className="relative"
              onMouseEnter={() => setMegaMenuOpen(true)}
              onMouseLeave={() => setMegaMenuOpen(false)}
            >
              <Link
                href="/categories"
                className="inline-flex items-center gap-1 py-2 text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
              >
                <span>{t.navShop}</span>
                <ChevronDown className="h-3.5 w-3.5" strokeWidth={1.5} />
              </Link>

              {megaMenuOpen && megaMenuNodes.length > 0 && (
                <div className="absolute start-0 top-full z-50 w-[640px] max-w-[90vw] pt-2">
                  <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 shadow-lg">
                    <div className="mb-3 flex items-center justify-between border-b border-[var(--border-hairline)] pb-2.5">
                      <span className="text-xs font-medium text-[var(--text-secondary)]">
                        {t.allDepartments}
                      </span>
                      <Link
                        href="/categories"
                        onClick={() => setMegaMenuOpen(false)}
                        className="inline-flex items-center gap-1 text-xs font-medium text-[var(--accent)] hover:underline"
                      >
                        <span>{t.browseDepartments}</span>
                        <ChevronRight className="h-3.5 w-3.5" strokeWidth={1.5} />
                      </Link>
                    </div>
                    <div className="grid grid-cols-3 gap-4">
                      {megaMenuNodes.map((dept) => (
                        <div key={dept.id} className="space-y-1.5">
                          <Link
                            href={`/categories?dept=${encodeURIComponent(dept.slug)}`}
                            onClick={() => setMegaMenuOpen(false)}
                            className="flex items-center justify-between text-xs font-medium text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
                          >
                            <span className="truncate">{dept.name}</span>
                            <span className="font-mono-tabular text-[11px] font-normal text-[var(--text-muted)]">
                              {dept.itemCount}
                            </span>
                          </Link>
                          {dept.children.length > 0 && (
                            <ul className="space-y-1">
                              {dept.children.slice(0, 3).map((sub) => (
                                <li key={sub.id}>
                                  <Link
                                    href={`/categories?dept=${encodeURIComponent(sub.slug)}`}
                                    onClick={() => setMegaMenuOpen(false)}
                                    className="block truncate text-xs font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
                                  >
                                    {sub.name}
                                  </Link>
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              )}
            </div>
            <Link
              href="/#flash-deals"
              className="text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
            >
              {t.navDeals}
            </Link>
            <Link
              href="/#trending"
              className="text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
            >
              {t.navInstallments}
            </Link>
          </nav>

          {/* Compact Search Bar (Desktop & Tablet) */}
          <div className="hidden md:flex flex-1 max-w-sm relative">
            <Search
              className="pointer-events-none absolute start-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[var(--text-muted)]"
              strokeWidth={1.5}
            />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t.searchPlaceholder}
              className="h-9 w-full rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] ps-9 pe-3 text-sm font-normal text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--border-strong)] transition-colors"
            />
          </div>

          {/* Action Controls */}
          <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
            <button
              type="button"
              onClick={toggleLocale}
              title="Switch language (EN / AR)"
              aria-label="Switch language"
              className="inline-flex h-9 items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-2 sm:px-2.5 text-xs font-medium text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              <Languages className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
              <span>{locale === "en" ? "AR" : "EN"}</span>
            </button>

            <button
              type="button"
              onClick={(e) => {
                const rect = e.currentTarget.getBoundingClientRect();
                toggleTheme({
                  x: rect.left + rect.width / 2,
                  y: rect.top + rect.height / 2,
                });
              }}
              title="Toggle light or dark mode"
              aria-label="Toggle light or dark mode"
              className="inline-flex h-9 w-9 items-center justify-center rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              {theme === "light" ? (
                <Moon className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              ) : (
                <Sun className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              )}
            </button>

            <Link
              href={user ? "/account" : "/login"}
              aria-label="Account"
              className="hidden sm:inline-flex h-9 w-9 items-center justify-center rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)] transition-colors"
            >
              <User className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
            </Link>

            <Link
              href="/#trending"
              aria-label="Shopping cart"
              className="inline-flex h-9 items-center gap-1.5 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] px-2.5 sm:px-3 text-sm font-medium text-[var(--text-primary)] hover:border-[var(--border-strong)] transition-colors"
            >
              <ShoppingCart className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              <span className="font-mono-tabular text-xs font-medium text-[var(--text-primary)]">
                {cartCount}
              </span>
            </Link>

            <button
              type="button"
              onClick={() => setMobileOpen((prev) => !prev)}
              aria-label="Toggle menu"
              className="inline-flex lg:hidden h-9 w-9 items-center justify-center rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] text-[var(--text-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              {mobileOpen ? (
                <X className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              ) : (
                <Menu className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              )}
            </button>
          </div>
        </div>

        {/* Mobile Search */}
        <div className="md:hidden px-4 pb-3">
          <div className="relative">
            <Search
              className="pointer-events-none absolute start-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[var(--text-muted)]"
              strokeWidth={1.5}
            />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t.searchPlaceholder}
              className="h-9 w-full rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] ps-9 pe-3 text-sm font-normal text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--border-strong)] transition-colors"
            />
          </div>
        </div>

        {/* Mobile Navigation Drawer */}
        {mobileOpen && (
          <div className="lg:hidden border-t border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 py-3 space-y-1">
            <Link
              href="/"
              onClick={() => setMobileOpen(false)}
              className="block rounded-[8px] bg-[var(--bg-raised)] px-3 py-2 text-sm font-medium text-[var(--text-primary)]"
            >
              {t.navHome}
            </Link>
            <Link
              href="/categories"
              onClick={() => setMobileOpen(false)}
              className="block rounded-[8px] px-3 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              {t.navShop}
            </Link>
            <Link
              href="/#flash-deals"
              onClick={() => setMobileOpen(false)}
              className="block rounded-[8px] px-3 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              {t.navDeals}
            </Link>
            <Link
              href="/#trending"
              onClick={() => setMobileOpen(false)}
              className="block rounded-[8px] px-3 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              {t.navInstallments}
            </Link>
            <Link
              href={user ? "/account" : "/login"}
              onClick={() => setMobileOpen(false)}
              className="block rounded-[8px] px-3 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              {user ? t.myAccount : t.loginRegister}
            </Link>
          </div>
        )}
      </div>
    </header>
  );
}
