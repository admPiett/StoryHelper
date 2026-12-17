import type { StoryCalendar } from '@/lib/api'
import { formatDays } from '@/lib/calendar'

/** A start and end day as text, in the series' calendar if it has one. */
export function StoryDays({
  calendar,
  startDay,
  endDay,
  className,
}: {
  calendar?: StoryCalendar | null
  startDay?: number | null
  endDay?: number | null
  className?: string
}) {
  return <span className={className}>{formatDays(calendar, startDay, endDay)}</span>
}
