/**
 * "As of": the day an element page looks at its relationships on. It's kept in the page's address,
 * so it can be shared and survives a reload: `?asOf=day:12`, `?asOf=event:41` or `?asOf=chapter:30`
 * (an event or chapter means its start day), with `&asOfSeries=3` for an element in several series.
 */
export type AsOfChoice = { type: 'DAY'; day: number } | { type: 'EVENT'; id: number } | { type: 'CHAPTER'; id: number }

export const AS_OF_PARAM = 'asOf'
export const AS_OF_SERIES_PARAM = 'asOfSeries'

/** The choice in an address, or null for all time (or anything that can't be read). */
export function parseAsOf(value: string | null): AsOfChoice | null {
  const match = value?.match(/^(day|event|chapter):(-?\d+)$/)
  if (!match) return null
  const number = Number(match[2])
  if (!Number.isSafeInteger(number)) return null
  if (match[1] === 'day') return { type: 'DAY', day: number }
  if (number <= 0) return null
  return match[1] === 'event' ? { type: 'EVENT', id: number } : { type: 'CHAPTER', id: number }
}

export function formatAsOf(choice: AsOfChoice): string {
  return choice.type === 'DAY' ? `day:${choice.day}` : `${choice.type.toLowerCase()}:${choice.id}`
}
