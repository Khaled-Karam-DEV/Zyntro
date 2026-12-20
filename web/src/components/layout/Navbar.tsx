"use client";

import React, { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ShoppingCart,
  User,
  Sun,
  Moon,
  Languages,
  Menu,
  X,
  ChevronDown,
  ChevronRight,
  MapPin,
  Heart,
} from "lucide-react";
import { useApp } from "@/context/AppContext";
import { useDelivery } from "@/context/DeliveryContext";
import { useWishlist } from "@/context/WishlistContext";
import { BrandMark } from "@/components/ui/BrandMark";
import { SearchBar } from "@/components/search/SearchBar";

export function Navbar() {
  const pathname = usePathname();
  const {
    theme,
    toggleTheme,
    locale,
    toggleLocale,
    t,
    cartCount,
    megaMenuNodes,
    user,
  } = useApp();
  const { selectedLabel, openPicker } = useDelivery();
  const { items: wishlistItems } = useWishlist();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [megaMenuOpen, setMegaMenuOpen] = useState(false);

  return (
    <header className="sticky top-0 z-40">
      {/* Clean Top Utility Bar */}
      <div className="bg-[var(--bg-raised)] text-[13px] font-medium text-[var(--text-primary)]">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-2 sm:px-6">
          <div className="hidden md:flex items-center gap-4 min-w-0">
            <button
              type="button"
              onClick={openPicker}
              className="inline-flex items-center gap-1.5 rounded-full bg-[var(--bg-surface)] px-2.5 py-1 text-xs font-medium text-[var(--text-primary)] hover:opacity-85 cursor-pointer transition-opacity shrink-0"
            >
              <MapPin className="h-3.5 w-3.5 text-[var(--accent)]" strokeWidth={1.75} />
              <span className="text-[var(--text-muted)]">{t.deliverToLabel}:</span>
              <span className="max-w-[165px] truncate font-semibold">{selectedLabel}</span>
              <ChevronDown className="h-3 w-3 text-[var(--text-muted)]" strokeWidth={1.75} />
            </button>
            <span className="h-3 w-px bg-[var(--border-strong)]" aria-hidden="true" />
            <span className="truncate">{t.announcementInstallments}</span>
            <span className="hidden lg:inline-block h-3 w-px bg-[var(--border-strong)]" aria-hidden="true" />
            <span className="hidden lg:inline truncate">{t.announcementWarranty}</span>
          </div>
          <div className="flex md:hidden min-w-0 items-center">
            <button
              type="button"
              onClick={openPicker}
              className="inline-flex min-w-0 items-center gap-1 rounded-full bg-[var(--bg-surface)] px-2 py-0.5 text-xs font-medium text-[var(--text-primary)] cursor-pointer"
            >
              <MapPin className="h-3.5 w-3.5 shrink-0 text-[var(--accent)]" strokeWidth={1.75} />
              <span className="truncate font-semibold">{selectedLabel}</span>
              <ChevronDown className="h-3 w-3 shrink-0 text-[var(--text-muted)]" strokeWidth={1.75} />
            </button>
          </div>
          <Link
            href={user ? "/account" : "/login"}
            className="shrink-0 font-semibold text-[var(--accent)] hover:underline transition-colors"
          >
            {user ? `${user.fullName.split(" ")[0]} · ${t.myAccount}` : t.loginRegister}
          </Link>
        </div>
      </div>

      {/* Main Sticky Header */}
      <div className="border-b border-[var(--border-hairline)] bg-[var(--bg-surface)]">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-2 sm:gap-4 px-4 py-3 sm:px-6">
          <BrandMark label={t.brandName} />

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
                  <div className="rounded-[12px] bg-[var(--bg-surface)] p-4 border border-[var(--border-hairline)]">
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
                        <ChevronRight className={`h-3.5 w-3.5 ${locale === "ar" ? "rotate-180" : ""}`} strokeWidth={1.5} />
                      </Link>
                    </div>
                    <div className="grid grid-cols-3 gap-4">
                      {megaMenuNodes.map((dept) => (
                        <div key={dept.id} className="space-y-1.5">
                          <Link
                            href={`/categories?dept=${encodeURIComponent(dept.slug)}`}
                            onClick={() => setMegaMenuOpen(false)}
                            className="flex items-center text-xs font-medium text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
                          >
                            <span className="truncate">{dept.name}</span>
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
          <div className="hidden md:block flex-1 max-w-md">
            <SearchBar />
          </div>

          {/* Action Controls */}
          <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
            <button
              type="button"
              onClick={toggleLocale}
              title={t.ariaSwitchLang}
              aria-label={t.ariaSwitchLang}
              className="inline-flex h-9 items-center gap-1.5 rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 px-2 sm:px-2.5 text-xs font-medium text-[var(--text-primary)] cursor-pointer transition-opacity"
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
              title={t.ariaToggleTheme}
              aria-label={t.ariaToggleTheme}
              className="inline-flex h-9 w-9 items-center justify-center rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 text-[var(--text-primary)] cursor-pointer transition-opacity"
            >
              {theme === "light" ? (
                <Moon className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              ) : (
                <Sun className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              )}
            </button>

            <Link
              href={user ? "/account" : "/login"}
              aria-label={t.ariaAccount}
              className="hidden sm:inline-flex h-9 w-9 items-center justify-center rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 text-[var(--text-primary)] transition-opacity"
            >
              <User className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
            </Link>

            <Link
              href="/wishlist"
              aria-label={t.navWishlist}
              className="hidden sm:inline-flex h-9 items-center gap-1 rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 px-2.5 text-sm font-medium text-[var(--text-primary)] transition-opacity"
            >
              <Heart className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              {wishlistItems.length > 0 && (
                <span className="font-mono-tabular text-xs font-medium text-[var(--text-primary)]">
                  {wishlistItems.length}
                </span>
              )}
            </Link>

            <Link
              href="/cart"
              aria-label={t.ariaCart}
              className="inline-flex h-9 items-center gap-1.5 rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 px-2.5 sm:px-3 text-sm font-medium text-[var(--text-primary)] transition-opacity"
            >
              <ShoppingCart className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              <span className="font-mono-tabular text-xs font-medium text-[var(--text-primary)]">
                {cartCount}
              </span>
            </Link>

            <button
              type="button"
              onClick={() => setMobileOpen((prev) => !prev)}
              aria-label={t.ariaToggleMenu}
              className="inline-flex lg:hidden h-9 w-9 items-center justify-center rounded-[8px] bg-[var(--bg-raised)] hover:opacity-85 text-[var(--text-primary)] cursor-pointer transition-opacity"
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
          <SearchBar onNavigate={() => setMobileOpen(false)} />
        </div>

        {/* Mobile Navigation Drawer */}
        {mobileOpen && (
          <div className="lg:hidden border-t border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 py-3 space-y-1">
            <Link
              href="/"
              onClick={() => setMobileOpen(false)}
              className={`block rounded-[8px] px-3 py-2 text-sm ${
                pathname === "/"
                  ? "bg-[var(--bg-raised)] font-medium text-[var(--text-primary)]"
                  : "font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              {t.navHome}
            </Link>
            <Link
              href="/categories"
              onClick={() => setMobileOpen(false)}
              className={`block rounded-[8px] px-3 py-2 text-sm ${
                pathname.startsWith("/categories")
                  ? "bg-[var(--bg-raised)] font-medium text-[var(--text-primary)]"
                  : "font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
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
