import { MapPinned, Pencil, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import type { Location } from '@/lib/api'

interface LocationCardProps {
  location: Location
  onView: (location: Location) => void
  onEdit: (location: Location) => void
  onDelete: (location: Location) => void
}

export function LocationCard({ location, onView, onEdit, onDelete }: LocationCardProps) {
  const isOrphaned = location.seriesIds.length === 0 && location.bookIds.length === 0

  return (
    <Card className="flex flex-col hover:shadow-md transition-shadow cursor-pointer" onClick={() => onView(location)}>
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <div className="h-10 w-10 rounded-full bg-primary/10 flex items-center justify-center shrink-0">
              <MapPinned className="h-5 w-5 text-primary" />
            </div>
            <div>
              <CardTitle className="text-base leading-tight">{location.name}</CardTitle>
              <p className="text-xs text-muted-foreground">{location.type}</p>
            </div>
          </div>
          <div className="flex flex-wrap justify-end gap-1">
            {isOrphaned && <Badge variant="secondary">Orphaned</Badge>}
            {!isOrphaned && location.seriesIds.length > 0 && <Badge variant="outline">{location.seriesIds.length} series</Badge>}
            {!isOrphaned && location.bookIds.length > 0 && <Badge variant="outline">{location.bookIds.length} books</Badge>}
          </div>
        </div>
      </CardHeader>

      <CardContent className="flex-1 pb-2">
        <p className="text-sm text-muted-foreground line-clamp-3">
          {location.description || 'No description provided.'}
        </p>
      </CardContent>

      <CardFooter className="pt-2 pb-2 flex justify-end gap-1">
        <Button
          variant="ghost"
          size="sm"
          onClick={(event) => {
            event.stopPropagation()
            onView(location)
          }}
        >
          View
        </Button>
        <Button
          variant="ghost"
          size="sm"
          onClick={(event) => {
            event.stopPropagation()
            onEdit(location)
          }}
        >
          <Pencil className="h-4 w-4 mr-1" />
          Edit
        </Button>
        <Button
          variant="ghost"
          size="sm"
          className="text-destructive hover:text-destructive"
          onClick={(event) => {
            event.stopPropagation()
            onDelete(location)
          }}
        >
          <Trash2 className="h-4 w-4 mr-1" />
          Delete
        </Button>
      </CardFooter>
    </Card>
  )
}
