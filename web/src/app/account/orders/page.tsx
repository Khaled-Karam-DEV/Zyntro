"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { Package, ChevronRight } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { OrderSummaryDto, zyntroApi } from "@/lib/api";
import { formatPrice, sanitizeImageSrc } from "@/lib/format";
import { translateOrderStatus } from "@/components/admin/AdminStatusBadge";

export default function OrdersPage() {
  const { t, locale, user, authReady } = useApp();
  const [orders, setOrders] = useState<OrderSummaryDto[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!authReady || !user) return;
    setLoading(true);
    zyntroApi
      .listMyOrders(0, 20, locale)
      .then((res) => setOrders(res.data?.items ?? []))
      .catch(() => setOrders([]))
      .finally(() => setLoading(false));
  }, [authReady, user, locale]);

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8 sm:px-6">
        <div className="mb-6 flex items-center justify-between">
          <h1 className="text-2xl font-bold tracking-tight">{t.ordersTitle}</h1>
          <Link href="/account" className="text-xs font-semibold text-[var(--accent)] hover:underline">
            {t.myAccount}
          </Link>
        </div>

        {!user && authReady ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <Link href="/login">
              <Button size="lg">{t.loginRegister}</Button>
            </Link>
          </div>
        ) : loading ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
            ...
          </div>
        ) : orders.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <Package className="mx-auto h-12 w-12 text-[var(--text-muted)]" strokeWidth={1.25} />
            <h2 className="mt-4 text-lg font-semibold">{t.ordersEmptyTitle}</h2>
            <p className="mt-2 text-sm text-[var(--text-secondary)]">{t.ordersEmptySubtitle}</p>
            <Link href="/search" className="mt-6 inline-block">
              <Button size="lg">{t.cartContinueShopping}</Button>
            </Link>
          </div>
        ) : (
          <div className="space-y-3">
            {orders.map((o) => {
              const img = sanitizeImageSrc(o.firstItemImage, "");
              return (
                <Link
                  key={o.id}
                  href={`/account/orders/${encodeURIComponent(o.id)}`}
                  className="flex items-center justify-between gap-4 rounded-[16px] bg-[var(--bg-surface)] p-4 hover:bg-[var(--bg-raised)] transition-colors"
                >
                  <div className="flex min-w-0 items-center gap-4">
                    <div className="flex h-16 w-16 shrink-0 items-center justify-center overflow-hidden rounded-[12px] bg-[var(--bg-raised)] p-1.5">
                      {img ? (
                        <img src={img} alt={o.firstItemTitle} className="h-full w-full object-contain" />
                      ) : (
                        <Package className="h-6 w-6 text-[var(--text-muted)]" />
                      )}
                    </div>
                    <div className="min-w-0">
                      <p className="font-mono-tabular text-sm font-bold">
                        <bdi dir="ltr">{o.orderNumber}</bdi>
                      </p>
                      <p className="truncate text-xs text-[var(--text-secondary)]">{o.firstItemTitle}</p>
                      <p className="mt-1 text-[11px] font-semibold text-[var(--accent)]">
                        {translateOrderStatus(o.status, t)}
                      </p>
                    </div>
                  </div>
                  <div className="flex shrink-0 items-center gap-3">
                    <div className="text-end">
                      <p className="font-mono-tabular text-sm font-bold">
                        <bdi dir="ltr">{formatPrice(o.grandTotal)} {t.currency}</bdi>
                      </p>
                      <p className="text-[11px] text-[var(--text-muted)]">
                        <bdi className="font-mono-tabular" dir="ltr">{o.itemCount}</bdi> {t.itemCountLabel}
                      </p>
                    </div>
                    <ChevronRight className="h-4 w-4 text-[var(--text-muted)] rtl:rotate-180" />
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
