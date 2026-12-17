/** A saved-at time for display, e.g. "17 Dec 2026, 10:42". */
export function formatTimestamp(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}
