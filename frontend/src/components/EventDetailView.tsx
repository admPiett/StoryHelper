import { Link } from 'react-router-dom'
import { CalendarRange, Pencil } from 'lucide-react'
import { Badge, badgeVariants } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { EventRelationshipManager } from '@/components/EventRelationshipManager'
import { MentionText } from '@/components/MentionText'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { MentionReferences } from '@/components/elements/MentionReferences'
import type { StoryEventDetail, StoryEventLink } from '@/lib/api'
import { useCalendar } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'
import { cn } from '@/lib/utils'

interface EventDetailViewProps {
  event?: StoryEventDetail
  onEdit: (event: StoryEventDetail) => void
  onRelationshipsChanged: () => Promise<void>
  onOpenEvent: (eventId: number) => void
}

export function EventDetailView({ event, onEdit, onRelationshipsChanged, onOpenEvent }: EventDetailViewProps) {
  const calendar = useCalendar(event?.timelineSeriesId)
  if (!event) {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex items-center gap-2 text-muted-foreground">
          <CalendarRange className="h-4 w-4" aria-hidden="true" />
          <p>Select an event to see its details.</p>
        </div>
      </section>
    )
  }

  return (
    <section aria-label={`${event.name} details`} className="space-y-5 rounded-xl border bg-card p-6 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="text-2xl font-semibold tracking-tight">{event.name}</h2>
          <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
            <Badge variant="secondary">{event.type}</Badge>
            <span>{formatDays(calendar, event.startDay, event.endDay)}</span>
          </div>
        </div>
        <Button variant="outline" size="sm" onClick={() => onEdit(event)}>
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" /> Edit
        </Button>
      </div>

      {event.description ? (
        <MentionText
          text={event.description}
          sourceType="EVENT"
          sourceId={event.id}
          className="whitespace-pre-wrap text-sm text-muted-foreground"
        />
      ) : (
        <p className="text-sm text-muted-foreground">No description provided.</p>
      )}

      <Separator />

      <dl className="grid gap-4 sm:grid-cols-2">
        <LinkGroup label="Series" links={event.associatedSeries} toPath={(link) => `/series/${link.id}`} />
        <LinkGroup label="Books" links={event.associatedBooks} toPath={(link) => `/book/${link.id}`} />
        <LinkGroup label="Chapters" links={event.associatedChapters} toPath={(link) => (link.parentId ? `/book/${link.parentId}` : undefined)} />
      </dl>

      <Separator />

      <AsOfSection seriesIds={event.associatedSeries.map((series) => series.id)}>
        {(point) => (
          <ElementLinks
            element={{
              id: event.id,
              kind: 'EVENT',
              name: event.name,
              seriesIds: event.associatedSeries.map((series) => series.id),
            }}
            asOf={point}
          />
        )}
      </AsOfSection>

      <Separator />

      <EventRelationshipManager event={event} onChanged={onRelationshipsChanged} onOpenEvent={onOpenEvent} />

      <Separator />

      <MentionReferences elementId={event.id} />
    </section>
  )
}

function LinkGroup({
  label,
  links,
  toPath,
}: {
  label: string
  links: StoryEventLink[]
  toPath?: (link: StoryEventLink) => string | undefined
}) {
  return (
    <div>
      <dt className="mb-1 text-xs font-semibold uppercase tracking-wide text-muted-foreground">{label}</dt>
      <dd>
        {links.length === 0 ? (
          <span className="text-sm text-muted-foreground">None</span>
        ) : (
          <ul className="flex flex-wrap gap-1.5">
            {links.map((link) => {
              const path = toPath?.(link)
              return (
                <li key={link.id}>
                  {path ? (
                    <Link to={path} className={cn(badgeVariants({ variant: 'outline' }), 'hover:bg-accent')}>
                      {link.title}
                    </Link>
                  ) : (
                    <Badge variant="outline">{link.title}</Badge>
                  )}
                </li>
              )
            })}
          </ul>
        )}
      </dd>
    </div>
  )
}
