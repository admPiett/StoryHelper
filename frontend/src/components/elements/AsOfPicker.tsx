import { useId, useMemo } from 'react'
import { CalendarSearch } from 'lucide-react'
import { StoryDayInput } from '@/components/dates/StoryDayInput'
import type { AsOf, AsOfMode } from '@/hooks/useAsOf'
import { useSeriesTitles } from '@/hooks/useSeriesTitles'
import type { ChapterOption } from '@/hooks/useTimelineAnchors'
import { formatDays } from '@/lib/calendar'

const selectClass =
  'h-9 rounded-md border border-input bg-transparent px-2 text-sm shadow-xs focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50'

/**
 * Picks the day an element page shows its relationships on: all time, a day, or the start of an
 * event or chapter. For an element in several series, it also picks the series whose timeline that is.
 */
export function AsOfPicker({ asOf }: { asOf: AsOf }) {
  const id = useId()
  const choosesSeries = asOf.seriesIds.length > 1
  const seriesTitles = useSeriesTitles(choosesSeries)
  const { mode, choice, anchors, calendar } = asOf

  const books = useMemo(() => {
    const groups = new Map<string, ChapterOption[]>()
    for (const chapter of anchors?.chapters ?? []) groups.set(chapter.bookTitle, [...(groups.get(chapter.bookTitle) ?? []), chapter])
    return [...groups]
  }, [anchors])

  // Without a series there's no timeline to look at.
  if (asOf.seriesId === undefined) return null

  return (
    <div className="space-y-2 rounded-md border bg-muted/30 p-3" role="group" aria-label="As of">
      <div className="flex flex-wrap items-center gap-2">
        <CalendarSearch className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
        <label htmlFor={`${id}-mode`} className="text-sm font-medium">
          As of
        </label>
        <select
          id={`${id}-mode`}
          className={selectClass}
          value={mode}
          onChange={(event) => asOf.setMode(event.target.value as AsOfMode)}
        >
          <option value="ALL">All time</option>
          <option value="DAY">A day</option>
          <option value="EVENT">An event</option>
          <option value="CHAPTER">A chapter</option>
        </select>

        {choosesSeries && mode !== 'ALL' && (
          <select
            className={selectClass}
            aria-label="As of: on the timeline of"
            value={asOf.seriesId}
            onChange={(event) => asOf.setSeries(Number(event.target.value))}
          >
            {asOf.seriesIds.map((seriesId) => (
              <option key={seriesId} value={seriesId}>
                {seriesTitles[seriesId] ?? `Series ${seriesId}`}
              </option>
            ))}
          </select>
        )}

        {mode === 'EVENT' && (
          <select
            className={`${selectClass} min-w-40 flex-1`}
            aria-label="As of event"
            value={choice?.type === 'EVENT' ? choice.id : ''}
            onChange={(event) => event.target.value && asOf.setChoice({ type: 'EVENT', id: Number(event.target.value) })}
          >
            <option value="">
              {anchors === undefined ? 'Loading events…' : anchors.events.length === 0 ? 'No events on this timeline' : 'Choose an event'}
            </option>
            {(anchors?.events ?? []).map((event) => (
              <option key={event.id} value={event.id}>
                {event.name} · {formatDays(calendar, event.startDay, event.endDay)}
              </option>
            ))}
          </select>
        )}

        {mode === 'CHAPTER' && (
          <select
            className={`${selectClass} min-w-40 flex-1`}
            aria-label="As of chapter"
            value={choice?.type === 'CHAPTER' ? choice.id : ''}
            onChange={(event) => event.target.value && asOf.setChoice({ type: 'CHAPTER', id: Number(event.target.value) })}
          >
            <option value="">
              {anchors === undefined ? 'Loading chapters…' : anchors.chapters.length === 0 ? 'No chapters in this series' : 'Choose a chapter'}
            </option>
            {books.map(([bookTitle, bookChapters]) => (
              <optgroup key={bookTitle} label={bookTitle}>
                {bookChapters.map((chapter) => (
                  <option key={chapter.id} value={chapter.id}>
                    {chapter.orderNumber}. {chapter.title}
                  </option>
                ))}
              </optgroup>
            ))}
          </select>
        )}
      </div>

      {mode === 'DAY' && (
        <StoryDayInput
          label="As of day"
          value={choice?.type === 'DAY' ? choice.day : null}
          onChange={(day) => (day === null ? asOf.setMode('DAY') : asOf.setChoice({ type: 'DAY', day }))}
          calendar={calendar}
        />
      )}

      {asOf.summary && (
        <p className="text-sm text-muted-foreground" aria-live="polite">
          {asOf.summary}
        </p>
      )}
    </div>
  )
}
