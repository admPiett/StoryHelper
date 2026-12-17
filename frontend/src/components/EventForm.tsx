import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { EventLinksPicker, type EventLinks } from '@/components/EventLinksPicker'
import { StoryDayInput } from '@/components/dates/StoryDayInput'
import { useCalendar } from '@/hooks/useCalendars'
import type { SeriesNavigationInfo, StoryEventDetail, StoryEventRequest, StoryEventType } from '@/lib/api'
import { seriesApi } from '@/lib/api'
import { EVENT_TYPES } from '@/lib/events'

const NO_LINKS: EventLinks = { seriesIds: [], bookIds: [], chapterIds: [], characterIds: [], locationIds: [] }

interface EventFormProps {
  /** The event being edited; omit to create one. Remount the form (via key) to switch events. */
  event?: StoryEventDetail
  /** Links preselected for a new event, e.g. the series or book the user came from. */
  defaultLinks?: EventLinks
  isLoading?: boolean
  onSubmit: (request: StoryEventRequest) => Promise<void> | void
  onCancel: () => void
}

function linksOf(event: StoryEventDetail): EventLinks {
  return {
    seriesIds: event.associatedSeries.map((link) => link.id),
    bookIds: event.associatedBooks.map((link) => link.id),
    chapterIds: event.associatedChapters.map((link) => link.id),
    characterIds: event.characters.map((link) => link.id),
    locationIds: event.locations.map((link) => link.id),
  }
}

export function EventForm({ event, defaultLinks = NO_LINKS, isLoading, onSubmit, onCancel }: EventFormProps) {
  const [name, setName] = useState(event?.name ?? '')
  const [type, setType] = useState<StoryEventType>(event?.type ?? 'Misc')
  const [startDay, setStartDay] = useState<number | null>(event?.startDay ?? null)
  const [endDay, setEndDay] = useState<number | null>(event?.endDay ?? null)
  const [chosenTimeline, setChosenTimeline] = useState<number | null>(event?.timelineSeriesId ?? null)
  const [seriesNames, setSeriesNames] = useState<Record<number, string>>({})
  const [description, setDescription] = useState(event?.description ?? '')
  const [links, setLinks] = useState<EventLinks>(event ? linksOf(event) : defaultLinks)
  const [error, setError] = useState<string | null>(null)

  // Days are counted on one linked series' timeline: the chosen one, or the only one.
  const timelineSeriesId =
    chosenTimeline !== null && links.seriesIds.includes(chosenTimeline)
      ? chosenTimeline
      : links.seriesIds.length === 1
        ? links.seriesIds[0]
        : null
  const calendar = useCalendar(timelineSeriesId)
  const needsTimelineChoice = links.seriesIds.length > 1

  useEffect(() => {
    if (!needsTimelineChoice) return
    let cancelled = false
    Promise.resolve()
      .then(() => seriesApi.getAll())
      .then(({ data }) => {
        if (!cancelled) setSeriesNames(Object.fromEntries(data.map((series: SeriesNavigationInfo) => [series.seriesId, series.title])))
      })
      .catch(() => undefined)
    return () => {
      cancelled = true
    }
  }, [needsTimelineChoice])

  const handleSubmit = async (formEvent: React.FormEvent<HTMLFormElement>) => {
    formEvent.preventDefault()
    if (!name.trim()) {
      setError('Name is required')
      return
    }
    const dated = startDay !== null || endDay !== null
    if (startDay !== null && endDay !== null && endDay < startDay) {
      setError("The end can't be before the start")
      return
    }
    if (dated && links.seriesIds.length === 0) {
      setError('Link the event to a series to give it dates: days are counted on a series’ timeline')
      return
    }
    if (dated && timelineSeriesId === null) {
      setError('Choose which series’ timeline the dates are on')
      return
    }

    setError(null)
    await onSubmit({
      name: name.trim(),
      type,
      startDay: startDay ?? undefined,
      endDay: endDay ?? undefined,
      timelineSeriesId: timelineSeriesId ?? undefined,
      description: description.trim() || undefined,
      ...links,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit} noValidate>
      <div className="space-y-1">
        <Label htmlFor="event-name">Name</Label>
        <Input
          id="event-name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="e.g. Battle of Helm's Deep"
        />
      </div>

      <div className="space-y-1 sm:w-1/3">
        <Label htmlFor="event-type">Type</Label>
        <Select value={type} onValueChange={(value: StoryEventType) => setType(value)}>
          <SelectTrigger id="event-type">
            <SelectValue placeholder="Select type" />
          </SelectTrigger>
          <SelectContent>
            {EVENT_TYPES.map((eventType) => (
              <SelectItem key={eventType} value={eventType}>
                {eventType}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <fieldset className="space-y-3 rounded-md border p-3">
        <legend className="px-1 text-sm font-medium">When</legend>
        {needsTimelineChoice && (
          <div className="space-y-1">
            <Label htmlFor="event-timeline">Counted on the timeline of</Label>
            <select
              id="event-timeline"
              className="h-9 w-full rounded-md border border-input bg-transparent px-2 text-sm"
              value={timelineSeriesId ?? ''}
              onChange={(e) => setChosenTimeline(e.target.value ? Number(e.target.value) : null)}
            >
              <option value="">Choose a series</option>
              {links.seriesIds.map((id) => (
                <option key={id} value={id}>
                  {seriesNames[id] ?? `Series ${id}`}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <StoryDayInput label="Start" value={startDay} onChange={setStartDay} calendar={calendar} disabled={links.seriesIds.length === 0} />
          <StoryDayInput label="End" value={endDay} onChange={setEndDay} calendar={calendar} disabled={links.seriesIds.length === 0} />
        </div>
        <p className="text-xs text-muted-foreground">
          {links.seriesIds.length === 0
            ? 'Link the event to a series below to give it dates: days are counted from day 0, its first chapter that isn’t a prelude.'
            : "Days count from day 0, the first chapter that isn't a prelude. Don't know when it happened? Leave the dates blank and place it with Before, After or At the same time as relationships once it's saved."}
        </p>
      </fieldset>

      <div className="space-y-1">
        <Label htmlFor="event-description">Description</Label>
        <Textarea
          id="event-description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="Optional details"
          className="min-h-[90px]"
        />
      </div>

      <EventLinksPicker value={links} onChange={setLinks} />

      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving...' : event ? 'Update Event' : 'Create Event'}
        </Button>
      </div>
    </form>
  )
}
