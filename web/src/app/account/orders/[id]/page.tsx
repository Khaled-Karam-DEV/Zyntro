"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import { ArrowLeft, CheckCircle2, CreditCard, MapPin, Store, Clock } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { OrderDetailDto, extractErrorMessage, zyntroApi } from "@/lib/api";
import { formatNumber, formatPrice, sanitizeImageSrc } from "@/lib/format";
import { navigateToPaymentCheckout } from "@/components/payment/paymentNavigation";
import { useReservationCountdown } from "@/components/payment/useReservationCountdown";
import { translateOrderStatus, translatePaymentStatus } from "@/components/admin/AdminStatusBadge";

export default function OrderDetailPage() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const searchParams = useSearchParams();
  const justPlaced = searchParams.get("placed") === "1";
  const { t, locale, user, authReady } = useApp();

  const [order, setOrder] = useState<OrderDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [cancelling, setCancelling] = useState(false);
  const [paying, setPaying] = useState(false);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<string | null>(null);

  const countdown = useReservationCountdown(
    order?.status === "AWAITING_PAYMENT" ? order.reservationExpiresAt : null
  );

  useEffect(() => {
    if (!authReady) return;
    if (!user || !params?.id) {
      setLoading(false);
      return;
    }
    setLoading(true);
    zyntroApi
      .getMyOrder(params.id, locale)
      .then((res) => setOrder(res.data ?? null))
      .catch((err) => setError(extractErrorMessage(err, t.orderNotFoundError)))
      .finally(() => setLoading(false));
  }, [authReady, user, params?.id, locale, t.orderNotFoundError]);

  const handleCancel = async () => {
    if (!order || !window.confirm(t.orderCancelConfirm)) return;
    setCancelling(true);
    setError(null);
    try {
      const res = await zyntroApi.cancelMyOrder(order.id, reason.trim() || undefined, locale);
      if (res.data) setOrder(res.data);
    } catch (err) {
      setError(extractErrorMessage(err, t.cancelOrderError));
    } finally {
      setCancelling(false);
    }
  };

  const handlePayNow = async () => {
    if (!order || paying) return;
    setPaying(true);
    setError(null);
    try {
      const res = await zyntroApi.payOrder(order.id, locale, "WEB");
      const rawUrl = res.data?.activePaymentSession?.checkoutUrl;
      if (navigateToPaymentCheckout(rawUrl, router)) {
        return;
      }
      setError(t.paymentSessionUrlUnavailableError);
    } catch (err) {
      setError(extractErrorMessage(err, t.initiatePaymentError));
    } finally {
      setPaying(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8 sm:px-6">
        <div className="mb-4 flex items-center justify-between">
          <Link href="/account/orders" className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--accent)] hover:underline">
            <ArrowLeft className="h-3.5 w-3.5 rtl:rotate-180" />
            <span>{t.ordersTitle}</span>
          </Link>
        </div>

        {justPlaced && (
          <div className="mb-5 flex items-center gap-2.5 rounded-[14px] bg-[var(--bg-surface)] p-4 text-sm text-[var(--positive)]">
            <CheckCircle2 className="h-5 w-5 shrink-0" />
            <span>
              {order?.paymentMethod === "COD" ? t.orderPlacedSuccessCod : t.orderPlacedSuccessOnline}
            </span>
          </div>
        )}

        {error && (
          <div className="mb-4 rounded-[12px] bg-[var(--bg-surface)] px-4 py-3 text-sm text-[var(--negative)]">
            {error}
          </div>
        )}

        {authReady && !user ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-10 text-center space-y-4">
            <p className="text-sm text-[var(--text-secondary)]">{t.signInToCheckoutPrompt}</p>
            <Link href="/login" className="inline-block">
              <Button size="lg">{t.loginRegister}</Button>
            </Link>
          </div>
        ) : loading ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
            ...
          </div>
        ) : !order ? null : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="space-y-5 lg:col-span-2">
              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-xs text-[var(--text-muted)]">{t.orderNumberLabel}</p>
                    <h1 className="font-mono-tabular text-xl font-bold">
                      <bdi dir="ltr">{order.orderNumber}</bdi>
                    </h1>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="rounded-full bg-[var(--bg-raised)] px-3 py-1 text-xs font-semibold text-[var(--text-secondary)]">
                      <bdi dir="ltr">{order.paymentMethod}</bdi> · {translatePaymentStatus(order.paymentStatus, t)}
                    </span>
                    <span className="rounded-full bg-[var(--accent)] px-3 py-1 text-xs font-bold text-white">
                      {translateOrderStatus(order.status, t)}
                    </span>
                  </div>
                </div>
                {order.paymentProvider && (
                  <p className="mt-2 text-xs text-[var(--text-muted)]">
                    {t.orderPaymentProviderLabel}: <bdi dir="ltr">{order.paymentProvider}</bdi>
                  </p>
                )}
                {order.status === "AWAITING_PAYMENT" && order.reservationExpiresAt && (
                  <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-[12px] bg-[var(--bg-raised)] p-3.5 text-xs">
                    <div className="flex items-center gap-2">
                      <Clock className="h-4 w-4 text-[var(--accent)]" />
                      <span>{countdown.expired ? t.sandboxExpired : t.orderReservationExpiresIn}</span>
                      <span className="font-mono-tabular font-bold" dir="ltr">
                        {countdown.formatted}
                      </span>
                    </div>
                    {!countdown.expired && (
                      <Button size="sm" disabled={paying} onClick={() => void handlePayNow()}>
                        <CreditCard className="h-3.5 w-3.5" />
                        {t.orderPayNowBtn}
                      </Button>
                    )}
                  </div>
                )}
                {order.estimatedDeliveryText && (
                  <p className="mt-3 text-xs text-[var(--text-secondary)]">{order.estimatedDeliveryText}</p>
                )}
              </section>

              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5">
                <h2 className="mb-3 text-base font-bold">{t.orderItemsTitle}</h2>
                <div className="space-y-3">
                  {order.items.map((item) => {
                    const img = sanitizeImageSrc(item.imageUrl, "");
                    return (
                      <div key={item.id} className="flex items-center gap-3 rounded-[12px] bg-[var(--bg-raised)] p-3">
                        <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-[10px] bg-[var(--bg-surface)] p-1">
                          {img && <img src={img} alt={item.title} className="h-full w-full object-contain" />}
                        </div>
                        <div className="min-w-0 flex-1">
                          <Link
                            href={`/products/${encodeURIComponent(item.productSlug)}`}
                            className="text-sm font-semibold hover:text-[var(--accent)]"
                          >
                            {item.title}
                          </Link>
                          {item.variantLabel && (
                            <p className="text-xs text-[var(--text-secondary)]">{item.variantLabel}</p>
                          )}
                          <p className="text-[11px] text-[var(--text-muted)]">
                            <bdi dir="ltr">{t.skuLabel}: {item.sku}</bdi> · {t.qtyLabel}:{" "}
                            <bdi className="font-mono-tabular" dir="ltr">{item.quantity}</bdi>
                          </p>
                          {item.sellerName && (
                            <p className="mt-0.5 text-[11px] text-[var(--text-secondary)]">
                              {t.sellerSoldBy}: {item.sellerName}
                            </p>
                          )}
                        </div>
                        <p className="font-mono-tabular shrink-0 text-sm font-bold" dir="ltr">
                          {formatPrice(item.lineTotal)} {t.currency}
                        </p>
                      </div>
                    );
                  })}
                </div>
              </section>

              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5">
                <h2 className="mb-3 inline-flex items-center gap-2 text-base font-bold">
                  <Clock className="h-4 w-4 text-[var(--accent)]" />
                  {t.orderTimelineTitle}
                </h2>
                <div className="space-y-2.5">
                  {order.history.map((h, i) => (
                    <div key={`${h.toStatus}-${i}`} className="rounded-[10px] bg-[var(--bg-raised)] p-3 text-xs">
                      <p className="font-bold">{translateOrderStatus(h.toStatus, t)}</p>
                      {h.note && <p className="mt-0.5 text-[var(--text-secondary)]">{h.note}</p>}
                    </div>
                  ))}
                </div>
              </section>
            </div>

            <aside className="h-fit space-y-4">
              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5 text-sm">
                <h2 className="mb-3 inline-flex items-center gap-2 font-bold">
                  {order.fulfillmentType === "HOME_DELIVERY" ? (
                    <>
                      <MapPin className="h-4 w-4 text-[var(--accent)]" />
                      {t.orderShippingDetails}
                    </>
                  ) : (
                    <>
                      <Store className="h-4 w-4 text-[var(--accent)]" />
                      {t.orderPickupDetails}
                    </>
                  )}
                </h2>
                {order.fulfillmentType === "HOME_DELIVERY" ? (
                  <div className="space-y-1 text-xs text-[var(--text-secondary)]">
                    <p className="font-semibold text-[var(--text-primary)]">{order.recipientName}</p>
                    <p><bdi dir="ltr">{order.recipientPhone}</bdi></p>
                    <p>
                      {order.shippingGovernorate}
                      {order.shippingArea ? `, ${order.shippingArea}` : ""}
                    </p>
                    <p>
                      {order.shippingStreetAddress}
                      {order.shippingBuildingApt ? ` (${order.shippingBuildingApt})` : ""}
                    </p>
                  </div>
                ) : (
                  <div className="space-y-1 text-xs text-[var(--text-secondary)]">
                    <p className="font-semibold text-[var(--text-primary)]">{order.pickupBranchName}</p>
                    <p>{order.pickupBranchAddress}</p>
                  </div>
                )}
              </section>

              <section className="space-y-2 rounded-[16px] bg-[var(--bg-surface)] p-5 text-sm">
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartSubtotal}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {formatPrice(order.subtotal)} {t.currency}
                  </span>
                </div>
                {order.discountTotal > 0 && (
                  <div className="flex justify-between text-[var(--positive)]">
                    <span>{t.cartDiscount}</span>
                    <span className="font-mono-tabular" dir="ltr">
                      -{formatPrice(order.discountTotal)} {t.currency}
                    </span>
                  </div>
                )}
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartShipping}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {order.shippingFee === 0
                      ? t.freeDeliveryBadge
                      : `${formatPrice(order.shippingFee)} ${t.currency}`}
                  </span>
                </div>
                <div className="flex justify-between border-t border-[var(--border-hairline)] pt-2.5 font-bold">
                  <span>{t.cartTotal}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {formatPrice(order.grandTotal)} {t.currency}
                  </span>
                </div>
              </section>

              {order.installmentPlan && (
                <section className="space-y-2 rounded-[16px] bg-[var(--bg-surface)] p-5 text-xs">
                  <h2 className="text-sm font-bold">{t.orderInstallmentSummaryTitle}</h2>
                  <div className="flex justify-between">
                    <span className="text-[var(--text-secondary)]">
                      {order.installmentPlan.providerName} (<bdi dir="ltr">{order.installmentPlan.tenureMonths}{t.installmentTenureSuffix}</bdi>)
                    </span>
                    <span className="font-mono-tabular font-bold text-[var(--accent)]" dir="ltr">
                      {formatNumber(order.installmentPlan.monthlyAmount, 2)} {t.installmentPerMonth}
                    </span>
                  </div>
                  <div className="flex justify-between text-[var(--text-secondary)]">
                    <span>{t.installmentDownPayment}</span>
                    <span className="font-mono-tabular" dir="ltr">
                      {formatNumber(order.installmentPlan.downPayment, 2)} {order.currency}
                    </span>
                  </div>
                  <div className="flex justify-between text-[var(--text-secondary)]">
                    <span>{t.installmentAdminFee}</span>
                    <span className="font-mono-tabular" dir="ltr">
                      {formatNumber(order.installmentPlan.adminFee, 2)} {order.currency}
                    </span>
                  </div>
                  <div className="flex justify-between text-[var(--text-secondary)]">
                    <span>{t.installmentTotalPayable}</span>
                    <span className="font-mono-tabular font-semibold text-[var(--text-primary)]" dir="ltr">
                      {formatNumber(order.installmentPlan.totalPayable, 2)} {order.currency}
                    </span>
                  </div>
                </section>
              )}

              {order.cancellable && (
                <section className="space-y-2.5 rounded-[16px] bg-[var(--bg-surface)] p-5">
                  <input
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                    placeholder={t.orderCancelReasonPlaceholder}
                    className="h-9 w-full rounded-[10px] bg-[var(--bg-raised)] px-3 text-xs focus:outline-none"
                  />
                  <Button
                    variant="secondary"
                    className="w-full text-[var(--negative)]"
                    disabled={cancelling}
                    onClick={() => void handleCancel()}
                  >
                    {t.orderCancelAction}
                  </Button>
                </section>
              )}
            </aside>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
