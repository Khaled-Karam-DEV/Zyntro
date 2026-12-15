import React from "react";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { ProductGridSkeleton } from "@/components/ui/Skeleton";

export default function CategoriesLoading() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1 mx-auto w-full max-w-7xl px-4 py-10 sm:px-6 space-y-6">
        <div className="space-y-2 border-b border-[var(--border-hairline)] pb-6">
          <div className="h-8 w-56 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-4 w-80 max-w-full rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
        </div>
        <div className="flex flex-wrap gap-2">
          {Array.from({ length: 6 }).map((_, i) => (
            <div
              key={i}
              className="h-9 w-28 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] animate-pulse"
            />
          ))}
        </div>
        <ProductGridSkeleton count={12} />
      </main>
      <Footer />
    </div>
  );
}
