"use client";

import React from "react";
import Link from "next/link";
import { Heart, ShoppingCart, Trash2 } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { useWishlist } from "@/context/WishlistContext";
import { formatPrice, sanitizeImageSrc } from "@/lib/format";

export default function WishlistPage() {
  const { t, user } = useApp();
  const { items, loading, toggleWishlist, moveToCart } = useWishlist();

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6">
        <div className="mb-6">
          <h1 className="text-2xl font-bold tracking-tight">{t.wishlistTitle}</h1>
        </div>

        {!user ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <Heart className="mx-auto h-12 w-12 text-[var(--text-muted)]" strokeWidth={1.25} />
            <p className="mt-4 text-sm text-[var(--text-secondary)]">{t.wishlistSignInPrompt}</p>
            <div className="mt-6">
              <Link href="/login">
                <Button size="lg">{t.loginRegister}</Button>
              </Link>
            </div>
          </div>
        ) : loading && items.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
            ...
          </div>
        ) : items.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <Heart className="mx-auto h-12 w-12 text-[var(--text-muted)]" strokeWidth={1.25} />
            <h2 className="mt-4 text-lg font-semibold">{t.wishlistEmptyTitle}</h2>
            <p className="mt-2 text-sm text-[var(--text-secondary)]">{t.wishlistEmptySubtitle}</p>
            <div className="mt-6">
              <Link href="/search">
                <Button size="lg">{t.cartContinueShopping}</Button>
              </Link>
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {items.map((item) => {
              const imgSrc = sanitizeImageSrc(item.imageUrl, "");
              return (
                <article key={item.id} className="flex flex-col justify-between rounded-[16px] bg-[var(--bg-surface)] p-4">
                  <div>
                    <Link
                      href={`/products/${encodeURIComponent(item.productSlug)}`}
                      className="flex h-40 w-full items-center justify-center overflow-hidden rounded-[12px] bg-[var(--bg-raised)] p-3"
                    >
                      {imgSrc ? (
                        <img src={imgSrc} alt={item.title} className="h-full w-full object-contain" />
                      ) : (
                        <ShoppingCart className="h-8 w-8 text-[var(--text-muted)]" />
                      )}
                    </Link>
                    <p className="mt-3 text-xs text-[var(--text-muted)]">{item.brandName}</p>
                    <Link
                      href={`/products/${encodeURIComponent(item.productSlug)}`}
                      className="mt-1 line-clamp-2 text-sm font-semibold hover:text-[var(--accent)]"
                    >
                      {item.title}
                    </Link>
                    <p className="mt-2 font-mono-tabular text-base font-bold" dir="ltr">
                      {formatPrice(item.price)} {t.currency}
                    </p>
                  </div>
                  <div className="mt-4 flex gap-2">
                    <Button
                      className="flex-1"
                      size="md"
                      disabled={!item.inStock}
                      onClick={() => void moveToCart(item.productId)}
                    >
                      {item.inStock ? t.wishlistMoveToCart : t.outOfStock}
                    </Button>
                    <button
                      type="button"
                      onClick={() => void toggleWishlist(item.productId, item.sku)}
                      aria-label={t.cartRemoveItem}
                      className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-[var(--bg-raised)] text-[var(--text-muted)] hover:text-[var(--negative)] cursor-pointer"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
