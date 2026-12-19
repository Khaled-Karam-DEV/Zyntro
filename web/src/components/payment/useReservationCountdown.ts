"use client";

import { useEffect, useState } from "react";

export function useReservationCountdown(expiresAt: string | null | undefined): {
  remainingSeconds: number;
  formatted: string;
  expired: boolean;
} {
  const [remainingSeconds, setRemainingSeconds] = useState<number>(() => {
    if (!expiresAt) return 0;
    const diff = Math.floor((new Date(expiresAt).getTime() - Date.now()) / 1000);
    return Math.max(0, diff);
  });

  useEffect(() => {
    if (!expiresAt) {
      setRemainingSeconds(0);
      return;
    }
    const compute = () => {
      const diff = Math.floor((new Date(expiresAt).getTime() - Date.now()) / 1000);
      setRemainingSeconds(Math.max(0, diff));
    };
    compute();
    const timer = window.setInterval(compute, 1000);
    return () => window.clearInterval(timer);
  }, [expiresAt]);

  const mins = Math.floor(remainingSeconds / 60);
  const secs = remainingSeconds % 60;
  const formatted = `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;

  return {
    remainingSeconds,
    formatted,
    expired: Boolean(expiresAt) && remainingSeconds <= 0,
  };
}
