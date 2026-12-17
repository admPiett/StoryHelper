import { Pencil, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { ObjectIcon } from '@/components/objects/ObjectIcon'
import type { StoryObject } from '@/lib/api'
import { categoryLabel } from '@/lib/objects'
import { cn } from '@/lib/utils'

interface ObjectCardProps {
  object: StoryObject
  isSelected?: boolean
  onView: (object: StoryObject) => void
  onEdit: (object: StoryObject) => void
  onDelete: (object: StoryObject) => void
}

function plural(count: number, noun: string) {
  return `${count} ${noun}${count === 1 ? '' : 's'}`
}

export function ObjectCard({ object, isSelected, onView, onEdit, onDelete }: ObjectCardProps) {
  const counts = [
    object.characterCount > 0 && plural(object.characterCount, 'character'),
    object.bookCount > 0 && plural(object.bookCount, 'book'),
    object.chapterCount > 0 && plural(object.chapterCount, 'chapter'),
  ].filter(Boolean)

  return (
    <Card
      className={cn('flex flex-col cursor-pointer transition-shadow hover:shadow-md', isSelected && 'ring-2 ring-primary')}
      onClick={() => onView(object)}
    >
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary/10">
              <ObjectIcon category={object.category} className="h-5 w-5 text-primary" />
            </div>
            <div className="min-w-0">
              <CardTitle className="truncate text-base leading-tight">{object.name}</CardTitle>
              <p className="truncate text-xs text-muted-foreground">
                {object.owners.length > 0 ? `Owned by ${object.owners.join(', ')}` : 'No owner'}
              </p>
            </div>
          </div>
          <Badge variant="secondary" className="shrink-0">
            {categoryLabel(object.category)}
          </Badge>
        </div>
      </CardHeader>

      <CardContent className="flex-1 space-y-2 pb-2">
        <p className="line-clamp-3 text-sm text-muted-foreground">{object.description || 'No description provided.'}</p>
        {counts.length > 0 && <p className="text-xs text-muted-foreground">{counts.join(' · ')}</p>}
      </CardContent>

      <CardFooter className="flex justify-end gap-1 pb-2 pt-2">
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Edit ${object.name}`}
          onClick={(e) => {
            e.stopPropagation()
            onEdit(object)
          }}
        >
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" />
          Edit
        </Button>
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Delete ${object.name}`}
          className="text-destructive hover:text-destructive"
          onClick={(e) => {
            e.stopPropagation()
            onDelete(object)
          }}
        >
          <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" />
          Delete
        </Button>
      </CardFooter>
    </Card>
  )
}
