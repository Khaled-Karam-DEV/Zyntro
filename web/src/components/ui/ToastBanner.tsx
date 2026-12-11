"use client";

import React from "react";
import { Check } from "lucide-react";
import { useApp } from "@/context/AppContext";

export function ToastBanner() {
  const { toastMessage } = useApp();
  if (!toastMessage) return null;

  return (
    <div className="fixed bottom-5 end-5 z-50 flex items-center gap-2 rounded-[10px] border border-[var(--border-strong)] bg-[var(--bg-surface)] px-4 py-2.5 text-sm font-medium text-[var(--text-primary)] shadow-[var(--shadow-md)]">
      <Check className="h-4 w-4 text-[var(--positive)] shrink-0" strokeWidth={1.5} />
      <span>{toastMessage}</span>
    </div>
  );
}
