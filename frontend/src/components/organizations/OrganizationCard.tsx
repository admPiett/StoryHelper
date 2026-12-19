import { Landmark, Pencil, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import type { Organization } from '@/lib/api'
import { organizationTypeLabel } from '@/lib/organizations'
import { cn } from '@/lib/utils'

interface OrganizationCardProps {
  organization: Organization
  /** Series titles by id, to say which series it's in. */
  seriesTitles: Map<number, string>
  isSelected?: boolean
  onView: (organization: Organization) => void
  onEdit: (organization: Organization) => void
  onDelete: (organization: Organization) => void
}

function plural(count: number, noun: string) {
  return `${count} ${noun}${count === 1 ? '' : 's'}`
}

export function OrganizationCard({ organization, seriesTitles, isSelected, onView, onEdit, onDelete }: OrganizationCardProps) {
  const counts = [
    organization.bookCount > 0 && plural(organization.bookCount, 'book'),
    organization.chapterCount > 0 && plural(organization.chapterCount, 'chapter'),
  ].filter(Boolean)
  const series = organization.seriesIds.map((id) => seriesTitles.get(id)).filter(Boolean)

  return (
    <Card
      className={cn('flex flex-col cursor-pointer transition-shadow hover:shadow-md', isSelected && 'ring-2 ring-primary')}
      onClick={() => onView(organization)}
    >
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary/10">
              <Landmark className="h-5 w-5 text-primary" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <CardTitle className="truncate text-base leading-tight">{organization.name}</CardTitle>
              <p className="truncate text-xs text-muted-foreground">
                {organization.seriesIds.length === 0 ? 'No series' : series.join(', ') || plural(organization.seriesIds.length, 'series')}
              </p>
            </div>
          </div>
          <Badge variant="secondary" className="shrink-0">
            {organizationTypeLabel(organization.type)}
          </Badge>
        </div>
      </CardHeader>

      <CardContent className="flex-1 space-y-2 pb-2">
        <p className="line-clamp-3 text-sm text-muted-foreground">{organization.description || 'No description provided.'}</p>
        {counts.length > 0 && <p className="text-xs text-muted-foreground">{counts.join(' · ')}</p>}
      </CardContent>

      <CardFooter className="flex justify-end gap-1 pb-2 pt-2">
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Edit ${organization.name}`}
          onClick={(e) => {
            e.stopPropagation()
            onEdit(organization)
          }}
        >
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" />
          Edit
        </Button>
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Delete ${organization.name}`}
          className="text-destructive hover:text-destructive"
          onClick={(e) => {
            e.stopPropagation()
            onDelete(organization)
          }}
        >
          <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" />
          Delete
        </Button>
      </CardFooter>
    </Card>
  )
}
