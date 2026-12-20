"use client";

import React, { useMemo, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ArrowLeft,
  ClipboardList,
  CreditCard,
  Globe,
  LayoutDashboard,
  Layers,
  Menu,
  Moon,
  PackageCheck,
  ShoppingBag,
  Sparkles,
  Sun,
  Tag,
  Users,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/Button";
import { BrandMark } from "@/components/ui/BrandMark";
import { useApp } from "@/context/AppContext";
import { Dictionary } from "@/lib/i18n";
import { AdminStatusPill, translateRole } from "@/components/admin/AdminStatusBadge";

interface NavItem {
  href: string;
  labelKey: keyof Dictionary;
  icon: React.ComponentType<{ className?: string }>;
  roles: string[];
  exact?: boolean;
}

const NAV_ITEMS: NavItem[] = [
  { href: "/admin", labelKey: "adminNavOverview", icon: LayoutDashboard, roles: ["SUPER_ADMIN"], exact: true },
  { href: "/admin/orders", labelKey: "adminNavOrders", icon: ShoppingBag, roles: ["SUPER_ADMIN", "SUPPORT"] },
  { href: "/admin/catalog", labelKey: "adminNavCatalog", icon: Layers, roles: ["SUPER_ADMIN", "CATALOG_MANAGER", "SUPPORT"] },
  { href: "/admin/storefront", labelKey: "adminNavStorefront", icon: Sparkles, roles: ["SUPER_ADMIN", "CATALOG_MANAGER"] },
  { href: "/admin/coupons", labelKey: "adminNavCoupons", icon: Tag, roles: ["SUPER_ADMIN", "CATALOG_MANAGER"] },
  { href: "/admin/inventory", labelKey: "adminNavInventory", icon: PackageCheck, roles: ["SUPER_ADMIN", "CATALOG_MANAGER"] },
  { href: "/admin/installments", labelKey: "adminNavInstallments", icon: CreditCard, roles: ["SUPER_ADMIN"] },
  { href: "/admin/users", labelKey: "adminNavUsers", icon: Users, roles: ["SUPER_ADMIN"] },
  { href: "/admin/audit-logs", labelKey: "adminNavAuditLogs", icon: ClipboardList, roles: ["SUPER_ADMIN"] },
];

const STAFF_ROLES = new Set(["SUPER_ADMIN", "CATALOG_MANAGER", "SUPPORT"]);

function isRouteActive(pathname: string, item: NavItem): boolean {
  if (item.exact) return pathname === item.href;
  return pathname === item.href || pathname.startsWith(`${item.href}/`);
}

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const { user, authReady, locale, toggleLocale, theme, toggleTheme, t } = useApp();
  const [drawerOpen, setDrawerOpen] = useState(false);

  const role = user?.role ?? "";
  const isStaff = STAFF_ROLES.has(role);

  const allowedNavItems = useMemo(
    () => NAV_ITEMS.filter((item) => item.roles.includes(role)),
    [role]
  );

  const matchedNavItem = useMemo(
    () => NAV_ITEMS.find((item) => isRouteActive(pathname, item)),
    [pathname]
  );

  const routeAllowed = useMemo(() => {
    if (!isStaff) return false;
    if (!matchedNavItem) return true;
    return matchedNavItem.roles.includes(role);
  }, [isStaff, matchedNavItem, role]);

  const fallbackHref = allowedNavItems[0]?.href ?? "/account";

  const sidebarContent = (
    <div className="flex h-full flex-col gap-4 p-4">
      <div className="flex items-center justify-between gap-2 px-1">
        <div className="min-w-0" onClick={() => setDrawerOpen(false)}>
          <BrandMark label={t.adminPortalTitle} href="/admin" />
        </div>
        <button
          type="button"
          onClick={() => setDrawerOpen(false)}
          aria-label={t.adminCloseMenu}
          className="rounded-[8px] p-1.5 text-[var(--text-muted)] hover:bg-[var(--bg-raised)] lg:hidden cursor-pointer"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      <nav className="flex-1 space-y-1 overflow-y-auto" aria-label={t.adminPortalTitle}>
        {allowedNavItems.map((item) => {
          const active = isRouteActive(pathname, item);
          const Icon = item.icon;
          return (
            <Link
              key={item.href}
              href={item.href}
              onClick={() => setDrawerOpen(false)}
              className={`flex items-center gap-2.5 rounded-[10px] px-3 py-2 text-xs font-medium transition-colors ${
                active
                  ? "bg-[var(--accent)] text-[var(--accent-ink)]"
                  : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" />
              <span className="truncate">{t[item.labelKey]}</span>
            </Link>
          );
        })}
      </nav>

      <div className="space-y-2 pt-3 border-t border-[var(--border-hairline)]">
        <Link
          href="/"
          className="flex items-center gap-2 rounded-[10px] bg-[var(--bg-raised)] px-3 py-2 text-xs font-medium text-[var(--text-primary)] hover:opacity-85 transition-opacity"
        >
          <ArrowLeft className="h-3.5 w-3.5 rtl:rotate-180" />
          <span>{t.adminBackToStore}</span>
        </Link>
      </div>
    </div>
  );

  if (!authReady) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[var(--bg-canvas)] p-6">
        <div className="w-full max-w-md rounded-[16px] bg-[var(--bg-surface)] p-8 text-center text-sm text-[var(--text-muted)]">
          {t.adminCheckingSession}
        </div>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[var(--bg-canvas)] p-6">
        <div className="w-full max-w-md rounded-[16px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
          <div className="mx-auto flex justify-center">
            <BrandMark label={t.brandName} href="/" />
          </div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminSignInRequiredTitle}</h1>
          <p className="text-sm text-[var(--text-secondary)]">{t.adminSignInRequiredBody}</p>
          <div className="flex flex-col sm:flex-row justify-center gap-2.5 pt-2">
            <Link href="/login">
              <Button size="md">{t.loginRegister}</Button>
            </Link>
            <Link href="/">
              <Button size="md" variant="secondary">{t.adminBackToStore}</Button>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  if (!isStaff) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[var(--bg-canvas)] p-6">
        <div className="w-full max-w-md rounded-[16px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminAccessRestrictedTitle}</h1>
          <p className="text-sm text-[var(--text-secondary)]">{t.adminAccessRestrictedBody}</p>
          <div className="flex justify-center gap-2.5 pt-2">
            <Link href="/account">
              <Button size="md">{t.myAccount}</Button>
            </Link>
            <Link href="/">
              <Button size="md" variant="secondary">{t.adminBackToStore}</Button>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex lg:w-64 lg:shrink-0 lg:flex-col sticky top-0 h-screen bg-[var(--bg-surface)] border-e border-[var(--border-hairline)]">
        {sidebarContent}
      </aside>

      {/* Mobile Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <button
            type="button"
            aria-label={t.adminCloseMenu}
            onClick={() => setDrawerOpen(false)}
            className="fixed inset-0 bg-black/40 cursor-pointer"
          />
          <aside className="relative z-10 flex w-64 max-w-[82vw] flex-col bg-[var(--bg-surface)] h-full">
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main Column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-3 bg-[var(--bg-surface)] border-b border-[var(--border-hairline)] px-4 sm:px-6">
          <div className="flex items-center gap-2.5 min-w-0">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              aria-label={t.adminOpenMenu}
              className="flex h-9 w-9 items-center justify-center rounded-[10px] bg-[var(--bg-raised)] text-[var(--text-primary)] lg:hidden cursor-pointer"
            >
              <Menu className="h-4 w-4" />
            </button>
            <div className="min-w-0">
              <p className="text-xs font-semibold text-[var(--text-primary)] truncate">
                {matchedNavItem ? t[matchedNavItem.labelKey] : t.adminPortalTitle}
              </p>
              <p className="hidden sm:block text-[11px] text-[var(--text-muted)] truncate">
                {t.adminPortalSubtitle}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={toggleLocale}
              aria-label={t.ariaSwitchLang}
              className="inline-flex h-8 items-center gap-1.5 rounded-[8px] bg-[var(--bg-raised)] px-2.5 text-xs font-medium text-[var(--text-primary)] hover:opacity-85 cursor-pointer"
            >
              <Globe className="h-3.5 w-3.5" />
              <span>{locale === "en" ? "AR" : "EN"}</span>
            </button>
            <button
              type="button"
              onClick={(e) => {
                const rect = e.currentTarget.getBoundingClientRect();
                toggleTheme({ x: rect.left + rect.width / 2, y: rect.top + rect.height / 2 });
              }}
              aria-label={t.ariaToggleTheme}
              className="flex h-8 w-8 items-center justify-center rounded-[8px] bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85 cursor-pointer"
            >
              {theme === "dark" ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
            </button>
            <div className="hidden sm:flex items-center gap-2 ps-2">
              <span className="text-xs font-medium text-[var(--text-secondary)] max-w-[140px] truncate">
                {user.fullName}
              </span>
              <AdminStatusPill tone="accent">{translateRole(user.role, t)}</AdminStatusPill>
            </div>
          </div>
        </header>

        <main className="flex-1 w-full max-w-7xl mx-auto p-4 sm:p-6 space-y-6">
          {routeAllowed || pathname === "/admin" ? (
            children
          ) : (
            <div className="mx-auto max-w-md rounded-[16px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
              <h1 className="text-lg font-bold text-[var(--text-primary)]">
                {t.adminAccessRestrictedTitle}
              </h1>
              <p className="text-xs text-[var(--text-secondary)]">
                {t.adminAccessRestrictedBody}
              </p>
              <Link href={fallbackHref} className="inline-block">
                <Button size="sm">{t.adminPortalTitle}</Button>
              </Link>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}
