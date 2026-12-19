"use client";

import React, { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Banknote, CheckCircle2, CreditCard, CalendarClock, MapPin, Store, Truck, AlertTriangle } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { AddressBookSection } from "@/components/account/AddressBookSection";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import {
  ApiClientError,
  DeliveryBranch,
  FulfillmentType,
  InstallmentPlanDto,
  PaymentMethod,
  UserAddress,
  extractErrorMessage,
  zyntroApi,
} from "@/lib/api";
import { formatNumber, formatPrice, sanitizeHref } from "@/lib/format";

function createIdempotencyKey(): string {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  return `zyntro-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export default function CheckoutPage() {
  const router = useRouter();
  const { t, locale, user, authReady } = useApp();
  const { cart, refreshCart } = useCart();

  const [fulfillmentType, setFulfillmentType] = useState<FulfillmentType>("HOME_DELIVERY");
  const [addresses, setAddresses] = useState<UserAddress[]>([]);
  const [selectedAddressId, setSelectedAddressId] = useState<string | null>(null);
  const [showAddAddress, setShowAddAddress] = useState(false);

  const [branches, setBranches] = useState<DeliveryBranch[]>([]);
  const [selectedBranchId, setSelectedBranchId] = useState<string | null>(null);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>("COD");
  const [installmentPlans, setInstallmentPlans] = useState<InstallmentPlanDto[]>([]);
  const [selectedPlanCode, setSelectedPlanCode] = useState<string | null>(null);
  const [loadingPlans, setLoadingPlans] = useState(false);
  const [notes, setNotes] = useState("");
  const [placing, setPlacing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [priceChangedBanner, setPriceChangedBanner] = useState<string | null>(null);
  const idempotencyKeyRef = useRef<string>(createIdempotencyKey());

  useEffect(() => {
    if (!authReady || !user) return;
    zyntroApi
      .listAddresses()
      .then((res) => {
        const list = res.data ?? [];
        setAddresses(list);
        const def = list.find((a) => a.isDefault) ?? list[0];
        if (def) setSelectedAddressId(def.id);
      })
      .catch(() => {});

    zyntroApi
      .getDeliveryBranches(locale)
      .then((res) => {
        const list = res.data ?? [];
        setBranches(list);
        if (list.length > 0) {
          setSelectedBranchId((prev) => prev ?? list[0].id);
        }
      })
      .catch(() => {});
  }, [authReady, user, locale]);

  const selectedAddress = addresses.find((a) => a.id === selectedAddressId) ?? null;
  const activeZoneId = fulfillmentType === "HOME_DELIVERY" ? (selectedAddress?.zoneId ?? null) : null;

  useEffect(() => {
    if (!authReady || !user) return;
    void refreshCart({
      fulfillmentType,
      zoneId: activeZoneId,
      pickupBranchId: fulfillmentType === "STORE_PICKUP" ? selectedBranchId : null,
    });
  }, [authReady, user, fulfillmentType, activeZoneId, selectedBranchId, refreshCart]);

  const grandTotal = cart?.grandTotal ?? 0;

  useEffect(() => {
    if (paymentMethod !== "INSTALLMENT" || grandTotal <= 0) {
      return;
    }
    const controller = new AbortController();
    setLoadingPlans(true);
    zyntroApi
      .calculateInstallments(grandTotal, locale, { signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted) return;
        const plans = res.data?.plans ?? [];
        setInstallmentPlans(plans);
        setSelectedPlanCode((prev) =>
          prev && plans.some((p) => p.planCode === prev)
            ? prev
            : (plans[0]?.planCode ?? null)
        );
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setInstallmentPlans([]);
          setSelectedPlanCode(null);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoadingPlans(false);
        }
      });
    return () => controller.abort();
  }, [paymentMethod, grandTotal, locale]);

  if (!authReady) {
    return (
      <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
        <Navbar />
        <main className="mx-auto flex-1 max-w-5xl px-4 py-12 text-center text-sm text-[var(--text-secondary)]">
          ...
        </main>
        <Footer />
      </div>
    );
  }

  if (!user) {
    return (
      <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
        <Navbar />
        <main className="mx-auto flex-1 max-w-lg px-4 py-16 text-center">
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-8">
            <h1 className="text-xl font-bold">{t.checkoutTitle}</h1>
            <p className="mt-2 text-sm text-[var(--text-secondary)]">
              {locale === "ar" ? "سجّل الدخول لإتمام طلبك." : "Please sign in to complete your order."}
            </p>
            <Link href="/login" className="mt-6 block">
              <Button className="w-full" size="lg">{t.loginRegister}</Button>
            </Link>
          </div>
        </main>
        <Footer />
      </div>
    );
  }

  const items = cart?.items ?? [];

  const handlePlaceOrder = async () => {
    if (!cart || items.length === 0) return;
    setError(null);
    setPriceChangedBanner(null);

    if (fulfillmentType === "HOME_DELIVERY" && !selectedAddressId) {
      setError(locale === "ar" ? "يرجى اختيار أو إضافة عنوان للتوصيل." : "Please select or add a delivery address.");
      return;
    }
    if (fulfillmentType === "STORE_PICKUP" && !selectedBranchId) {
      setError(locale === "ar" ? "يرجى اختيار فرع للاستلام." : "Please select a store pickup branch.");
      return;
    }
    if (paymentMethod === "INSTALLMENT" && !selectedPlanCode) {
      setError(t.checkoutSelectPlanError);
      return;
    }

    setPlacing(true);
    try {
      const res = await zyntroApi.checkoutOrder(
        {
          fulfillmentType,
          addressId: fulfillmentType === "HOME_DELIVERY" ? selectedAddressId : null,
          pickupBranchId: fulfillmentType === "STORE_PICKUP" ? selectedBranchId : null,
          paymentMethod,
          installmentPlanCode: paymentMethod === "INSTALLMENT" ? selectedPlanCode : null,
          couponCode: cart.couponCode,
          expectedGrandTotal: cart.grandTotal,
          notes: notes.trim() || null,
          clientPlatform: "WEB",
        },
        idempotencyKeyRef.current,
        locale
      );
      if (res.data) {
        idempotencyKeyRef.current = createIdempotencyKey();
        await refreshCart();
        const rawCheckoutUrl = res.data.activePaymentSession?.checkoutUrl;
        if (paymentMethod !== "COD" && rawCheckoutUrl) {
          const safeUrl = sanitizeHref(rawCheckoutUrl, "");
          if (safeUrl.startsWith("/payments/")) {
            router.push(safeUrl);
            return;
          }
          if (safeUrl.startsWith("https://") || (process.env.NODE_ENV !== "production" && safeUrl.startsWith("http://"))) {
            window.location.assign(safeUrl);
            return;
          }
        }
        router.push(`/account/orders/${encodeURIComponent(res.data.id)}?placed=1`);
      }
    } catch (err) {
      if (err instanceof ApiClientError && err.errorCode === "CART_PRICE_CHANGED") {
        setPriceChangedBanner(err.message);
        idempotencyKeyRef.current = createIdempotencyKey();
        await refreshCart({
          fulfillmentType,
          zoneId: activeZoneId,
          pickupBranchId: fulfillmentType === "STORE_PICKUP" ? selectedBranchId : null,
        });
      } else {
        setError(extractErrorMessage(err, "Unable to place order."));
      }
    } finally {
      setPlacing(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6">
        <h1 className="mb-6 text-2xl font-bold tracking-tight">{t.checkoutTitle}</h1>

        {items.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--bg-surface)] p-12 text-center">
            <p className="text-sm text-[var(--text-secondary)]">{t.cartEmptyTitle}</p>
            <Link href="/search" className="mt-4 inline-block">
              <Button>{t.cartContinueShopping}</Button>
            </Link>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="space-y-5 lg:col-span-2">
              {priceChangedBanner && (
                <div className="rounded-[14px] bg-[var(--bg-raised)] p-4 text-sm">
                  <div className="flex items-start gap-2.5">
                    <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
                    <div>
                      <p className="font-bold">{t.checkoutPriceChangedTitle}</p>
                      <p className="mt-1 text-xs text-[var(--text-secondary)]">{priceChangedBanner}</p>
                    </div>
                  </div>
                </div>
              )}

              {error && (
                <div className="rounded-[12px] bg-[var(--bg-surface)] px-4 py-3 text-sm text-[var(--negative)]">
                  {error}
                </div>
              )}

              {/* Fulfillment Method */}
              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5">
                <h2 className="mb-3 text-base font-bold">{t.checkoutFulfillment}</h2>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <button
                    type="button"
                    onClick={() => setFulfillmentType("HOME_DELIVERY")}
                    className={`flex items-center gap-3 rounded-[12px] p-4 text-start transition-colors cursor-pointer ${
                      fulfillmentType === "HOME_DELIVERY"
                        ? "bg-[var(--accent)] text-white"
                        : "bg-[var(--bg-raised)] text-[var(--text-primary)]"
                    }`}
                  >
                    <Truck className="h-5 w-5 shrink-0" />
                    <div>
                      <p className="text-sm font-semibold">{t.checkoutHomeDelivery}</p>
                    </div>
                  </button>
                  <button
                    type="button"
                    onClick={() => setFulfillmentType("STORE_PICKUP")}
                    className={`flex items-center gap-3 rounded-[12px] p-4 text-start transition-colors cursor-pointer ${
                      fulfillmentType === "STORE_PICKUP"
                        ? "bg-[var(--accent)] text-white"
                        : "bg-[var(--bg-raised)] text-[var(--text-primary)]"
                    }`}
                  >
                    <Store className="h-5 w-5 shrink-0" />
                    <div>
                      <p className="text-sm font-semibold">{t.checkoutStorePickup}</p>
                    </div>
                  </button>
                </div>
              </section>

              {/* Address or Pickup Branch */}
              {fulfillmentType === "HOME_DELIVERY" ? (
                <section className="space-y-4 rounded-[16px] bg-[var(--bg-surface)] p-5">
                  <div className="flex items-center justify-between">
                    <h2 className="inline-flex items-center gap-2 text-base font-bold">
                      <MapPin className="h-4 w-4 text-[var(--accent)]" />
                      {t.checkoutSelectAddress}
                    </h2>
                    <button
                      type="button"
                      onClick={() => setShowAddAddress((prev) => !prev)}
                      className="text-xs font-semibold text-[var(--accent)] hover:underline cursor-pointer"
                    >
                      {t.checkoutAddNewAddress}
                    </button>
                  </div>

                  {addresses.length > 0 && (
                    <div className="space-y-2.5">
                      {addresses.map((addr) => {
                        const selected = addr.id === selectedAddressId;
                        return (
                          <button
                            key={addr.id}
                            type="button"
                            onClick={() => setSelectedAddressId(addr.id)}
                            className={`flex w-full items-start justify-between gap-3 rounded-[12px] p-3.5 text-start cursor-pointer transition-colors ${
                              selected
                                ? "bg-[var(--bg-raised)] ring-2 ring-[var(--accent)]"
                                : "bg-[var(--bg-canvas)]"
                            }`}
                          >
                            <div className="space-y-0.5 text-sm">
                              <p className="font-semibold">{addr.label} — {addr.recipientName}</p>
                              <p className="text-xs text-[var(--text-secondary)]">
                                {addr.governorate}{addr.area ? `, ${addr.area}` : ""} — {addr.streetAddress}
                              </p>
                              <p className="text-xs text-[var(--text-muted)]" dir="ltr">{addr.phone}</p>
                            </div>
                            {selected && <CheckCircle2 className="h-5 w-5 shrink-0 text-[var(--accent)]" />}
                          </button>
                        );
                      })}
                    </div>
                  )}

                  {(showAddAddress || addresses.length === 0) && (
                    <AddressBookSection
                      defaultOpenForm
                      onAddressesChanged={(next) => {
                        setAddresses(next);
                        const def = next.find((a) => a.isDefault) ?? next[0];
                        if (def) setSelectedAddressId(def.id);
                      }}
                    />
                  )}
                </section>
              ) : (
                <section className="space-y-3 rounded-[16px] bg-[var(--bg-surface)] p-5">
                  <h2 className="inline-flex items-center gap-2 text-base font-bold">
                    <Store className="h-4 w-4 text-[var(--accent)]" />
                    {t.checkoutSelectBranch}
                  </h2>
                  <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                    {branches.map((branch) => {
                      const disabled = Boolean(cart?.hasHeavyAppliance && !branch.heavyPickupEnabled);
                      const selected = branch.id === selectedBranchId;
                      return (
                        <button
                          key={branch.id}
                          type="button"
                          disabled={disabled}
                          onClick={() => setSelectedBranchId(branch.id)}
                          className={`rounded-[12px] p-3.5 text-start transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed ${
                            selected
                              ? "bg-[var(--bg-raised)] ring-2 ring-[var(--accent)]"
                              : "bg-[var(--bg-canvas)]"
                          }`}
                        >
                          <p className="text-sm font-semibold">{branch.name}</p>
                          <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{branch.address}</p>
                          <p className="mt-1 text-[11px] text-[var(--text-muted)]" dir="ltr">
                            {branch.workingHours}
                          </p>
                          {disabled && (
                            <p className="mt-1 text-[11px] font-medium text-[var(--negative)]">
                              {t.checkoutHeavyBranchDisabled}
                            </p>
                          )}
                        </button>
                      );
                    })}
                  </div>
                </section>
              )}

              {/* Payment Method (COD / Card / Installments) */}
              <section className="space-y-3 rounded-[16px] bg-[var(--bg-surface)] p-5">
                <h2 className="text-base font-bold">{t.checkoutPaymentMethod}</h2>

                <div className="space-y-2.5">
                  <button
                    type="button"
                    onClick={() => setPaymentMethod("COD")}
                    className={`flex w-full items-start gap-3 rounded-[12px] p-4 text-start transition-colors cursor-pointer ${
                      paymentMethod === "COD"
                        ? "bg-[var(--bg-raised)] ring-2 ring-[var(--accent)]"
                        : "bg-[var(--bg-canvas)]"
                    }`}
                  >
                    <Banknote className="mt-0.5 h-5 w-5 shrink-0 text-[var(--accent)]" />
                    <div className="flex-1">
                      <p className="text-sm font-semibold">{t.checkoutCodTitle}</p>
                      <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{t.checkoutCodDesc}</p>
                    </div>
                    {paymentMethod === "COD" && (
                      <CheckCircle2 className="h-5 w-5 shrink-0 text-[var(--accent)]" />
                    )}
                  </button>

                  <button
                    type="button"
                    onClick={() => setPaymentMethod("CARD")}
                    className={`flex w-full items-start gap-3 rounded-[12px] p-4 text-start transition-colors cursor-pointer ${
                      paymentMethod === "CARD"
                        ? "bg-[var(--bg-raised)] ring-2 ring-[var(--accent)]"
                        : "bg-[var(--bg-canvas)]"
                    }`}
                  >
                    <CreditCard className="mt-0.5 h-5 w-5 shrink-0 text-[var(--accent)]" />
                    <div className="flex-1">
                      <p className="text-sm font-semibold">{t.checkoutCardTitle}</p>
                      <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{t.checkoutCardDesc}</p>
                    </div>
                    {paymentMethod === "CARD" && (
                      <CheckCircle2 className="h-5 w-5 shrink-0 text-[var(--accent)]" />
                    )}
                  </button>

                  <button
                    type="button"
                    onClick={() => setPaymentMethod("INSTALLMENT")}
                    className={`flex w-full items-start gap-3 rounded-[12px] p-4 text-start transition-colors cursor-pointer ${
                      paymentMethod === "INSTALLMENT"
                        ? "bg-[var(--bg-raised)] ring-2 ring-[var(--accent)]"
                        : "bg-[var(--bg-canvas)]"
                    }`}
                  >
                    <CalendarClock className="mt-0.5 h-5 w-5 shrink-0 text-[var(--accent)]" />
                    <div className="flex-1">
                      <p className="text-sm font-semibold">{t.checkoutInstallmentTitle}</p>
                      <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{t.checkoutInstallmentDesc}</p>
                    </div>
                    {paymentMethod === "INSTALLMENT" && (
                      <CheckCircle2 className="h-5 w-5 shrink-0 text-[var(--accent)]" />
                    )}
                  </button>
                </div>

                {paymentMethod === "INSTALLMENT" && (
                  <div className="rounded-[12px] bg-[var(--bg-raised)] p-4 space-y-2.5">
                    <p className="text-xs font-bold text-[var(--text-primary)]">{t.checkoutSelectPlan}</p>
                    {loadingPlans ? (
                      <p className="text-xs text-[var(--text-secondary)]">...</p>
                    ) : installmentPlans.length === 0 ? (
                      <p className="text-xs text-[var(--negative)]">{t.checkoutNoEligiblePlans}</p>
                    ) : (
                      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 max-h-64 overflow-y-auto pe-1">
                        {installmentPlans.map((plan) => {
                          const active = plan.planCode === selectedPlanCode;
                          return (
                            <button
                              key={plan.planCode}
                              type="button"
                              onClick={() => setSelectedPlanCode(plan.planCode)}
                              className={`flex items-center justify-between gap-2 rounded-[10px] p-3 text-start text-xs cursor-pointer transition-colors ${
                                active
                                  ? "bg-[var(--bg-surface)] ring-2 ring-[var(--accent)]"
                                  : "bg-[var(--bg-canvas)]"
                              }`}
                            >
                              <div className="min-w-0">
                                <p className="font-bold truncate">{plan.providerName}</p>
                                <p className="font-mono-tabular text-[11px] text-[var(--text-muted)]" dir="ltr">
                                  {plan.tenureMonths}m ·{" "}
                                  {plan.zeroInterest
                                    ? t.installmentZeroBadge
                                    : `${formatNumber(plan.annualInterestRate, 1)}% APR`}
                                </p>
                              </div>
                              <span className="font-mono-tabular shrink-0 font-bold text-[var(--accent)]" dir="ltr">
                                {formatNumber(plan.monthlyAmount, 2)} {t.installmentPerMonth}
                              </span>
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </div>
                )}
              </section>

              {/* Notes */}
              <section className="rounded-[16px] bg-[var(--bg-surface)] p-5">
                <label className="mb-2 block text-sm font-bold">{t.checkoutNotesLabel}</label>
                <textarea
                  rows={2}
                  maxLength={500}
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder={t.checkoutNotesPlaceholder}
                  className="w-full rounded-[12px] bg-[var(--bg-raised)] p-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
                />
              </section>
            </div>

            {/* Order Summary */}
            <aside className="h-fit space-y-4 rounded-[16px] bg-[var(--bg-surface)] p-5">
              <h2 className="text-base font-bold">{t.orderItemsTitle}</h2>
              <div className="space-y-2.5 max-h-60 overflow-y-auto">
                {items.map((item) => (
                  <div key={item.sku} className="flex items-center justify-between gap-2 text-xs">
                    <span className="truncate">
                      <span className="font-mono-tabular font-semibold" dir="ltr">{item.quantity}×</span>{" "}
                      {item.title}
                    </span>
                    <span className="font-mono-tabular shrink-0 font-semibold" dir="ltr">
                      {formatPrice(item.lineTotal)} {t.currency}
                    </span>
                  </div>
                ))}
              </div>

              <div className="space-y-2 border-t border-[var(--border-hairline)] pt-4 text-sm">
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartSubtotal}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {formatPrice(cart?.subtotal ?? 0)} {t.currency}
                  </span>
                </div>
                {(cart?.discountTotal ?? 0) > 0 && (
                  <div className="flex justify-between text-[var(--positive)]">
                    <span>{t.cartDiscount}</span>
                    <span className="font-mono-tabular" dir="ltr">
                      -{formatPrice(cart?.discountTotal ?? 0)} {t.currency}
                    </span>
                  </div>
                )}
                <div className="flex justify-between">
                  <span className="text-[var(--text-secondary)]">{t.cartShipping}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {cart?.freeShipping
                      ? t.freeDeliveryBadge
                      : `${formatPrice(cart?.shippingFee ?? 0)} ${t.currency}`}
                  </span>
                </div>
                {cart?.estimatedDeliveryText && (
                  <p className="text-xs text-[var(--text-secondary)]">{cart.estimatedDeliveryText}</p>
                )}
                <div className="flex justify-between border-t border-[var(--border-hairline)] pt-3 text-base font-bold">
                  <span>{t.cartTotal}</span>
                  <span className="font-mono-tabular" dir="ltr">
                    {formatPrice(cart?.grandTotal ?? 0)} {t.currency}
                  </span>
                </div>
              </div>

              <Button
                className="w-full"
                size="lg"
                disabled={placing || !cart?.deliveryAvailable}
                onClick={() => void handlePlaceOrder()}
              >
                {placing
                  ? t.checkoutPlacingOrder
                  : priceChangedBanner
                    ? t.checkoutReviewAndConfirm
                    : t.checkoutPlaceOrder}
              </Button>
            </aside>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
