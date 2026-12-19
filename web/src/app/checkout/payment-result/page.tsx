"use client";

import React, { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { CheckCircle2, AlertTriangle, Clock, XCircle, RefreshCw } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { OrderPaymentStatusDto, extractErrorMessage, zyntroApi } from "@/lib/api";
import { formatNumber } from "@/lib/format";
import { navigateToPaymentCheckout } from "@/components/payment/paymentNavigation";

const MAX_POLLS = 10;
const POLL_INTERVAL_MS = 2000;

function PaymentResultContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const orderId = searchParams.get("orderId");
  const { t, locale, user, authReady } = useApp();

  const [statusData, setStatusData] = useState<OrderPaymentStatusDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!authReady || !user || !orderId) return;
    let cancelled = false;
    let pollCount = 0;
    let timeoutId: number | null = null;
    const controller = new AbortController();

    const fetchStatus = async () => {
      try {
        const res = await zyntroApi.getOrderPaymentStatus(orderId, locale, {
          signal: controller.signal,
        });
        if (cancelled || controller.signal.aborted) return;
        const data = res.data ?? null;
        setStatusData(data);
        setLoading(false);

        const isTerminal =
          data?.paymentStatus === "PAID" ||
          data?.orderStatus === "CONFIRMED" ||
          data?.orderStatus === "PAYMENT_EXPIRED" ||
          data?.orderStatus === "PAID_OUT_OF_STOCK" ||
          data?.paymentStatus === "FAILED" ||
          data?.paymentStatus === "REFUND_REQUIRED";

        if (!isTerminal && pollCount < MAX_POLLS) {
          pollCount += 1;
          timeoutId = window.setTimeout(() => {
            void fetchStatus();
          }, POLL_INTERVAL_MS);
        }
      } catch (err) {
        if (cancelled || controller.signal.aborted) return;
        setError(extractErrorMessage(err, "Unable to verify payment status."));
        setLoading(false);
      }
    };

    setLoading(true);
    void fetchStatus();

    return () => {
      cancelled = true;
      controller.abort();
      if (timeoutId !== null) window.clearTimeout(timeoutId);
    };
  }, [authReady, user, orderId, locale]);

  const handleRetry = async () => {
    if (!orderId || retrying) return;
    setRetrying(true);
    setError(null);
    try {
      const res = await zyntroApi.payOrder(orderId, locale, "WEB");
      const rawUrl = res.data?.activePaymentSession?.checkoutUrl;
      if (navigateToPaymentCheckout(rawUrl, router)) {
        return;
      }
      setError("Payment session URL is unavailable.");
    } catch (err) {
      setError(extractErrorMessage(err, "Unable to restart payment."));
    } finally {
      setRetrying(false);
    }
  };

  if (!orderId) {
    return (
      <div className="rounded-[18px] bg-[var(--bg-surface)] p-8 text-center text-sm text-[var(--text-secondary)]">
        Missing order reference.
      </div>
    );
  }

  if (authReady && !user) {
    return (
      <div className="rounded-[18px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
        <p className="text-sm text-[var(--text-secondary)]">
          {locale === "ar" ? "سجّل الدخول لعرض حالة الدفع." : "Please sign in to view your payment status."}
        </p>
        <Link href="/login" className="inline-block">
          <Button size="lg">{t.loginRegister}</Button>
        </Link>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="rounded-[18px] bg-[var(--bg-surface)] p-10 text-center space-y-3">
        <RefreshCw className="mx-auto h-8 w-8 animate-spin text-[var(--accent)]" />
        <p className="text-sm text-[var(--text-secondary)]">{t.paymentResultChecking}</p>
      </div>
    );
  }

  if (error && !statusData) {
    return (
      <div className="rounded-[18px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
        <XCircle className="mx-auto h-10 w-10 text-[var(--negative)]" />
        <p className="text-sm text-[var(--negative)]">{error}</p>
        <Link href={`/account/orders/${encodeURIComponent(orderId)}`} className="inline-block">
          <Button variant="secondary">{t.paymentViewOrderBtn}</Button>
        </Link>
      </div>
    );
  }

  if (!statusData) return null;

  const isPaidOutOfStock = statusData.orderStatus === "PAID_OUT_OF_STOCK";
  const isPaid = !isPaidOutOfStock && (statusData.paymentStatus === "PAID" || statusData.orderStatus === "CONFIRMED");
  const isExpired = statusData.orderStatus === "PAYMENT_EXPIRED" || statusData.paymentStatus === "EXPIRED";

  return (
    <div className="rounded-[18px] bg-[var(--bg-surface)] p-7 space-y-5 text-center">
      {isPaid ? (
        <>
          <CheckCircle2 className="mx-auto h-12 w-12 text-[var(--positive)]" />
          <div className="space-y-1">
            <h1 className="text-xl font-bold">{t.paymentResultPaidTitle}</h1>
            <p className="text-sm text-[var(--text-secondary)]">{t.paymentResultPaidDesc}</p>
          </div>
        </>
      ) : isPaidOutOfStock ? (
        <>
          <AlertTriangle className="mx-auto h-12 w-12 text-amber-500" />
          <div className="space-y-1">
            <h1 className="text-xl font-bold">{t.paymentResultOutOfStockTitle}</h1>
            <p className="text-sm text-[var(--text-secondary)]">{t.paymentResultOutOfStockDesc}</p>
          </div>
        </>
      ) : isExpired ? (
        <>
          <Clock className="mx-auto h-12 w-12 text-[var(--text-muted)]" />
          <div className="space-y-1">
            <h1 className="text-xl font-bold">{t.paymentResultExpiredTitle}</h1>
            <p className="text-sm text-[var(--text-secondary)]">{t.paymentResultExpiredDesc}</p>
          </div>
        </>
      ) : (
        <>
          <XCircle className="mx-auto h-12 w-12 text-[var(--negative)]" />
          <div className="space-y-1">
            <h1 className="text-xl font-bold">{t.paymentResultFailedTitle}</h1>
            <p className="text-sm text-[var(--text-secondary)]">
              {statusData.latestFailureMessage || t.paymentResultFailedDesc}
            </p>
          </div>
        </>
      )}

      <div className="rounded-[14px] bg-[var(--bg-raised)] p-4 text-sm space-y-2 text-start">
        <div className="flex justify-between">
          <span className="text-[var(--text-secondary)]">{t.orderNumberLabel}</span>
          <span className="font-mono-tabular font-bold" dir="ltr">
            {statusData.orderNumber}
          </span>
        </div>
        <div className="flex justify-between">
          <span className="text-[var(--text-secondary)]">{t.cartTotal}</span>
          <span className="font-mono-tabular font-bold" dir="ltr">
            {formatNumber(statusData.grandTotal, 2)} {statusData.currency}
          </span>
        </div>
      </div>

      {error && (
        <p className="text-xs text-[var(--negative)]">{error}</p>
      )}

      <div className="flex flex-col sm:flex-row gap-3 justify-center">
        {statusData.canRetryPayment && (
          <Button size="lg" disabled={retrying} onClick={() => void handleRetry()}>
            {t.paymentRetryBtn}
          </Button>
        )}
        <Link href={`/account/orders/${encodeURIComponent(statusData.orderId)}`}>
          <Button size="lg" variant={statusData.canRetryPayment ? "secondary" : "primary"} className="w-full sm:w-auto">
            {t.paymentViewOrderBtn}
          </Button>
        </Link>
      </div>
    </div>
  );
}

export default function PaymentResultPage() {
  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-lg flex-1 px-4 py-10 sm:px-6">
        <Suspense
          fallback={
            <div className="rounded-[18px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
              ...
            </div>
          }
        >
          <PaymentResultContent />
        </Suspense>
      </main>
      <Footer />
    </div>
  );
}
