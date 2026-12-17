import React from "react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";

export default function SearchLoading() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1 mx-auto w-full max-w-7xl px-4 py-10 sm:px-6 space-y-6">
        <div className="space-y-2 border-b border-[var(--border-hairline)] pb-6">
          <div className="h-3.5 w-32 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-8 w-64 max-w-full rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-4 w-80 max-w-full rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
        </div>

        <div className="flex gap-6">
          <div className="hidden lg:block w-72 shrink-0 space-y-4 rounded-[12px] bg-[var(--bg-surface)] p-4 h-[520px]">
            <div className="h-5 w-24 rounded bg-[var(--bg-raised)] animate-pulse" />
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="space-y-2 border-t border-[var(--border-hairline)] pt-3">
                <div className="h-4 w-28 rounded bg-[var(--bg-raised)] animate-pulse" />
                <div className="h-3 w-full rounded bg-[var(--bg-raised)] animate-pulse" />
                <div className="h-3 w-4/5 rounded bg-[var(--bg-raised)] animate-pulse" />
              </div>
            ))}
          </div>
          <div className="flex-1">
            <ProductGridSkeleton count={12} />
          </div>
        </div>
      </main>
      <Footer />
    </div>
  );
}
