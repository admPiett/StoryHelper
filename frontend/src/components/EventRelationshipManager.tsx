import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { Plus, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { eventApi, extractApiError, type StoryEvent, type StoryEventDetail, type StoryEventRelationKind } from '@/lib/api'
import { RELATION_KINDS } from '@/lib/events'
import { useCalendars } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'

interface EventRelationshipManagerProps {
  event: StoryEventDetail
  /** Reload the event after a change. */
  onChanged: () => Promise<void>
  /** Show another event, e.g. one the user clicked in the list. */
  onOpenEvent: (eventId: number) => void
}

/** Lists an event's relationships and adds or removes them. Each change saves immediately. */
export function EventRelationshipManager({ event, onChanged, onOpenEvent }: EventRelationshipManagerProps) {
  const [candidates, setCandidates] = useState<StoryEvent[]>([])
  const [kind, setKind] = useState<StoryEventRelationKind>('CAUSES')
  const [targetId, setTargetId] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const calendarFor = useCalendars([
    ...event.relationships.map((relationship) => relationship.relatedEvent.timelineSeriesId),
    ...candidates.map((candidate) => candidate.timelineSeriesId),
  ])

  useEffect(() => {
    let cancelled = false
    eventApi
      .getAll({ page: 0, size: 100 })
      .then(({ data }) => {
        if (!cancelled) setCandidates(data.content.filter((candidate) => candidate.id !== event.id))
      })
      .catch(() => {
        if (!cancelled) setCandidates([])
      })
    return () => {
      cancelled = true
    }
  }, [event.id])

  const handleAdd = async () => {
    if (!targetId) {
      setError('Choose the other event')
      return
    }
    setIsSaving(true)
    setError(null)
    try {
      await eventApi.addRelationship(event.id, kind, Number(targetId))
      setTargetId('')
      await onChanged()
    } catch (err) {
      // Duplicates and loops are explained by the server.
      setError(extractApiError(err, "Couldn't add the relationship"))
    } finally {
      setIsSaving(false)
    }
  }

  const handleRemove = async (relationshipId: number) => {
    try {
      await eventApi.removeRelationship(relationshipId)
      await onChanged()
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't remove the relationship"))
    }
  }

  const kindLabel = RELATION_KINDS.find((option) => option.kind === kind)?.label ?? ''

  return (
    <section aria-labelledby="event-relationships-heading" className="space-y-3">
      <h3 id="event-relationships-heading" className="text-sm font-semibold uppercase tracking-wide text-muted-foreground">
        Related events
      </h3>

      {event.relationships.length === 0 ? (
        <p className="text-sm text-muted-foreground">No related events yet.</p>
      ) : (
        <ul className="space-y-1">
          {event.relationships.map((relationship) => (
            <li key={relationship.relationshipId} className="flex items-center gap-2 rounded-md border px-3 py-2 text-sm">
              <span className="w-24 shrink-0 text-muted-foreground">{relationship.label}</span>
              <button
                type="button"
                className="min-w-0 flex-1 truncate text-left font-medium hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring rounded-sm"
                onClick={() => onOpenEvent(relationship.relatedEvent.id)}
              >
                {relationship.relatedEvent.name}
              </button>
              <span className="hidden shrink-0 text-xs text-muted-foreground sm:inline">
                {formatDays(calendarFor(relationship.relatedEvent.timelineSeriesId), relationship.relatedEvent.startDay, relationship.relatedEvent.endDay)}
              </span>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-7 w-7 shrink-0 text-muted-foreground hover:text-destructive"
                aria-label={`Remove: ${relationship.label} ${relationship.relatedEvent.name}`}
                onClick={() => void handleRemove(relationship.relationshipId)}
              >
                <X aria-hidden="true" />
              </Button>
            </li>
          ))}
        </ul>
      )}

      <div className="space-y-2 rounded-md bg-muted/50 p-3">
        <p className="text-sm">
          <span className="font-medium">{event.name}</span> <span className="text-muted-foreground">{kindLabel.toLowerCase()}…</span>
        </p>
        <div className="flex flex-col gap-2 sm:flex-row">
          <Select value={kind} onValueChange={(value: StoryEventRelationKind) => setKind(value)}>
            <SelectTrigger className="sm:w-36" aria-label="Relationship">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {RELATION_KINDS.map((option) => (
                <SelectItem key={option.kind} value={option.kind}>
                  {option.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Select value={targetId} onValueChange={setTargetId}>
            <SelectTrigger className="flex-1" aria-label="Other event">
              <SelectValue placeholder={candidates.length === 0 ? 'No other events yet' : 'Choose an event'} />
            </SelectTrigger>
            <SelectContent>
              {candidates.map((candidate) => (
                <SelectItem key={candidate.id} value={String(candidate.id)}>
                  {candidate.name} · {formatDays(calendarFor(candidate.timelineSeriesId), candidate.startDay, candidate.endDay)}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Button type="button" onClick={() => void handleAdd()} disabled={isSaving || candidates.length === 0}>
            <Plus className="h-4 w-4" aria-hidden="true" /> Add
          </Button>
        </div>
        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
      </div>
    </section>
  )
}
