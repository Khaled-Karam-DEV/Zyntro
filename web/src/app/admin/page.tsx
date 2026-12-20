"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { AdminAnalyticsOverviewDto, adminApi } from "@/lib/adminApi";
import { formatNumber, formatPrice } from "@/lib/format";
import { adminCardClass, adminTableWrapClass, extractErrorMessage } from "@/components/admin/adminStyles";
import { RevenueChart } from "@/components/admin/RevenueChart";
import { SystemHealthStrip } from "@/components/admin/SystemHealthStrip";

const DAY_OPTIONS = [7, 30, 60, 90] as const;

export default function AdminOverviewPage() {
  const { user, locale, t } = useApp();
  const isSuperAdmin = user?.role === "SUPER_ADMIN";

  const [days, setDays] = useState<number>(30);
  const [data, setData] = useState<AdminAnalyticsOverviewDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [healthRefreshKey, setHealthRefreshKey] = useState(0);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadOverview = useCallback(
    async (selectedDays: number) => {
      if (!isSuperAdmin) {
        setLoading(false);
        return;
      }
      const seq = ++seqRef.current;
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      setLoading(true);
      setError(null);
      try {
        const res = await adminApi.getAnalyticsOverview(selectedDays, { signal: controller.signal });
        if (controller.signal.aborted || seq !== seqRef.current) return;
        setData(res.data ?? null);
      } catch (err) {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (seq !== seqRef.current) return;
        setError(extractErrorMessage(err, t.adminLoadFailedError));
      } finally {
        if (!controller.signal.aborted && seq === seqRef.current) {
          setLoading(false);
        }
      }
    },
    [isSuperAdmin, t.adminLoadFailedError]
  );

  useEffect(() => {
    void loadOverview(days);
    return () => abortRef.current?.abort();
  }, [days, loadOverview]);

  if (!isSuperAdmin) {
    const quickLinks =
      user?.role === "SUPPORT"
        ? [
            { href: "/admin/orders", label: t.adminNavOrders },
            { href: "/admin/catalog", label: t.adminCatalogTabReviews },
          ]
        : [
            { href: "/admin/catalog", label: t.adminNavCatalog },
            { href: "/admin/storefront", label: t.adminNavStorefront },
            { href: "/admin/coupons", label: t.adminNavCoupons },
            { href: "/admin/inventory", label: t.adminNavInventory },
          ];

    return (
      <div className={`${adminCardClass} space-y-4`}>
        <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminPortalTitle}</h1>
        <p className="text-sm text-[var(--text-secondary)]">{t.adminNoAnalyticsForRole}</p>
        <div className="flex flex-wrap gap-2.5">
          {quickLinks.map((link) => (
            <Link key={link.href} href={link.href}>
              <Button size="sm" variant="secondary">{link.label}</Button>
            </Link>
          ))}
        </div>
      </div>
    );
  }

  const secondaryKpis = data
    ? [
        { label: t.adminKpiOrders, value: formatNumber(data.totalOrders, 0) },
        { label: t.adminKpiDelivered, value: formatNumber(data.deliveredOrders, 0) },
        { label: t.adminKpiPendingConfirm, value: formatNumber(data.pendingConfirmationOrders, 0) },
        { label: t.adminKpiAwaitingPayment, value: formatNumber(data.awaitingPaymentOrders, 0) },
        { label: t.adminKpiPaidOnline, value: formatNumber(data.paidOnlineOrders, 0) },
        { label: t.adminKpiCancelled, value: formatNumber(data.cancelledOrders, 0) },
        { label: t.adminKpiLowStock, value: formatNumber(data.lowStockSkuCount, 0) },
        { label: t.adminKpiActiveCustomers, value: formatNumber(data.activeCustomersCount, 0) },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminOverviewTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminOverviewSubtitle}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div className="inline-flex rounded-[10px] bg-[var(--bg-surface)] p-1 gap-1">
            {DAY_OPTIONS.map((opt) => (
              <button
                key={opt}
                type="button"
                onClick={() => setDays(opt)}
                className={`rounded-[8px] px-2.5 py-1 text-xs font-medium cursor-pointer transition-colors ${
                  days === opt
                    ? "bg-[var(--accent)] text-[var(--accent-ink)]"
                    : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)]"
                }`}
              >
                <bdi dir="ltr">{opt}</bdi> {t.adminDaysSuffix}
              </button>
            ))}
          </div>
          <Button
            size="sm"
            variant="secondary"
            disabled={loading}
            onClick={() => {
              setHealthRefreshKey((k) => k + 1);
              void loadOverview(days);
            }}
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
        </div>
      </div>

      {error && (
        <div className="rounded-[12px] bg-[var(--bg-surface)] px-4 py-3 text-xs font-medium text-[var(--negative)]">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
          <div className="h-52 rounded-[16px] bg-[var(--bg-surface)] animate-pulse lg:col-span-4 lg:h-full" />
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:col-span-8">
            {Array.from({ length: 8 }).map((_, i) => (
              <div key={i} className="h-24 rounded-[16px] bg-[var(--bg-surface)] animate-pulse" />
            ))}
          </div>
        </div>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
            <div className="flex flex-col justify-between gap-6 rounded-[16px] bg-[var(--accent)] p-6 text-[var(--accent-ink)] lg:col-span-4">
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-medium opacity-85">{t.adminKpiGmv}</span>
                <span className="text-xs opacity-80">
                  <bdi dir="ltr">{days}</bdi> {t.adminDaysSuffix}
                </span>
              </div>
              <p className="font-mono-tabular text-3xl font-bold tracking-tight sm:text-4xl">
                <bdi dir="ltr">{formatPrice(data.totalGmvEgp)} {t.currency}</bdi>
              </p>
              <div className="flex items-center justify-between gap-3 border-t border-white/15 pt-4 text-xs opacity-90">
                <span>
                  {t.adminKpiOrders}: <bdi dir="ltr" className="font-mono-tabular font-semibold">{formatNumber(data.totalOrders, 0)}</bdi>
                </span>
                <span>
                  {t.adminKpiDelivered}: <bdi dir="ltr" className="font-mono-tabular font-semibold">{formatNumber(data.deliveredOrders, 0)}</bdi>
                </span>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:col-span-8">
              {secondaryKpis.map((kpi) => (
                <div
                  key={kpi.label}
                  className="flex flex-col justify-between gap-3 rounded-[16px] bg-[var(--bg-surface)] p-5"
                >
                  <span className="text-xs font-medium text-[var(--text-muted)]">{kpi.label}</span>
                  <p className="font-mono-tabular text-2xl font-bold text-[var(--text-primary)]">
                    <bdi dir="ltr">{kpi.value}</bdi>
                  </p>
                </div>
              ))}
            </div>
          </div>

          <section className={`${adminCardClass} space-y-3`}>
            <h2 className="text-sm font-bold text-[var(--text-primary)]">{t.adminDailyRevenueTitle}</h2>
            <RevenueChart
              series={data.dailySeries}
              currency={t.currency}
              emptyText={t.adminNoDataText}
            />
          </section>

          <section className="space-y-3">
            <h2 className="text-sm font-bold text-[var(--text-primary)]">{t.adminTopSkusTitle}</h2>
            <div className={adminTableWrapClass}>
              <table className="w-full text-start text-xs">
                <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
                  <tr>
                    <th className="px-4 py-3 font-medium">{t.adminInventorySkuCol}</th>
                    <th className="px-4 py-3 font-medium">{t.adminInventoryProductCol}</th>
                    <th className="px-4 py-3 font-medium text-end">{t.adminUnitsSoldLabel}</th>
                    <th className="px-4 py-3 font-medium text-end">{t.adminRevenueLabel}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--border-hairline)]">
                  {data.topSkus.length === 0 ? (
                    <tr>
                      <td colSpan={4} className="px-4 py-8 text-center text-[var(--text-muted)]">
                        {t.adminNoDataText}
                      </td>
                    </tr>
                  ) : (
                    data.topSkus.map((sku) => (
                      <tr key={sku.sku}>
                        <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                          <bdi dir="ltr">{sku.sku}</bdi>
                        </td>
                        <td className="px-4 py-3 font-medium text-[var(--text-primary)]">
                          {locale === "ar" ? sku.productTitleAr : sku.productTitleEn}
                        </td>
                        <td className="px-4 py-3 font-mono-tabular text-end text-[var(--text-primary)]">
                          <bdi dir="ltr">{formatNumber(sku.unitsSold, 0)}</bdi>
                        </td>
                        <td className="px-4 py-3 font-mono-tabular text-end font-semibold text-[var(--text-primary)]">
                          <bdi dir="ltr">{formatPrice(sku.revenueEgp)} {t.currency}</bdi>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </section>
        </>
      ) : null}

      <SystemHealthStrip refreshKey={healthRefreshKey} />
    </div>
  );
}
