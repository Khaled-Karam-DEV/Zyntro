"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ShieldCheck, ShieldAlert, LogOut, Smartphone, Layers, Package, Heart, Trash2 } from "lucide-react";
import { AuthShell, inputClassName } from "@/components/auth/AuthShell";
import { AddressBookSection } from "@/components/account/AddressBookSection";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { useApp } from "@/context/AppContext";
import { ApiClientError, extractErrorMessage, zyntroApi } from "@/lib/api";

export default function AccountPage() {
  const router = useRouter();
  const { t, user, setSession, clearSession } = useApp();
  const [phone, setPhone] = useState(user?.phone ?? "");
  const [code, setCode] = useState("");
  const [otpSent, setOtpSent] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);
  const [deletingAccount, setDeletingAccount] = useState(false);

  useEffect(() => {
    zyntroApi
      .getProfile()
      .then((res) => {
        if (res.data) {
          setSession(res.data);
          if (res.data.phone) setPhone(res.data.phone);
        }
      })
      .catch((err) => {
        if (err instanceof ApiClientError && err.status === 401) {
          clearSession();
        }
      });
  }, [setSession, clearSession]);

  if (!user) {
    return (
      <AuthShell title="My account" subtitle="Sign in to view verification status and manage your profile.">
        <Link href="/login" className="block">
          <Button className="w-full" size="lg">Sign in or register</Button>
        </Link>
      </AuthShell>
    );
  }

  async function sendOtp() {
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      await zyntroApi.sendPhoneVerificationOtp(phone);
      setOtpSent(true);
      setStatusMsg(
        process.env.NODE_ENV === "development"
          ? "6-digit OTP sent. Check Spring Boot Mock SMS log."
          : "A 6-digit verification code has been sent to your phone."
      );
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, "Failed to send OTP."));
    }
  }

  async function verifyOtp(e: React.FormEvent) {
    e.preventDefault();
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      const res = await zyntroApi.verifyPhoneOtp(phone, code);
      if (res.data) {
        setSession(res.data);
        setStatusMsg("Phone number verified.");
        setCode("");
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, "OTP verification failed."));
    }
  }

  return (
    <AuthShell title={user.fullName} subtitle={user.email}>
      <div className="space-y-5">
        <div className="flex flex-wrap gap-2">
          <Badge variant={user.emailVerified ? "positive" : "negative"}>
            {user.emailVerified ? (
              <ShieldCheck className="h-4 w-4 me-1.5 text-[var(--positive)]" strokeWidth={1.5} />
            ) : (
              <ShieldAlert className="h-4 w-4 me-1.5 text-[var(--negative)]" strokeWidth={1.5} />
            )}
            {user.emailVerified ? "Email verified" : "Email unverified"}
          </Badge>
          <Badge variant={user.phoneVerified ? "positive" : "neutral"}>
            <Smartphone
              className={`h-4 w-4 me-1.5 ${user.phoneVerified ? "text-[var(--positive)]" : "text-[var(--text-muted)]"}`}
              strokeWidth={1.5}
            />
            {user.phoneVerified ? `Phone verified (${user.phone})` : "Phone unverified"}
          </Badge>
        </div>

        {statusMsg && (
          <div className="rounded-[8px] border border-emerald-500/20 bg-emerald-500/10 p-3 text-xs font-medium text-[var(--positive)]">
            {statusMsg}
          </div>
        )}
        {errorMsg && (
          <div className="rounded-[8px] border border-red-500/20 bg-red-500/10 p-3 text-xs font-medium text-[var(--negative)]">
            {errorMsg}
          </div>
        )}

        {!user.phoneVerified && (
          <form
            onSubmit={verifyOtp}
            className="space-y-3 rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4"
          >
            <p className="text-xs font-medium text-[var(--text-primary)]">Verify mobile number via SMS OTP</p>
            <div className="flex gap-2">
              <input
                type="tel"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="0100 123 4567"
                className={inputClassName}
              />
              <Button type="button" variant="outline" onClick={sendOtp} className="h-10 shrink-0">
                {otpSent ? "Resend" : "Send OTP"}
              </Button>
            </div>
            {otpSent && (
              <div className="flex gap-2">
                <input
                  type="text"
                  maxLength={6}
                  required
                  value={code}
                  onChange={(e) => setCode(e.target.value)}
                  placeholder="6-digit code"
                  className={`${inputClassName} font-mono-tabular`}
                />
                <Button type="submit" className="h-10 shrink-0">Verify</Button>
              </div>
            )}
          </form>
        )}

        <div className="grid grid-cols-2 gap-2.5">
          <Link href="/account/orders" className="block">
            <Button variant="secondary" className="w-full">
              <Package className="h-4 w-4 text-[var(--accent)]" strokeWidth={1.5} />
              <span>{t.ordersTitle}</span>
            </Button>
          </Link>
          <Link href="/wishlist" className="block">
            <Button variant="secondary" className="w-full">
              <Heart className="h-4 w-4 text-[var(--accent)]" strokeWidth={1.5} />
              <span>{t.wishlistTitle}</span>
            </Button>
          </Link>
        </div>

        <AddressBookSection />

        {(user.role === "SUPPORT" || user.role === "CATALOG_MANAGER" || user.role === "SUPER_ADMIN") && (
          <Link href="/admin" className="block">
            <Button variant="secondary" className="w-full">
              <Layers className="h-4 w-4 text-[var(--accent)]" strokeWidth={1.5} />
              <span>{t.adminPortalTitle}</span>
            </Button>
          </Link>
        )}

        <Button
          variant="outline"
          className="w-full"
          onClick={async () => {
            await zyntroApi.logout().catch(() => {});
            clearSession();
          }}
        >
          <LogOut className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
          <span>Sign out</span>
        </Button>

        <div className="space-y-3 rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-sm font-medium text-[var(--text-primary)]">{t.deleteAccountTitle}</p>
              <p className="mt-1 text-xs leading-relaxed text-[var(--text-secondary)]">
                {t.deleteAccountDesc}
              </p>
            </div>
            <Trash2 className="h-4 w-4 shrink-0 text-[var(--negative)]" strokeWidth={1.5} />
          </div>

          {!confirmDeleteOpen ? (
            <Button
              type="button"
              variant="outline"
              className="w-full border-red-500/30 text-[var(--negative)] hover:bg-red-500/10"
              onClick={() => {
                setErrorMsg(null);
                setConfirmDeleteOpen(true);
              }}
            >
              {t.deleteAccountBtn}
            </Button>
          ) : (
            <div className="space-y-2.5 rounded-[10px] border border-red-500/25 bg-red-500/5 p-3">
              <p className="text-xs font-medium text-[var(--text-primary)]">{t.deleteAccountConfirmTitle}</p>
              <p className="text-xs text-[var(--text-secondary)]">{t.deleteAccountConfirmBody}</p>
              <div className="flex gap-2">
                <Button
                  type="button"
                  variant="outline"
                  className="flex-1"
                  disabled={deletingAccount}
                  onClick={() => setConfirmDeleteOpen(false)}
                >
                  {t.deleteAccountCancelBtn}
                </Button>
                <Button
                  type="button"
                  className="flex-1 bg-[var(--negative)] text-white hover:opacity-90"
                  disabled={deletingAccount}
                  onClick={async () => {
                    setErrorMsg(null);
                    setDeletingAccount(true);
                    try {
                      await zyntroApi.deleteAccount();
                      clearSession();
                      router.push("/");
                    } catch (err) {
                      setErrorMsg(extractErrorMessage(err, t.deleteAccountError));
                      setDeletingAccount(false);
                    }
                  }}
                >
                  {t.deleteAccountConfirmBtn}
                </Button>
              </div>
            </div>
          )}
        </div>

        <div className="flex items-center justify-center gap-4 pt-1 text-xs text-[var(--text-muted)]">
          <Link href="/privacy" className="hover:text-[var(--text-primary)] transition-colors">
            {t.privacyPolicy}
          </Link>
          <span>•</span>
          <Link href="/terms" className="hover:text-[var(--text-primary)] transition-colors">
            {t.termsOfService}
          </Link>
        </div>
      </div>
    </AuthShell>
  );
}
