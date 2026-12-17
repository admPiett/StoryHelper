import type { StoryEventRelationKind, StoryEventType } from '@/lib/api'

export const EVENT_TYPES: StoryEventType[] = ['War', 'Battle', 'Birth', 'Death', 'Beginning', 'Ending', 'Misc']

/** Relationship kinds in the order they're offered, with the label read as "This event … <other>". */
export const RELATION_KINDS: { kind: StoryEventRelationKind; label: string }[] = [
  { kind: 'BEFORE', label: 'Before' },
  { kind: 'AFTER', label: 'After' },
  { kind: 'SAME_TIME_AS', label: 'At the same time as' },
  { kind: 'CAUSES', label: 'Causes' },
  { kind: 'CAUSED_BY', label: 'Caused by' },
  { kind: 'PART_OF', label: 'Part of' },
  { kind: 'PARENT_OF', label: 'Parent of' },
  { kind: 'RELATED_TO', label: 'Related to' },
]

/**
 * Format a 'YYYY-MM-DD' date for display, e.g. "3 Mar 3019". Built in UTC with setUTCFullYear so
 * the day doesn't shift with the time zone and years below 100 aren't read as 19xx.
 */
export function formatEventDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-').map(Number)
  if (!year || !month || !day) {
    return isoDate
  }
  const date = new Date(Date.UTC(2000, month - 1, day))
  date.setUTCFullYear(year)
  return new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' }).format(date)
}

/** Either date may be missing: "3 Mar 3019 – 5 Mar 3019", "3 Mar 3019", "Until 5 Mar 3019" or "No date". */
export function formatEventDates(startDate?: string | null, endDate?: string | null): string {
  if (!startDate) {
    return endDate ? `Until ${formatEventDate(endDate)}` : 'No date'
  }
  if (!endDate || endDate === startDate) {
    return formatEventDate(startDate)
  }
  return `${formatEventDate(startDate)} – ${formatEventDate(endDate)}`
}
