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
          <div className="aspect-[4/3] w-full rounded-[14px] bg-[var(--bg-raised)] animate-pulse" />
        </div>
      </div>
    </div>
  );
}

export function ProductGridSkeleton({ count = 8 }: { count?: number }) {
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          className="rounded-[12px] bg-[var(--bg-surface)] p-3 space-y-3"
        >
          <div className="h-44 w-full rounded-[12px] bg-[var(--bg-raised)] animate-pulse" />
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

export function ReviewsSkeleton({ count = 3 }: { count?: number }) {
  return (
    <div className="space-y-3" aria-busy="true" aria-label="Loading reviews">
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          className="rounded-[12px] bg-[var(--bg-raised)]/60 p-4 space-y-2.5"
        >
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <div className="h-3.5 w-28 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-4 w-24 rounded-full bg-[var(--bg-raised)] animate-pulse" />
            </div>
            <div className="h-3 w-16 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          </div>
          <div className="flex items-center gap-1">
            {Array.from({ length: 5 }).map((__, starIdx) => (
              <div
                key={starIdx}
                className="h-3.5 w-3.5 rounded-[3px] bg-[var(--bg-raised)] animate-pulse"
              />
            ))}
          </div>
          <div className="h-3.5 w-2/5 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-3 w-full rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
          <div className="h-3 w-4/5 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
        </div>
      ))}
    </div>
  );
}

export function ProductDetailSkeleton() {
  return (
    <div className="space-y-8" aria-busy="true" aria-label="Loading product details">
      {/* Breadcrumbs bar */}
      <div className="h-3.5 w-64 max-w-full rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />

      {/* 2-Column Desktop PDP Layout */}
      <div className="grid grid-cols-1 gap-8 lg:grid-cols-[minmax(0,56fr)_minmax(0,44fr)] lg:gap-10">
        {/* Left: Sticky Vertical Thumbnails + Square Stage */}
        <div className="lg:sticky lg:top-24 self-start">
          <div className="flex flex-col gap-3 lg:flex-row lg:items-start">
            <div className="order-2 flex gap-2.5 overflow-x-auto lg:order-1 lg:flex-col">
              {Array.from({ length: 4 }).map((_, i) => (
                <div
                  key={i}
                  className="h-[72px] w-[72px] shrink-0 rounded-[14px] bg-[var(--bg-raised)] animate-pulse"
                />
              ))}
            </div>
            <div className="order-1 flex-1 lg:order-2">
              <div className="aspect-square w-full rounded-[12px] bg-[var(--bg-raised)] animate-pulse" />
            </div>
          </div>
        </div>

        {/* Right: Scrollable Overview, Variants, Meta, Specs, Features, Reviews */}
        <div className="space-y-10">
          {/* Overview Block */}
          <div className="space-y-5">
            <div className="space-y-2">
              <div className="h-6 w-4/5 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-6 w-3/5 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
            </div>

            <div className="flex items-baseline justify-between gap-3">
              <div className="h-9 w-44 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-5 w-20 rounded-[6px] bg-[var(--bg-raised)] animate-pulse" />
            </div>

            <div className="border-t border-[var(--border-hairline)]" />

            <div className="h-13 w-full rounded-full bg-[var(--bg-raised)] animate-pulse" />

            {/* Variant Selector Rows */}
            <div>
              {Array.from({ length: 2 }).map((_, grpIdx) => (
                <div
                  key={grpIdx}
                  className="flex items-center justify-between gap-4 border-b border-[var(--border-hairline)] py-3.5"
                >
                  <div className="h-4 w-24 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                  <div className="flex flex-wrap justify-end gap-2">
                    {Array.from({ length: 3 }).map((__, pillIdx) => (
                      <div
                        key={pillIdx}
                        className="h-8 w-16 rounded-full bg-[var(--bg-raised)] animate-pulse"
                      />
                    ))}
                  </div>
                </div>
              ))}
            </div>

            {/* Borderless Neutral Meta Block */}
            <div className="divide-y divide-[var(--border-hairline)] rounded-[12px] bg-[var(--bg-raised)]/70 px-4">
              {Array.from({ length: 3 }).map((_, rowIdx) => (
                <div key={rowIdx} className="flex items-center justify-between gap-4 py-3.5">
                  <div className="h-3.5 w-24 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                  <div className="h-3.5 w-36 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                </div>
              ))}
            </div>
          </div>

          {/* Specifications Skeleton */}
          <div className="space-y-3">
            <div className="h-4 w-32 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
            <div className="divide-y divide-[var(--border-hairline)] rounded-[12px] bg-[var(--bg-surface)] px-5">
              {Array.from({ length: 5 }).map((_, rowIdx) => (
                <div key={rowIdx} className="flex items-center justify-between gap-4 py-3.5">
                  <div className="h-3.5 w-28 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                  <div className="h-3.5 w-24 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                </div>
              ))}
            </div>
          </div>

          {/* Key Features Skeleton */}
          <div className="space-y-3">
            <div className="h-4 w-28 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
            <div className="space-y-2">
              <div className="h-3.5 w-full rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-3.5 w-5/6 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
              <div className="h-3.5 w-4/5 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
            </div>
          </div>

          {/* Reviews Skeleton */}
          <div className="space-y-3">
            <div className="h-4 w-36 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
            <div className="rounded-[12px] bg-[var(--bg-surface)] p-5 space-y-5">
              <div className="space-y-2 rounded-[12px] bg-[var(--bg-raised)]/70 p-4">
                {Array.from({ length: 5 }).map((_, barIdx) => (
                  <div key={barIdx} className="flex items-center gap-2">
                    <div className="h-3 w-8 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                    <div className="h-2 flex-1 rounded-full bg-[var(--bg-raised)] animate-pulse" />
                    <div className="h-3 w-8 rounded-[4px] bg-[var(--bg-raised)] animate-pulse" />
                  </div>
                ))}
              </div>
              <ReviewsSkeleton count={3} />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
