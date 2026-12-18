import type { Bound, BoundRequest, Period, PeriodRequest, StoryCalendar } from '@/lib/api'
import { formatCalendarDate } from '@/lib/calendar'

/**
 * Periods: when a relationship is true. Each end is open, a day, or the start or end of an event or
 * chapter plus an offset in days. These turn them into sentences, such as "From the end of the
 * Battle (day 41) until day 97", and back into what the API takes.
 */

/** "day 12", or with a calendar "3 Solmath 1418 (day 12)". */
export function dayText(day: number, calendar?: StoryCalendar | null): string {
  const number = `day ${day < 0 ? `−${Math.abs(day)}` : day}`
  return calendar ? `${formatCalendarDate(calendar, day, false)} (${number})` : number
}

/** "1 day after", "3 days before", or nothing for no offset. */
export function offsetText(offset?: number | null): string {
  if (!offset) return ''
  const days = Math.abs(offset)
  return `${days} ${days === 1 ? 'day' : 'days'} ${offset > 0 ? 'after' : 'before'} `
}

/** What an event or chapter bound follows: "the Battle", "chapter 12, “Flight to the Ford”". */
function anchorText(bound: Bound): string {
  if (bound.type === 'EVENT') return `“${bound.name ?? 'an event'}”`
  const number = bound.chapterNumber != null ? `chapter ${bound.chapterNumber}` : 'a chapter'
  return bound.name ? `${number}, “${bound.name}”` : number
}

/** One end of a period: "day 12", "3 days after the end of “Battle” (day 44)", "the start of chapter 2 (no date yet)". */
export function boundText(bound: Bound, calendar?: StoryCalendar | null): string {
  if (bound.type === 'DAY') return dayText(bound.day ?? bound.resolvedDay ?? 0, calendar)
  const edge = bound.edge === 'END' ? 'the end of' : 'the start of'
  const when = bound.resolvedDay != null ? dayText(bound.resolvedDay, calendar) : 'no date yet'
  return `${offsetText(bound.offset)}${edge} ${anchorText(bound)} (${when})`
}

/** The whole period as a sentence: "Always", "From day 3", "Until …", "From … until …". */
export function periodText(period?: Period | null, calendar?: StoryCalendar | null): string {
  if (!period || (!period.start && !period.end)) return 'Always'
  if (period.start && period.end) return `From ${boundText(period.start, calendar)} until ${boundText(period.end, calendar)}`
  if (period.start) return `From ${boundText(period.start, calendar)}`
  return `Until ${boundText(period.end!, calendar)}`
}

/** A stored bound as the API takes it back, so saving a link's role or notes keeps its period. */
export function boundToRequest(bound?: Bound | null): BoundRequest | undefined {
  if (!bound) return undefined
  switch (bound.type) {
    case 'DAY':
      return { type: 'DAY', day: bound.day }
    case 'EVENT':
      return { type: 'EVENT', eventId: bound.eventId, edge: bound.edge, offset: bound.offset ?? 0 }
    case 'CHAPTER':
      return { type: 'CHAPTER', chapterId: bound.chapterId, edge: bound.edge, offset: bound.offset ?? 0 }
  }
}

/** A stored period as the API takes it back; undefined for always. */
export function periodToRequest(period?: Period | null): PeriodRequest | undefined {
  if (!period || (!period.start && !period.end)) return undefined
  return {
    timelineSeriesId: period.timelineSeriesId ?? undefined,
    start: boundToRequest(period.start),
    end: boundToRequest(period.end),
  }
}

/** Whether a bound being edited is complete enough to send. */
export function isCompleteBound(bound?: BoundRequest): boolean {
  if (!bound) return true
  switch (bound.type) {
    case 'DAY':
      return bound.day != null
    case 'EVENT':
      return bound.eventId != null
    case 'CHAPTER':
      return bound.chapterId != null
  }
}
