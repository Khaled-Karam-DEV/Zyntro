"use client";

import React, { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ShoppingCart,
  User,
  Sun,
  Moon,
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
      {/* Row 1 — Sticky Frosted Top Bar */}
      <div className="bg-[var(--bg-surface)]/80 backdrop-blur-[20px]">
        <div className="mx-auto flex max-w-[1440px] items-center justify-between gap-4 px-4 py-4 sm:px-8 lg:px-10">
          {/* Left: Wordmark + Divider + Location Trigger */}
          <div className="flex items-center gap-4 shrink-0 min-w-0">
            <BrandMark label={t.brandName} />
            <span
              className="hidden sm:block h-6 w-px bg-[var(--text-primary)]/80"
              aria-hidden="true"
            />
            <button
              type="button"
              onClick={openPicker}
              className="hidden sm:inline-flex items-center gap-1.5 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer transition-colors min-w-0"
            >
              <MapPin className="h-5 w-5 shrink-0 text-[var(--text-primary)]" strokeWidth={1.6} />
              <span className="max-w-[140px] truncate">{selectedLabel}</span>
            </button>
          </div>

          {/* Center: Signature Pill Search Bar */}
          <div className="hidden md:block flex-1 max-w-2xl px-2">
            <SearchBar />
          </div>

          {/* Right: Clean Unboxed Action Icons */}
          <div className="flex items-center gap-1 sm:gap-2 shrink-0">
            <button
              type="button"
              onClick={toggleLocale}
              title={t.ariaSwitchLang}
              aria-label={t.ariaSwitchLang}
              className="inline-flex h-9 items-center px-2 text-sm font-medium text-[var(--text-primary)] hover:text-[var(--accent)] cursor-pointer transition-colors"
            >
              <span>{locale === "en" ? "عربي" : "EN"}</span>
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
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-raised)] cursor-pointer transition-colors"
            >
              {theme === "light" ? (
                <Moon className="h-[18px] w-[18px]" strokeWidth={1.6} />
              ) : (
                <Sun className="h-[18px] w-[18px]" strokeWidth={1.6} />
              )}
            </button>

            <Link
              href={user ? "/account" : "/login"}
              aria-label={t.ariaAccount}
              title={user ? user.fullName : t.loginRegister}
              className="hidden sm:inline-flex h-9 w-9 items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-raised)] transition-colors"
            >
              <User className="h-5 w-5" strokeWidth={1.6} />
            </Link>

            <Link
              href="/wishlist"
              aria-label={t.navWishlist}
              className="relative hidden sm:inline-flex h-9 w-9 items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-raised)] transition-colors"
            >
              <Heart className="h-5 w-5" strokeWidth={1.6} />
              {wishlistItems.length > 0 && (
                <span className="font-mono-tabular absolute -top-0.5 -end-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-[var(--accent)] px-1 text-[10px] font-bold text-white">
                  {wishlistItems.length}
                </span>
              )}
            </Link>

            <Link
              href="/cart"
              aria-label={t.ariaCart}
              className="relative inline-flex h-9 items-center justify-center gap-1 rounded-full px-2 text-[var(--text-primary)] hover:bg-[var(--bg-raised)] transition-colors"
            >
              <ShoppingCart className="h-5 w-5" strokeWidth={1.6} />
              <span
                className={`font-mono-tabular flex h-5 min-w-5 items-center justify-center rounded-full px-1 text-[11px] font-bold ${
                  cartCount > 0
                    ? "bg-[var(--accent)] text-white"
                    : "bg-[var(--bg-raised)] text-[var(--text-secondary)]"
                }`}
              >
                {cartCount}
              </span>
            </Link>

            <button
              type="button"
              onClick={() => setMobileOpen((prev) => !prev)}
              aria-label={t.ariaToggleMenu}
              className="inline-flex lg:hidden h-9 w-9 items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-raised)] cursor-pointer transition-colors"
            >
              {mobileOpen ? (
                <X className="h-5 w-5" strokeWidth={1.6} />
              ) : (
                <Menu className="h-5 w-5" strokeWidth={1.6} />
              )}
            </button>
          </div>
        </div>

        {/* Mobile Search + Location Strip */}
        <div className="md:hidden px-4 pb-3 space-y-2">
          <SearchBar onNavigate={() => setMobileOpen(false)} />
          <button
            type="button"
            onClick={openPicker}
            className="sm:hidden inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)] cursor-pointer"
          >
            <MapPin className="h-3.5 w-3.5 text-[var(--accent)]" strokeWidth={1.75} />
            <span>{t.deliverToLabel}:</span>
            <span className="truncate font-semibold text-[var(--text-primary)]">{selectedLabel}</span>
            <ChevronDown className="h-3 w-3 text-[var(--text-muted)]" />
          </button>
        </div>
      </div>

      {/* Row 2 — Secondary Centered Category Nav Bar (Desktop) */}
      <div className="hidden lg:block border-b border-[var(--border-hairline)] bg-[var(--bg-surface)]">
        <nav className="mx-auto flex max-w-[1440px] items-center justify-center gap-8 xl:gap-10 px-10 pb-3.5 pt-0.5 text-sm font-medium text-[var(--text-secondary)]">
          <div
            className="relative"
            onMouseEnter={() => setMegaMenuOpen(true)}
            onMouseLeave={() => setMegaMenuOpen(false)}
          >
            <Link
              href="/categories"
              className="inline-flex items-center gap-1 py-1 text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors whitespace-nowrap"
            >
              <span>{t.allDepartments}</span>
              <ChevronDown className="h-4 w-4" strokeWidth={1.6} />
            </Link>

            {megaMenuOpen && megaMenuNodes.length > 0 && (
              <div className="absolute start-0 top-full z-50 w-[680px] max-w-[90vw] pt-2">
                <div className="rounded-[16px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-md)]">
                  <div className="mb-4 flex items-center justify-between border-b border-[var(--border-hairline)] pb-3">
                    <span className="text-xs font-semibold text-[var(--text-primary)]">
                      {t.allDepartments}
                    </span>
                    <Link
                      href="/categories"
                      onClick={() => setMegaMenuOpen(false)}
                      className="inline-flex items-center gap-1 text-xs font-semibold text-[var(--accent)] hover:underline"
                    >
                      <span>{t.browseDepartments}</span>
                      <ChevronRight
                        className={`h-3.5 w-3.5 ${locale === "ar" ? "rotate-180" : ""}`}
                        strokeWidth={1.75}
                      />
                    </Link>
                  </div>
                  <div className="grid grid-cols-3 gap-5">
                    {megaMenuNodes.map((dept) => (
                      <div key={dept.id} className="space-y-1.5">
                        <Link
                          href={`/categories?dept=${encodeURIComponent(dept.slug)}`}
                          onClick={() => setMegaMenuOpen(false)}
                          className="flex items-center text-xs font-semibold text-[var(--text-primary)] hover:text-[var(--accent)] transition-colors"
                        >
                          <span className="truncate">{dept.name}</span>
                        </Link>
                        {dept.children.length > 0 && (
                          <ul className="space-y-1">
                            {dept.children.slice(0, 4).map((sub) => (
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

          {megaMenuNodes.length > 0 ? (
            megaMenuNodes.slice(0, 6).map((dept) => (
              <Link
                key={dept.id}
                href={`/categories?dept=${encodeURIComponent(dept.slug)}`}
                className="whitespace-nowrap hover:text-[var(--text-primary)] transition-colors"
              >
                {dept.name}
              </Link>
            ))
          ) : (
            <>
              <Link href="/#flash-deals" className="whitespace-nowrap hover:text-[var(--text-primary)] transition-colors">
                {t.navDeals}
              </Link>
              <Link href="/#trending" className="whitespace-nowrap hover:text-[var(--text-primary)] transition-colors">
                {t.navInstallments}
              </Link>
            </>
          )}
        </nav>
      </div>

      {/* Mobile Navigation Drawer */}
      {mobileOpen && (
        <div className="lg:hidden border-b border-[var(--border-hairline)] bg-[var(--bg-surface)] px-4 py-3 space-y-1 shadow-[var(--shadow-md)]">
          <Link
            href="/"
            onClick={() => setMobileOpen(false)}
            className={`block rounded-full px-4 py-2 text-sm ${
              pathname === "/"
                ? "bg-[var(--bg-raised)] font-semibold text-[var(--text-primary)]"
                : "font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            }`}
          >
            {t.navHome}
          </Link>
          <Link
            href="/categories"
            onClick={() => setMobileOpen(false)}
            className={`block rounded-full px-4 py-2 text-sm ${
              pathname.startsWith("/categories")
                ? "bg-[var(--bg-raised)] font-semibold text-[var(--text-primary)]"
                : "font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            }`}
          >
            {t.allDepartments}
          </Link>
          <Link
            href="/wishlist"
            onClick={() => setMobileOpen(false)}
            className="block rounded-full px-4 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
          >
            {t.navWishlist}
          </Link>
          <Link
            href="/#flash-deals"
            onClick={() => setMobileOpen(false)}
            className="block rounded-full px-4 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
          >
            {t.navDeals}
          </Link>
          <Link
            href="/#trending"
            onClick={() => setMobileOpen(false)}
            className="block rounded-full px-4 py-2 text-sm font-normal text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
          >
            {t.navInstallments}
          </Link>
          <Link
            href={user ? "/account" : "/login"}
            onClick={() => setMobileOpen(false)}
            className="block rounded-full px-4 py-2 text-sm font-medium text-[var(--accent)] hover:opacity-85"
          >
            {user ? t.myAccount : t.loginRegister}
          </Link>
        </div>
      )}
    </header>
  );
}
