"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { Minus, Plus, ShoppingCart, Tag, Trash2, Truck, AlertTriangle } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { useDelivery } from "@/context/DeliveryContext";
import { formatPrice, sanitizeImageSrc } from "@/lib/format";

export default function CartPage() {
  const { t, locale } = useApp();
  const { selectedLabel, openPicker } = useDelivery();
  const { cart, loading, mutating, error, refreshCart, updateQuantity, removeItem, clearCart, applyCoupon, removeCoupon } = useCart();
  const [promoInput, setPromoInput] = useState("");
  const [promoError, setPromoError] = useState<string | null>(null);

  useEffect(() => {
    void refreshCart();
  }, [refreshCart]);

  const handleApplyPromo = async (e: React.FormEvent) => {
    e.preventDefault();
    setPromoError(null);
    const trimmed = promoInput.trim();
    if (!trimmed) return;
    const res = await applyCoupon(trimmed);
    if (res.ok) {
      setPromoInput("");
    } else {
      setPromoError(res.error ?? "Invalid promo code.");
    }
  };

  const items = cart?.items ?? [];

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6">
        <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold tracking-tight">{t.cartTitle}</h1>
            <p className="mt-1 text-sm text-[var(--text-secondary)]">
              <span className="font-mono-tabular" dir="ltr">{cart?.totalQuantity ?? 0}</span>{" "}
              {locale === "ar" ? "منتجات" : "item(s)"}
            </p>
          </div>
          {items.length > 0 && (
            <button
              type="button"
              onClick={() => void clearCart()}
              disabled={mutating}
              className="text-xs font-medium text-[var(--negative)] hover:underline cursor-pointer"
            >
              {t.cartClearAction}
            </button>
          )}
        </div>

        {error && (
          <div className="mb-4 rounded-[12px] bg-[var(--bg-surface)] px-4 py-3 text-sm text-[var(--negative)]">
            {error}
          </div>
        )}

        {cart?.warnings && cart.warnings.length > 0 && (
          <div className="mb-4 space-y-2">
            {cart.warnings.map((w, idx) => (
              <div
                key={`${w.code}-${w.sku ?? idx}`}
                className="flex items-start gap-2.5 rounded-[12px] bg-[var(--bg-raised)] px-4 py-3 text-sm text-[var(--text-primary)]"
              >
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
                <span>{w.message}</span>
              </div>
            ))}
          </div>
        )}

        {loading && !cart ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
            ...
          </div>
        ) : items.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <ShoppingCart className="mx-auto h-12 w-12 text-[var(--text-muted)]" strokeWidth={1.25} />
            <h2 className="mt-4 text-lg font-semibold">{t.cartEmptyTitle}</h2>
            <p className="mt-2 text-sm text-[var(--text-secondary)]">{t.cartEmptySubtitle}</p>
            <div className="mt-6">
              <Link href="/search">
                <Button size="lg">{t.cartContinueShopping}</Button>
              </Link>
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="space-y-4 lg:col-span-2">
              {items.map((item) => {
                const imgSrc = sanitizeImageSrc(item.imageUrl, "");
                return (
                  <article
                    key={item.sku}
                    className="flex flex-col gap-4 rounded-[16px] bg-[var(--bg-surface)] p-4 sm:flex-row sm:items-center"
                  >
                    <Link
                      href={`/products/${encodeURIComponent(item.productSlug)}`}
                      className="flex h-24 w-24 shrink-0 items-center justify-center overflow-hidden rounded-[12px] bg-[var(--bg-raised)] p-2"
                    >
                      {imgSrc ? (
                        <img src={imgSrc} alt={item.title} className="h-full w-full object-contain" />
                      ) : (
                        <ShoppingCart className="h-6 w-6 text-[var(--text-muted)]" />
                      )}
                    </Link>

                    <div className="min-w-0 flex-1">
                      <p className="text-xs text-[var(--text-muted)]">{item.brandName}</p>
                      <Link
                        href={`/products/${encodeURIComponent(item.productSlug)}`}
                        className="mt-0.5 block font-semibold text-[var(--text-primary)] hover:text-[var(--accent)]"
                      >
                        {item.title}
                      </Link>
                      {item.variantLabel && (
                        <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{item.variantLabel}</p>
                      )}
                      <p className="mt-1 text-[11px] text-[var(--text-muted)]" dir="ltr">
                        SKU: {item.sku}
                      </p>
                      {item.sellerName && (
                        <div className="mt-1.5 flex flex-wrap items-center gap-1.5 text-[11px]">
                          <span className="rounded-full bg-[var(--bg-raised)] px-2.5 py-0.5 font-medium text-[var(--text-primary)]">
                            {t.sellerSoldBy}: {item.sellerName}
                          </span>
                          {item.fulfilledByZyntro && (
                            <span className="rounded-full bg-[var(--bg-raised)] px-2.5 py-0.5 font-medium text-[var(--accent)]">
                              {t.sellerFulfilledByZyntro}
                            </span>
                          )}
                        </div>
                      )}
                      {!item.available && (
                        <p className="mt-1 text-xs font-medium text-[var(--negative)]">
                          {item.inStock
                            ? `${locale === "ar" ? "المتاح:" : "Available:"} ${item.availableQty}`
                            : t.outOfStock}
                        </p>
                      )}
                    </div>

                    <div className="flex items-center justify-between gap-4 sm:flex-col sm:items-end">
                      <div className="text-end">
                        <p className="font-mono-tabular text-base font-bold" dir="ltr">
                          {formatPrice(item.lineTotal)} {t.currency}
                        </p>
                        <p className="font-mono-tabular text-xs text-[var(--text-muted)]" dir="ltr">
                          {formatPrice(item.unitPrice)} {t.currency} × {item.quantity}
                        </p>
                      </div>

                      <div className="flex items-center gap-2">
                        <div className="inline-flex items-center rounded-[10px] bg-[var(--bg-raised)] p-1">
                          <button
                            type="button"
                            disabled={mutating || item.quantity <= 1}
                            onClick={() => void updateQuantity(item.sku, item.quantity - 1)}
                            aria-label="Decrease quantity"
                            className="flex h-7 w-7 items-center justify-center rounded-[8px] text-[var(--text-primary)] hover:bg-[var(--bg-surface)] disabled:opacity-40 cursor-pointer"
                          >
                            <Minus className="h-3.5 w-3.5" />
                          </button>
                          <span className="font-mono-tabular min-w-[2rem] text-center text-sm font-semibold" dir="ltr">
                            {item.quantity}
                          </span>
                          <button
                            type="button"
                            disabled={mutating || item.quantity >= Math.min(10, item.availableQty)}
                            onClick={() => void updateQuantity(item.sku, item.quantity + 1)}
                            aria-label="Increase quantity"
                            className="flex h-7 w-7 items-center justify-center rounded-[8px] text-[var(--text-primary)] hover:bg-[var(--bg-surface)] disabled:opacity-40 cursor-pointer"
                          >
                            <Plus className="h-3.5 w-3.5" />
                          </button>
                        </div>

                        <button
                          type="button"
                          disabled={mutating}
                          onClick={() => void removeItem(item.sku)}
                          aria-label={t.cartRemoveItem}
                          className="flex h-9 w-9 items-center justify-center rounded-[10px] bg-[var(--bg-raised)] text-[var(--text-muted)] hover:text-[var(--negative)] cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>

            <aside className="h-fit space-y-4 rounded-[16px] bg-[var(--bg-surface)] p-5">
              <div className="flex items-center justify-between gap-2 rounded-[12px] bg-[var(--bg-raised)] p-3 text-xs">
                <span className="inline-flex items-center gap-1.5 font-medium">
                  <Truck className="h-4 w-4 text-[var(--accent)]" />
                  <span className="truncate">{selectedLabel}</span>
                </span>
                <button
                  type="button"
                  onClick={openPicker}
                  className="shrink-0 font-semibold text-[var(--accent)] hover:underline cursor-pointer"
                >
                  {t.changeAreaAction}
                </button>
              </div>

              <form onSubmit={handleApplyPromo} className="space-y-2">
                <div className="flex gap-2">
                  <div className="relative flex-1">
                    <Tag className="pointer-events-none absolute start-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]" />
                    <input
                      type="text"
                      value={promoInput}
                      onChange={(e) => setPromoInput(e.target.value.toUpperCase())}
                      placeholder={t.cartPromoPlaceholder}
                      dir="ltr"
                      className="h-10 w-full rounded-[10px] bg-[var(--bg-raised)] ps-9 pe-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                    />
                  </div>
                  <Button type="submit" size="md" variant="secondary" disabled={mutating || !promoInput.trim()}>
                    {t.cartApplyPromo}
                  </Button>
                </div>
                {promoError && <p className="text-xs text-[var(--negative)]">{promoError}</p>}
                {cart?.couponCode && (
                  <div className="flex items-center justify-between rounded-[10px] bg-[var(--bg-raised)] px-3 py-2 text-xs">
                    <div>
                      <span className="font-mono-tabular font-bold text-[var(--accent)]" dir="ltr">
                        {cart.couponCode}
                      </span>
                      {cart.couponDescription && (
                        <p className="text-[var(--text-secondary)]">{cart.couponDescription}</p>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={() => void removeCoupon()}
                      className="font-semibold text-[var(--negative)] hover:underline cursor-pointer"
                    >
                      {t.cartRemovePromo}
                    </button>
                  </div>
                )}
              </form>

              <div className="space-y-2.5 border-t border-[var(--border-hairline)] pt-4 text-sm">
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartSubtotal}</span>
                  <span className="font-mono-tabular font-medium" dir="ltr">
                    {formatPrice(cart?.subtotal ?? 0)} {t.currency}
                  </span>
                </div>
                {(cart?.discountTotal ?? 0) > 0 && (
                  <div className="flex justify-between text-[var(--positive)]">
                    <span>{t.cartDiscount}</span>
                    <span className="font-mono-tabular font-semibold" dir="ltr">
                      -{formatPrice(cart?.discountTotal ?? 0)} {t.currency}
                    </span>
                  </div>
                )}
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartShipping}</span>
                  <span className="font-mono-tabular font-medium" dir="ltr">
                    {cart?.freeShipping
                      ? t.freeDeliveryBadge
                      : `${formatPrice(cart?.shippingFee ?? 0)} ${t.currency}`}
                  </span>
                </div>
                {cart?.hasHeavyAppliance && (
                  <p className="text-xs text-[var(--text-secondary)]">{t.cartHeavyNote}</p>
                )}
                {!cart?.hasHeavyAppliance && cart?.freeShipping && (
                  <p className="text-xs font-medium text-[var(--positive)]">{t.cartFreeShippingHint}</p>
                )}
                <div className="flex justify-between border-t border-[var(--border-hairline)] pt-3 text-base font-bold">
                  <span>{t.cartTotal}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {formatPrice(cart?.grandTotal ?? 0)} {t.currency}
                  </span>
                </div>
              </div>

              <Link href="/checkout" className="block">
                <Button className="w-full" size="lg" disabled={mutating || items.some((i) => !i.available)}>
                  {t.cartProceedCheckout}
                </Button>
              </Link>
              <Link href="/search" className="block text-center text-xs font-medium text-[var(--accent)] hover:underline">
                {t.cartContinueShopping}
              </Link>
            </aside>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
