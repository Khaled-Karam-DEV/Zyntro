import React from "react";
import Link from "next/link";

interface BrandMarkProps {
  label: string;
  href?: string;
}

export function BrandMark({ label, href = "/" }: BrandMarkProps) {
  const isArabic = /[\u0600-\u06FF]/.test(label);

  return (
    <Link
      href={href}
      aria-label={label}
      className="inline-flex items-center shrink-0 select-none text-[var(--text-primary)] hover:opacity-85 transition-opacity"
    >
      {isArabic ? (
        <span className="inline-flex items-center gap-1 font-display text-[22px] font-extrabold leading-none">
          <span>{label}</span>
          <span
            aria-hidden="true"
            className="inline-block h-2 w-2 rounded-full bg-[#ff531c] translate-y-[1px]"
          />
        </span>
      ) : (
        <span
          dir="ltr"
          className="inline-flex items-center font-display text-[22px] font-black uppercase leading-none tracking-[-0.04em]"
        >
          <span>Z</span>
          <span
            aria-hidden="true"
            className="mx-[2px] inline-block h-[7px] w-[7px] rounded-full bg-[#ff531c] translate-y-[2px]"
          />
          <span>YNTRO</span>
        </span>
      )}
    </Link>
  );
}
