import { useEffect, useId, useMemo, useState } from 'react'
import { AlertTriangle } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { StoryDayInput } from '@/components/dates/StoryDayInput'
import { useCalendar } from '@/hooks/useCalendars'
import type { Bound, BoundEdge, BoundRequest, BoundType, Chapter, PeriodRequest, StoryEvent } from '@/lib/api'
import { bookApi, chapterApi, eventApi, seriesApi } from '@/lib/api'
import { formatDays } from '@/lib/calendar'
import { isCompleteBound, periodText } from '@/lib/periods'

type Side = 'start' | 'end'

interface ChapterOption extends Chapter {
  bookTitle: string
}

interface PeriodEditorProps {
  /** The two related things, for messages: "Bilbo and Bag End". */
  pairLabel: string
  /** The series both are in: the timelines the period can be on. */
  sharedSeriesIds: number[]
  initial?: PeriodRequest
  onSave: (period: PeriodRequest | undefined) => Promise<void>
  onCancel: () => void
}

const selectClass =
  'h-9 rounded-md border border-input bg-transparent px-2 text-sm shadow-xs focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50'

/**
 * Edits when a relationship is true: a From and an Until, each open, a day, or the start or end of an
 * event or chapter on the timeline, plus an offset in days. Shows the period as a sentence, with the
 * days it falls on now.
 */
export function PeriodEditor({ pairLabel, sharedSeriesIds, initial, onSave, onCancel }: PeriodEditorProps) {
  const [chosenTimeline, setChosenTimeline] = useState<number | undefined>(initial?.timelineSeriesId)
  const [start, setStart] = useState<BoundRequest | undefined>(initial?.start)
  const [end, setEnd] = useState<BoundRequest | undefined>(initial?.end)
  const [seriesTitles, setSeriesTitles] = useState<Record<number, string>>({})
  const [loaded, setLoaded] = useState<{ timeline: number; events: StoryEvent[]; chapters: ChapterOption[] }>()
  const [saving, setSaving] = useState(false)

  const timeline =
    chosenTimeline !== undefined && sharedSeriesIds.includes(chosenTimeline)
      ? chosenTimeline
      : sharedSeriesIds.length === 1
        ? sharedSeriesIds[0]
        : undefined
  const calendar = useCalendar(timeline)
  const choosesTimeline = sharedSeriesIds.length > 1

  useEffect(() => {
    if (!choosesTimeline) return
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => !cancelled && setSeriesTitles(Object.fromEntries(data.map((series) => [series.seriesId, series.title]))))
      .catch(() => undefined)
    return () => {
      cancelled = true
    }
  }, [choosesTimeline])

  // The events and chapters on the timeline, which bounds can follow.
  useEffect(() => {
    if (timeline === undefined) return
    let cancelled = false
    Promise.all([eventApi.getAll({ seriesId: timeline, page: 0, size: 100 }), bookApi.getBySeriesId(timeline)])
      .then(async ([{ data: events }, { data: books }]) => {
        const sortedBooks = [...books].sort((a, b) => a.orderNumber - b.orderNumber)
        const chapterLists = await Promise.all(sortedBooks.map((book) => chapterApi.getByBookId(book.id)))
        if (cancelled) return
        setLoaded({
          timeline,
          // An event dated on another series' timeline can't be followed here.
          events: events.content.filter((event) => event.timelineSeriesId == null || event.timelineSeriesId === timeline),
          chapters: sortedBooks.flatMap((book, index) =>
            [...chapterLists[index].data]
              .sort((a, b) => a.orderNumber - b.orderNumber)
              .map((chapter) => ({ ...chapter, bookTitle: book.title })),
          ),
        })
      })
      .catch(() => {
        if (!cancelled) setLoaded({ timeline, events: [], chapters: [] })
      })
    return () => {
      cancelled = true
    }
  }, [timeline])

  const options = loaded?.timeline === timeline ? loaded : undefined
  const preview = useMemo(() => {
    const resolve = (bound?: BoundRequest) => previewBound(bound, timeline, options?.events ?? [], options?.chapters ?? [])
    const startBound = resolve(start)
    const endBound = resolve(end)
    const endsBeforeStart =
      startBound?.resolvedDay != null && endBound?.resolvedDay != null && endBound.resolvedDay < startBound.resolvedDay
    return { text: periodText({ start: startBound, end: endBound, endsBeforeStart }, calendar), endsBeforeStart }
  }, [start, end, timeline, options, calendar])

  if (sharedSeriesIds.length === 0) {
    return (
      <div className="space-y-2 rounded-md border bg-muted/30 p-3 text-sm">
        <p>{pairLabel} aren't in a series together, so there's no timeline to give this link a period on.</p>
        <Button type="button" variant="outline" size="sm" onClick={onCancel}>
          Close
        </Button>
      </div>
    )
  }

  const complete = isCompleteBound(start) && isCompleteBound(end)
  const save = async () => {
    setSaving(true)
    try {
      await onSave(start || end ? { timelineSeriesId: timeline, start, end } : undefined)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-3 rounded-md border bg-muted/30 p-3" role="group" aria-label="Period">
      {choosesTimeline && (
        <label className="flex flex-col gap-1 text-sm">
          <span className="font-medium">On the timeline of</span>
          <select
            className={selectClass}
            value={timeline ?? ''}
            onChange={(event) => {
              setChosenTimeline(event.target.value ? Number(event.target.value) : undefined)
              // Events and chapters belong to one timeline, so a new one starts the bounds afresh.
              setStart(undefined)
              setEnd(undefined)
            }}
          >
            <option value="">Choose a series</option>
            {sharedSeriesIds.map((id) => (
              <option key={id} value={id}>
                {seriesTitles[id] ?? `Series ${id}`}
              </option>
            ))}
          </select>
        </label>
      )}

      {timeline !== undefined && (
        <>
          <BoundFields side="start" value={start} onChange={setStart} events={options?.events} chapters={options?.chapters} calendar={calendar} />
          <BoundFields side="end" value={end} onChange={setEnd} events={options?.events} chapters={options?.chapters} calendar={calendar} />
          <p className="text-sm" aria-live="polite">
            {preview.text}
          </p>
          {preview.endsBeforeStart && (
            <p role="alert" className="flex items-center gap-1.5 text-sm text-destructive">
              <AlertTriangle className="h-4 w-4" aria-hidden="true" /> It ends before it starts.
            </p>
          )}
        </>
      )}

      <div className="flex flex-wrap justify-end gap-2">
        <Button type="button" variant="ghost" size="sm" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="button" size="sm" onClick={save} disabled={saving || !complete || preview.endsBeforeStart || timeline === undefined}>
          {saving ? 'Saving…' : 'Save period'}
        </Button>
      </div>
    </div>
  )
}

