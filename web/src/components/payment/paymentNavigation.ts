import { sanitizeHref } from "@/lib/format";

const TRUSTED_PAYMENT_ORIGINS = new Set(["https://accept.paymob.com"]);

interface RouterLike {
  push: (href: string) => void;
}

/**
 * Navigates to a payment session URL only if it is an internal /payments/ path
 * or an explicitly allowlisted external payment gateway origin.
 * Returns true if navigation was initiated, false if blocked or empty.
 */
export function navigateToPaymentCheckout(
  rawUrl: string | null | undefined,
  router: RouterLike
): boolean {
  if (!rawUrl) return false;
  const safeUrl = sanitizeHref(rawUrl, "");
  if (!safeUrl) return false;

  if (safeUrl.startsWith("/payments/")) {
    router.push(safeUrl);
    return true;
  }

  try {
    const parsed = new URL(safeUrl);
    if (TRUSTED_PAYMENT_ORIGINS.has(parsed.origin)) {
      window.location.assign(parsed.toString());
      return true;
    }
  } catch {
    return false;
  }
  return false;
}
