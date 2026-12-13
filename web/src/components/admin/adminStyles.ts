export const adminInputClass =
  "w-full h-9 rounded-[8px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] px-3 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors";

export const adminLabelClass = "block text-[11px] font-medium text-[var(--text-secondary)] mb-1";

export function extractErrorMessage(err: unknown, fallback = "Action failed."): string {
  return err instanceof Error && err.message ? err.message : fallback;
}
