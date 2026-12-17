import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { EventLinksPicker, type EventLinks } from '@/components/EventLinksPicker'
import type { StoryEventDetail, StoryEventRequest, StoryEventType } from '@/lib/api'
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
  const [startDate, setStartDate] = useState(event?.startDate ?? '')
  const [endDate, setEndDate] = useState(event?.endDate ?? '')
  const [description, setDescription] = useState(event?.description ?? '')
  const [links, setLinks] = useState<EventLinks>(event ? linksOf(event) : defaultLinks)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (formEvent: React.FormEvent<HTMLFormElement>) => {
    formEvent.preventDefault()
    if (!name.trim()) {
      setError('Name is required')
      return
    }
    // ISO dates (YYYY-MM-DD) compare correctly as strings.
    if (startDate && endDate && endDate < startDate) {
      setError("End date can't be before the start date")
      return
    }

    setError(null)
    await onSubmit({
      name: name.trim(),
      type,
      startDate: startDate || undefined,
      endDate: endDate || undefined,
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

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="space-y-1">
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
        <div className="space-y-1">
          <Label htmlFor="event-start">
            Start date <span className="font-normal text-muted-foreground">(optional)</span>
          </Label>
          <Input id="event-start" type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="event-end">
            End date <span className="font-normal text-muted-foreground">(optional)</span>
          </Label>
          <Input
            id="event-end"
            type="date"
            value={endDate}
            min={startDate || undefined}
            onChange={(e) => setEndDate(e.target.value)}
          />
        </div>
        <p className="text-xs text-muted-foreground sm:col-span-3">
          Don't know when it happened? Leave the dates blank and place it with Before, After or At the same time as
          relationships once it's saved.
        </p>
      </div>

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
