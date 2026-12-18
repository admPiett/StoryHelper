import { useCallback, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useCalendar } from '@/hooks/useCalendars'
import type { TimelineAnchors } from '@/hooks/useTimelineAnchors'
import { useTimelineAnchors } from '@/hooks/useTimelineAnchors'
import type { AsOfChoice } from '@/lib/asOf'
import { AS_OF_PARAM, AS_OF_SERIES_PARAM, formatAsOf, parseAsOf } from '@/lib/asOf'
import type { AsOfPoint } from '@/lib/periods'
import { dayText } from '@/lib/periods'

export type AsOfMode = 'ALL' | AsOfChoice['type']

export interface AsOf {
  /** The element's series, in id order: the timelines it can be looked at on. */
  seriesIds: number[]
  /** The timeline being looked at. */
  seriesId?: number
  setSeries: (seriesId: number) => void
  /** What the picker is set to; a day, event or chapter may not be chosen yet. */
  mode: AsOfMode
  setMode: (mode: AsOfMode) => void
  choice: AsOfChoice | null
  setChoice: (choice: AsOfChoice) => void
  /** The timeline's events and chapters, loaded when the picker needs them. */
  anchors?: TimelineAnchors
  calendar: ReturnType<typeof useCalendar>
  /** The day to check relationships against; none means all time. */
  point?: AsOfPoint
  /** What's being looked at, or why everything is shown: "As of day 12", "“Council” has no date yet…". */
  summary?: string
}

/**
 * An element page's "As of" choice, kept in the page's address. An event or chapter means its start
 * day (or its only day). For an element in several series, the choice is on one series' timeline.
 */
export function useAsOf(elementSeriesIds: number[]): AsOf {
  const [params, setParams] = useSearchParams()
  const [localMode, setLocalMode] = useState<AsOfMode>('ALL')
  const seriesKey = [...elementSeriesIds].sort((a, b) => a - b).join(',')
  const seriesIds = useMemo(() => (seriesKey ? seriesKey.split(',').map(Number) : []), [seriesKey])

  const raw = params.get(AS_OF_PARAM)
  const choice = useMemo(() => parseAsOf(raw), [raw])
  const requestedSeries = Number(params.get(AS_OF_SERIES_PARAM)) || undefined
  const seriesId = requestedSeries !== undefined && seriesIds.includes(requestedSeries) ? requestedSeries : seriesIds[0]
  // The address wins, so following a shared link or going back shows what it says.
  const mode: AsOfMode = choice ? choice.type : localMode
  const anchors = useTimelineAnchors(mode === 'EVENT' || mode === 'CHAPTER' ? seriesId : undefined)
  const calendar = useCalendar(seriesId)

  const update = useCallback(
    (change: (next: URLSearchParams) => void) =>
      setParams(
        (current) => {
          const next = new URLSearchParams(current)
          change(next)
          return next
        },
        { replace: true },
      ),
    [setParams],
  )

  const setChoice = useCallback(
    (next: AsOfChoice) => {
      setLocalMode(next.type)
      update((p) => p.set(AS_OF_PARAM, formatAsOf(next)))
    },
    [update],
  )

  const setMode = useCallback(
    (next: AsOfMode) => {
      setLocalMode(next)
      update((p) => {
        if (next === 'ALL' || parseAsOf(p.get(AS_OF_PARAM))?.type !== next) p.delete(AS_OF_PARAM)
        if (next === 'ALL') p.delete(AS_OF_SERIES_PARAM)
      })
    },
    [update],
  )

  const setSeries = useCallback(
    (next: number) =>
      update((p) => {
        p.set(AS_OF_SERIES_PARAM, String(next))
        // Events and chapters belong to one timeline; a day number can be looked at on any.
        if (parseAsOf(p.get(AS_OF_PARAM))?.type !== 'DAY') p.delete(AS_OF_PARAM)
      }),
    [update],
  )

  const { point, summary } = useMemo((): { point?: AsOfPoint; summary?: string } => {
    if (!choice || seriesId === undefined) return {}
    if (choice.type === 'DAY') return { point: { seriesId, day: choice.day }, summary: `As of ${dayText(choice.day, calendar)}` }
    if (!anchors) return { summary: 'Finding the day…' }
    if (choice.type === 'EVENT') {
      const event = anchors.events.find((candidate) => candidate.id === choice.id)
      if (!event) return { summary: "That event isn't on this timeline, so everything is shown." }
      const day = event.startDay ?? event.endDay
      if (day == null) return { summary: `“${event.name}” has no date yet, so everything is shown.` }
      return {
        point: { seriesId: event.timelineSeriesId ?? seriesId, day },
        summary: `As of the start of “${event.name}” (${dayText(day, calendar)})`,
      }
    }
    const chapter = anchors.chapters.find((candidate) => candidate.id === choice.id)
    if (!chapter) return { summary: "That chapter isn't in this series, so everything is shown." }
    const name = `chapter ${chapter.orderNumber}, “${chapter.title}”`
    const day = chapter.startDay ?? chapter.endDay
    if (day == null) return { summary: `${name[0].toUpperCase()}${name.slice(1)} has no date yet, so everything is shown.` }
    return { point: { seriesId, day }, summary: `As of the start of ${name} (${dayText(day, calendar)})` }
  }, [choice, seriesId, anchors, calendar])

  return { seriesIds, seriesId, setSeries, mode, setMode, choice, setChoice, anchors, calendar, point, summary }
}
