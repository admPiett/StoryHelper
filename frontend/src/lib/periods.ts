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

/** A day on one series' timeline, which relationships can be checked against. */
export interface AsOfPoint {
  seriesId: number
  day: number
}

/** Whether a relationship is true on a day: yes, no, or can't tell. */
export type AsOfStatus = 'true' | 'false' | 'unknown'

/**
 * Whether a period holds on a day. No period is always true. A period on another series' timeline
 * can't be placed. An end that hasn't resolved can't be placed either, unless the other end already
 * rules the day out. Both ends count: a period from day 10 to day 20 is true on both.
 */
export function statusAsOf(period: Period | null | undefined, point: AsOfPoint): AsOfStatus {
  if (!period || (!period.start && !period.end)) return 'true'
  if (period.timelineSeriesId == null || period.timelineSeriesId !== point.seriesId) return 'unknown'
  const check = (bound: Bound | null | undefined, holds: (day: number) => boolean): AsOfStatus => {
    if (!bound) return 'true'
    if (bound.resolvedDay == null) return 'unknown'
    return holds(bound.resolvedDay) ? 'true' : 'false'
  }
  const statuses = [check(period.start, (day) => day <= point.day), check(period.end, (day) => day >= point.day)]
  if (statuses.includes('false')) return 'false'
  return statuses.includes('unknown') ? 'unknown' : 'true'
}

/**
 * Splits relationships by a day: those true then (including those always true), those that can't be
 * placed, and those not true then. With no day, they're all shown.
 */
export function splitAsOf<T>(
  items: T[],
  periodOf: (item: T) => Period | null | undefined,
  point?: AsOfPoint,
): { shown: T[]; cantTell: T[]; hidden: T[] } {
  if (!point) return { shown: items, cantTell: [], hidden: [] }
  const result = { shown: [] as T[], cantTell: [] as T[], hidden: [] as T[] }
  for (const item of items) {
    const status = statusAsOf(periodOf(item), point)
    ;(status === 'true' ? result.shown : status === 'unknown' ? result.cantTell : result.hidden).push(item)
  }
  return result
}
