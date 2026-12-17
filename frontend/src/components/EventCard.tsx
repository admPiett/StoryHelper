import { CalendarRange, Pencil, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import type { StoryEvent } from '@/lib/api'
import { useCalendar } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'
import { cn } from '@/lib/utils'

interface EventCardProps {
  event: StoryEvent
  isSelected?: boolean
  onView: (event: StoryEvent) => void
  onEdit: (event: StoryEvent) => void
  onDelete: (event: StoryEvent) => void
}

export function EventCard({ event, isSelected, onView, onEdit, onDelete }: EventCardProps) {
  const calendar = useCalendar(event.timelineSeriesId)
  const counts = [
    event.characterIds.length > 0 && `${event.characterIds.length} character${event.characterIds.length === 1 ? '' : 's'}`,
    event.locationIds.length > 0 && `${event.locationIds.length} location${event.locationIds.length === 1 ? '' : 's'}`,
  ].filter(Boolean)

  return (
    <Card
      className={cn('flex flex-col cursor-pointer transition-shadow hover:shadow-md', isSelected && 'ring-2 ring-primary')}
      onClick={() => onView(event)}
    >
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary/10">
              <CalendarRange className="h-5 w-5 text-primary" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <CardTitle className="truncate text-base leading-tight">{event.name}</CardTitle>
              <p className="text-xs text-muted-foreground">{formatDays(calendar, event.startDay, event.endDay)}</p>
            </div>
          </div>
          <Badge variant="secondary" className="shrink-0">
            {event.type}
          </Badge>
        </div>
      </CardHeader>

      <CardContent className="flex-1 space-y-2 pb-2">
        <p className="line-clamp-3 text-sm text-muted-foreground">{event.description || 'No description provided.'}</p>
        {counts.length > 0 && <p className="text-xs text-muted-foreground">{counts.join(' · ')}</p>}
      </CardContent>

      <CardFooter className="flex justify-end gap-1 pb-2 pt-2">
        <Button
          variant="ghost"
          size="sm"
          onClick={(e) => {
            e.stopPropagation()
            onEdit(event)
          }}
        >
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" />
          Edit
        </Button>
        <Button
          variant="ghost"
          size="sm"
          className="text-destructive hover:text-destructive"
          onClick={(e) => {
            e.stopPropagation()
            onDelete(event)
          }}
        >
          <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" />
          Delete
        </Button>
      </CardFooter>
    </Card>
  )
}
