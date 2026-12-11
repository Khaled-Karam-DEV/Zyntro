"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { ShieldCheck, ShieldAlert, LogOut, Smartphone } from "lucide-react";
import { AuthShell, inputClassName } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { useApp } from "@/context/AppContext";
import { ApiClientError, zyntroApi } from "@/lib/api";

export default function AccountPage() {
  const { accessToken, user, setSession, clearSession } = useApp();
  const [phone, setPhone] = useState(user?.phone ?? "");
  const [code, setCode] = useState("");
  const [otpSent, setOtpSent] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!accessToken) return;
    zyntroApi
      .getProfile(accessToken)
      .then((res) => {
        if (res.data) {
          setSession(accessToken, res.data);
          if (res.data.phone) setPhone(res.data.phone);
        }
      })
      .catch((err) => {
        if (err instanceof ApiClientError && err.status === 401) {
          clearSession();
        }
      });
  }, [accessToken, setSession, clearSession]);

  if (!accessToken || !user) {
    return (
      <AuthShell title="My account" subtitle="Sign in to view verification status and manage your profile.">
        <Link href="/login" className="block">
          <Button className="w-full" size="lg">Sign in or register</Button>
        </Link>
      </AuthShell>
    );
  }

  async function sendOtp() {
    if (!accessToken) return;
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      await zyntroApi.sendPhoneVerificationOtp(accessToken, phone);
      setOtpSent(true);
      setStatusMsg("6-digit OTP sent. Check Spring Boot Mock SMS log.");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Failed to send OTP.");
    }
  }

  async function verifyOtp(e: React.FormEvent) {
    e.preventDefault();
    if (!accessToken) return;
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      const res = await zyntroApi.verifyPhoneOtp(accessToken, phone, code);
      if (res.data) {
        setSession(accessToken, res.data);
        setStatusMsg("Phone number verified.");
        setCode("");
      }
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "OTP verification failed.");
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

        <Button
          variant="outline"
          className="w-full"
          onClick={async () => {
            await zyntroApi.logout(accessToken).catch(() => {});
            clearSession();
          }}
        >
          <LogOut className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
          <span>Sign out</span>
        </Button>
      </div>
    </AuthShell>
  );
}