function BoundFields({
  side,
  value,
  onChange,
  events,
  chapters,
  calendar,
}: {
  side: Side
  value?: BoundRequest
  onChange: (bound: BoundRequest | undefined) => void
  events?: StoryEvent[]
  chapters?: ChapterOption[]
  calendar: ReturnType<typeof useCalendar>
}) {
  const id = useId()
  const label = side === 'start' ? 'From' : 'Until'
  const ownEdge: BoundEdge = side === 'start' ? 'START' : 'END'
  const offset = value?.offset ?? 0

  const changeType = (type: BoundType | '') => {
    if (!type) onChange(undefined)
    else if (type === 'DAY') onChange({ type, day: undefined })
    else onChange({ type, edge: ownEdge, offset: 0 })
  }

  const books = useMemo(() => {
    const groups = new Map<string, ChapterOption[]>()
    for (const chapter of chapters ?? []) groups.set(chapter.bookTitle, [...(groups.get(chapter.bookTitle) ?? []), chapter])
    return [...groups]
  }, [chapters])

  return (
    <fieldset className="space-y-2">
      <legend className="sr-only">{label}</legend>
      <div className="flex flex-wrap items-center gap-2">
        <label htmlFor={`${id}-type`} className="w-12 text-sm font-medium">
          {label}
        </label>
        <select
          id={`${id}-type`}
          className={selectClass}
          value={value?.type ?? ''}
          onChange={(event) => changeType(event.target.value as BoundType | '')}
        >
          <option value="">{side === 'start' ? 'The start of the story' : 'The end of the story'}</option>
          <option value="DAY">A day</option>
          <option value="EVENT">An event</option>
          <option value="CHAPTER">A chapter</option>
        </select>
      </div>

      {value?.type === 'DAY' && (
        <div className="pl-14">
          <StoryDayInput
            label={`${label} day`}
            value={value.day ?? null}
            onChange={(day) => onChange({ type: 'DAY', day: day ?? undefined })}
            calendar={calendar}
          />
        </div>
      )}

      {(value?.type === 'EVENT' || value?.type === 'CHAPTER') && (
        <div className="flex flex-wrap items-center gap-2 pl-14 text-sm">
          <input
            type="number"
            min={0}
            className={`${selectClass} w-20`}
            aria-label={`${label}: days before or after`}
            value={Math.abs(offset)}
            onChange={(event) => {
              const days = Math.max(0, Math.trunc(Number(event.target.value) || 0))
              onChange({ ...value, offset: offset < 0 ? -days : days })
            }}
          />
          <select
            className={selectClass}
            aria-label={`${label}: before or after`}
            value={offset < 0 ? 'before' : 'after'}
            onChange={(event) => onChange({ ...value, offset: event.target.value === 'before' ? -Math.abs(offset) : Math.abs(offset) })}
          >
            <option value="after">days after</option>
            <option value="before">days before</option>
          </select>
          <select
            className={selectClass}
            aria-label={`${label}: which end`}
            value={value.edge ?? ownEdge}
            onChange={(event) => onChange({ ...value, edge: event.target.value as BoundEdge })}
          >
            <option value="START">the start of</option>
            <option value="END">the end of</option>
          </select>
          {value.type === 'EVENT' ? (
            <select
              className={`${selectClass} min-w-40 flex-1`}
              aria-label={`${label} event`}
              value={value.eventId ?? ''}
              onChange={(event) => onChange({ ...value, eventId: event.target.value ? Number(event.target.value) : undefined })}
            >
              <option value="">{events === undefined ? 'Loading events…' : events.length === 0 ? 'No events on this timeline' : 'Choose an event'}</option>
              {(events ?? []).map((event) => (
                <option key={event.id} value={event.id}>
                  {event.name} · {formatDays(calendar, event.startDay, event.endDay)}
                </option>
              ))}
            </select>
          ) : (
            <select
              className={`${selectClass} min-w-40 flex-1`}
              aria-label={`${label} chapter`}
              value={value.chapterId ?? ''}
              onChange={(event) => onChange({ ...value, chapterId: event.target.value ? Number(event.target.value) : undefined })}
            >
              <option value="">{chapters === undefined ? 'Loading chapters…' : chapters.length === 0 ? 'No chapters in this series' : 'Choose a chapter'}</option>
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
      )}
    </fieldset>
  )
}

/** A bound being edited, as the sentence shows it: named, and resolved to a day where it can be. */
function previewBound(
  bound: BoundRequest | undefined,
  timeline: number | undefined,
  events: StoryEvent[],
  chapters: ChapterOption[],
): Bound | undefined {
  if (!bound || !isCompleteBound(bound)) return undefined
  if (bound.type === 'DAY') return { type: 'DAY', day: bound.day, resolvedDay: bound.day }
  const pick = (startDay?: number | null, endDay?: number | null) => {
    const day = bound.edge === 'END' ? (endDay ?? startDay) : (startDay ?? endDay)
    return day == null ? undefined : day + (bound.offset ?? 0)
  }
  if (bound.type === 'EVENT') {
    const event = events.find((candidate) => candidate.id === bound.eventId)
    const onTimeline = event && (event.timelineSeriesId == null || event.timelineSeriesId === timeline)
    return { ...bound, name: event?.name, resolvedDay: onTimeline ? pick(event.startDay, event.endDay) : undefined }
  }
  const chapter = chapters.find((candidate) => candidate.id === bound.chapterId)
  return {
    ...bound,
    name: chapter?.title,
    chapterNumber: chapter?.orderNumber,
    bookTitle: chapter?.bookTitle,
    resolvedDay: chapter ? pick(chapter.startDay, chapter.endDay) : undefined,
  }
}
