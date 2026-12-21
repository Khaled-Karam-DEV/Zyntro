import React from "react";
import Link from "next/link";

interface BrandMarkProps {
  label: string;
  href?: string;
}

export function BrandMark({ label, href = "/" }: BrandMarkProps) {
  return (
    <Link
      href={href}
      aria-label={label}
      className="inline-flex items-center shrink-0 select-none hover:opacity-90 transition-opacity"
    >
      <img
        src="/images/brand/zyntro-logo-light.png"
        alt={label}
        className="h-7 sm:h-8 w-auto object-contain dark:hidden"
      />
      <img
        src="/images/brand/zyntro-logo-dark.png"
        alt={label}
        className="hidden h-7 sm:h-8 w-auto object-contain dark:block"
      />
    </Link>
  );
}
