"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Mail, Smartphone, Lock, ArrowRight, RefreshCw } from "lucide-react";
import { AuthShell, inputClassName } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/Button";
import { ApiClientError, extractErrorMessage, zyntroApi } from "@/lib/api";
import { useApp } from "@/context/AppContext";

export default function LoginPage() {
  const router = useRouter();
  const { setSession } = useApp();

  const [tab, setTab] = useState<"email" | "otp">("email");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [phone, setPhone] = useState("");
  const [otpCode, setOtpCode] = useState("");
  const [otpSent, setOtpSent] = useState(false);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [needsVerification, setNeedsVerification] = useState(false);

  async function handleEmailLogin(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setInfo(null);
    setNeedsVerification(false);
    setLoading(true);
    try {
      const res = await zyntroApi.login({ email, password });
      if (res.data) {
        setSession(res.data.user);
        router.push("/account");
      }
    } catch (err) {
      if (err instanceof ApiClientError && err.errorCode === "EMAIL_NOT_VERIFIED") {
        setNeedsVerification(true);
      }
      setError(extractErrorMessage(err, "Sign in failed."));
    } finally {
      setLoading(false);
    }
  }

  async function handleResendEmail() {
    setError(null);
    setLoading(true);
    try {
      await zyntroApi.resendVerificationEmail(email);
      setInfo(
        process.env.NODE_ENV === "development"
          ? "Verification link sent. Check your inbox (or Mailpit in local dev)."
          : "Verification link sent. Please check your inbox."
      );
      setNeedsVerification(false);
    } catch (err) {
      setError(extractErrorMessage(err, "Could not resend email."));
    } finally {
      setLoading(false);
    }
  }

  async function handleSendOtp() {
    setError(null);
    setInfo(null);
    setLoading(true);
    try {
      await zyntroApi.sendLoginOtp(phone);
      setOtpSent(true);
      setInfo(
        process.env.NODE_ENV === "development"
          ? "6-digit OTP dispatched via SMS (check Spring Boot Mock SMS log locally)."
          : "A 6-digit verification code has been sent via SMS."
      );
    } catch (err) {
      setError(extractErrorMessage(err, "Could not send OTP."));
    } finally {
      setLoading(false);
    }
  }

  async function handleVerifyOtp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await zyntroApi.verifyLoginOtp(phone, otpCode);
      if (res.data) {
        setSession(res.data.user);
        router.push("/account");
      }
    } catch (err) {
      setError(extractErrorMessage(err, "Invalid OTP code."));
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthShell
      title="Sign in to Zyntro"
      subtitle="Use your verified email or a 6-digit SMS code."
    >
      {/* Mode Switcher */}
      <div className="grid grid-cols-2 gap-1 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] p-1">
        <button
          type="button"
          onClick={() => { setTab("email"); setError(null); setInfo(null); }}
          className={`flex items-center justify-center gap-2 rounded-[8px] py-1.5 text-xs font-medium cursor-pointer transition-[color,background-color,border-color] duration-150 ${
            tab === "email"
              ? "bg-[var(--bg-surface)] text-[var(--text-primary)] border border-[var(--border-hairline)] shadow-[var(--shadow-sm)]"
              : "text-[var(--text-muted)] border border-transparent hover:text-[var(--text-secondary)]"
          }`}
        >
          <Mail
            className={`h-4 w-4 ${tab === "email" ? "text-[var(--text-secondary)]" : "text-[var(--text-muted)]"}`}
            strokeWidth={1.5}
          />
          <span>Email &amp; password</span>
        </button>
        <button
          type="button"
          onClick={() => { setTab("otp"); setError(null); setInfo(null); }}
          className={`flex items-center justify-center gap-2 rounded-[8px] py-1.5 text-xs font-medium cursor-pointer transition-[color,background-color,border-color] duration-150 ${
            tab === "otp"
              ? "bg-[var(--bg-surface)] text-[var(--text-primary)] border border-[var(--border-hairline)] shadow-[var(--shadow-sm)]"
              : "text-[var(--text-muted)] border border-transparent hover:text-[var(--text-secondary)]"
          }`}
        >
          <Smartphone
            className={`h-4 w-4 ${tab === "otp" ? "text-[var(--text-secondary)]" : "text-[var(--text-muted)]"}`}
            strokeWidth={1.5}
          />
          <span>Phone SMS OTP</span>
        </button>
      </div>

      {error && (
        <div className="mt-4 rounded-[8px] border border-red-500/20 bg-red-500/10 p-3 text-xs font-medium text-[var(--negative)]">
          <p>{error}</p>
          {needsVerification && (
            <button
              type="button"
              onClick={handleResendEmail}
              className="mt-2 inline-flex items-center gap-1.5 font-medium text-[var(--accent)] hover:underline cursor-pointer"
            >
              <RefreshCw className="h-4 w-4 text-[var(--text-secondary)]" strokeWidth={1.5} />
              <span>Resend verification email</span>
            </button>
          )}
        </div>
      )}

      {info && (
        <div className="mt-4 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--accent-soft)] p-3 text-xs font-medium text-[var(--accent)]">
          {info}
        </div>
      )}

      {tab === "email" ? (
        <form onSubmit={handleEmailLogin} className="mt-5 space-y-4">
          <div>
            <label htmlFor="login-email" className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Email address</label>
            <input
              id="login-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              className={inputClassName}
            />
          </div>
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label htmlFor="login-password" className="block text-xs font-medium text-[var(--text-secondary)]">Password</label>
              <Link href="/forgot-password" className="text-xs font-medium text-[var(--accent)] hover:underline">
                Forgot password?
              </Link>
            </div>
            <div className="relative">
              <input
                id="login-password"
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className={`${inputClassName} pe-9`}
              />
              <Lock
                className="pointer-events-none absolute end-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[var(--text-muted)]"
                strokeWidth={1.5}
              />
            </div>
          </div>

          <Button type="submit" disabled={loading} className="w-full" size="lg">
            <span>{loading ? "Signing in..." : "Sign in"}</span>
            <ArrowRight className="h-4 w-4" strokeWidth={1.5} />
          </Button>
        </form>
      ) : (
        <form onSubmit={handleVerifyOtp} className="mt-5 space-y-4">
          <div>
            <label htmlFor="login-phone" className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">
              Mobile number (Egypt 010... or E.164)
            </label>
            <div className="flex gap-2">
              <input
                id="login-phone"
                type="tel"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="0100 123 4567"
                className={inputClassName}
              />
              <Button
                type="button"
                variant="outline"
                onClick={handleSendOtp}
                disabled={loading || !phone}
                className="h-10 shrink-0"
              >
                {otpSent ? "Resend" : "Send OTP"}
              </Button>
            </div>
          </div>

          <div>
            <label htmlFor="login-otp" className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">6-digit SMS code</label>
            <input
              id="login-otp"
              type="text"
              inputMode="numeric"
              maxLength={6}
              required
              value={otpCode}
              onChange={(e) => setOtpCode(e.target.value)}
              placeholder="123456"
              className={`${inputClassName} font-mono-tabular tracking-[0.25em] text-center text-base font-medium`}
            />
          </div>

          <Button type="submit" disabled={loading || otpCode.length !== 6} className="w-full" size="lg">
            <span>{loading ? "Verifying..." : "Verify & sign in"}</span>
            <ArrowRight className="h-4 w-4" strokeWidth={1.5} />
          </Button>
        </form>
      )}

      <p className="mt-6 text-center text-xs text-[var(--text-secondary)]">
        New to Zyntro?{" "}
        <Link href="/register" className="font-medium text-[var(--accent)] hover:underline">
          Create an account
        </Link>
      </p>
    </AuthShell>
  );
}
