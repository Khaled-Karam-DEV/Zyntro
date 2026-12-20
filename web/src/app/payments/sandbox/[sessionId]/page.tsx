"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { ShieldCheck, XCircle, Clock, CreditCard } from "lucide-react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import {
  ApiClientError,
  SandboxSessionDetailDto,
  extractErrorMessage,
  zyntroApi,
} from "@/lib/api";
import { formatNumber, sanitizeHref } from "@/lib/format";
import { useReservationCountdown } from "@/components/payment/useReservationCountdown";

export default function SandboxPaymentPage() {
  const params = useParams<{ sessionId: string }>();
  const router = useRouter();
  const { t, locale, user, authReady } = useApp();

  const [session, setSession] = useState<SandboxSessionDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const countdown = useReservationCountdown(session?.expiresAt);

  useEffect(() => {
    if (!authReady || !user || !params?.sessionId) return;
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    zyntroApi
      .getSandboxSession(params.sessionId, locale, { signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted) {
          setSession(res.data ?? null);
        }
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        if (err instanceof ApiClientError && err.errorCode === "SANDBOX_DISABLED") {
          setError(t.sandboxDisabled);
        } else {
          setError(extractErrorMessage(err, t.loadPaymentSessionError));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [authReady, user, params?.sessionId, locale, t.sandboxDisabled, t.loadPaymentSessionError]);

  const handleComplete = async (outcome: "SUCCESS" | "FAILED") => {
    if (!session || submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      const res = await zyntroApi.completeSandboxSession(
        session.sessionId,
        outcome,
        outcome === "FAILED" ? "3DS authentication declined by cardholder (sandbox)" : null
      );
      const fallbackUrl = `/checkout/payment-result?orderId=${encodeURIComponent(session.orderId)}`;
      const target = sanitizeHref(res.data?.returnUrl ?? session.returnUrl, fallbackUrl);
      router.push(target);
    } catch (err) {
      setError(extractErrorMessage(err, t.paymentSimulationFailedError));
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto w-full max-w-lg flex-1 px-4 py-10 sm:px-6">
        {authReady && !user ? (
          <div className="rounded-[18px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
            <p className="text-sm text-[var(--text-secondary)]">
              {t.signInToPaymentSessionPrompt}
            </p>
            <Link href="/login" className="inline-block">
              <Button size="lg">{t.loginRegister}</Button>
            </Link>
          </div>
        ) : loading ? (
          <div className="rounded-[18px] bg-[var(--bg-surface)] p-10 text-center text-sm text-[var(--text-secondary)]">
            ...
          </div>
        ) : error && !session ? (
          <div className="rounded-[18px] bg-[var(--bg-surface)] p-8 text-center space-y-4">
            <XCircle className="mx-auto h-10 w-10 text-[var(--negative)]" />
            <p className="text-sm text-[var(--negative)]">{error}</p>
          </div>
        ) : session ? (
          <div className="rounded-[18px] bg-[var(--bg-surface)] p-6 space-y-6">
            <div className="flex items-start gap-3">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-[12px] bg-[var(--bg-raised)] text-[var(--accent)]">
                <CreditCard className="h-5 w-5" />
              </div>
              <div>
                <h1 className="text-lg font-bold">{t.sandboxTitle}</h1>
                <p className="mt-0.5 text-xs text-[var(--text-secondary)]">{t.sandboxSubtitle}</p>
              </div>
            </div>

            <div className="rounded-[14px] bg-[var(--bg-raised)] p-4 space-y-2.5 text-sm">
              <div className="flex justify-between">
                <span className="text-[var(--text-secondary)]">{t.sandboxOrderLabel}</span>
                <span className="font-mono-tabular font-bold">
                  <bdi dir="ltr">{session.orderNumber}</bdi>
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-[var(--text-secondary)]">{t.sandboxAmountLabel}</span>
                <span className="font-mono-tabular text-base font-bold text-[var(--accent)]" dir="ltr">
                  {formatNumber(session.amount, 2)} {session.currency}
                </span>
              </div>
              {session.installmentProviderName && session.tenureMonths && session.monthlyAmount != null && (
                <div className="flex justify-between text-xs border-t border-[var(--border-hairline)] pt-2">
                  <span className="text-[var(--text-secondary)]">
                    {session.installmentProviderName} (<bdi dir="ltr">{session.tenureMonths}{t.installmentTenureSuffix}</bdi>)
                  </span>
                  <span className="font-mono-tabular font-semibold" dir="ltr">
                    {formatNumber(session.monthlyAmount, 2)} {t.installmentPerMonth}
                  </span>
                </div>
              )}
              <div className="flex items-center justify-between border-t border-[var(--border-hairline)] pt-2 text-xs">
                <span className="inline-flex items-center gap-1.5 text-[var(--text-secondary)]">
                  <Clock className="h-3.5 w-3.5 text-[var(--accent)]" />
                  {countdown.expired ? t.sandboxExpired : t.sandboxExpiresIn}
                </span>
                <span
                  className={`font-mono-tabular font-bold ${
                    countdown.expired ? "text-[var(--negative)]" : "text-[var(--text-primary)]"
                  }`}
                  dir="ltr"
                >
                  {countdown.formatted}
                </span>
              </div>
            </div>

            {error && (
              <div className="rounded-[12px] bg-[var(--bg-raised)] px-4 py-3 text-xs text-[var(--negative)]">
                {error}
              </div>
            )}

            <div className="space-y-2.5">
              <Button
                size="lg"
                className="w-full"
                disabled={submitting || countdown.expired}
                onClick={() => void handleComplete("SUCCESS")}
              >
                <ShieldCheck className="h-4 w-4" />
                {submitting ? t.sandboxProcessing : t.sandboxApproveBtn}
              </Button>
              <Button
                size="lg"
                variant="secondary"
                className="w-full text-[var(--negative)]"
                disabled={submitting || countdown.expired}
                onClick={() => void handleComplete("FAILED")}
              >
                <XCircle className="h-4 w-4" />
                {t.sandboxDeclineBtn}
              </Button>
            </div>
          </div>
        ) : null}
      </main>
      <Footer />
    </div>
  );
}
