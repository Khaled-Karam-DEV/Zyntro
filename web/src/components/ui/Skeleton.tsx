import React from "react";

export function HeroSkeleton() {
  return (
    <div className="mx-auto max-w-7xl px-4 pt-8 sm:px-6 lg:pt-12">
      <div className="grid grid-cols-1 items-center gap-8 lg:grid-cols-12">
        <div className="lg:col-span-6 space-y-4">
          <div className="h-12 w-4/5 rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-12 w-3/5 rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-5 w-full max-w-md rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="flex gap-3 pt-2">
            <div className="h-11 w-36 rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
            <div className="h-11 w-36 rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
          </div>
        </div>
        <div className="lg:col-span-6">
          <div className="aspect-[4/3] w-full rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-raised)] animate-pulse" />
        </div>
      </div>
    </div>
  );
}

export function CategoryGridSkeleton({ count = 6 }: { count?: number }) {
  return (
    <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-3 lg:grid-cols-6">
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          className="rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-4 space-y-3"
        >
          <div className="h-3.5 w-16 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="mx-auto h-20 w-20 rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-4 w-24 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
        </div>
      ))}
    </div>
  );
}

export function ProductGridSkeleton({ count = 8 }: { count?: number }) {
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          className="rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-3 space-y-3"
        >
          <div className="h-44 w-full rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="flex justify-between">
            <div className="h-3 w-14 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
            <div className="h-3 w-10 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          </div>
          <div className="h-4 w-4/5 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-3 w-3/5 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-5 w-28 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-9 w-full rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
        </div>
      ))}
    </div>
  );
}
