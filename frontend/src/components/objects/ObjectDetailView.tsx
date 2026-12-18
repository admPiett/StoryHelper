import { Link } from 'react-router-dom'
import { Package, Pencil } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { ObjectIcon } from '@/components/objects/ObjectIcon'
import { MentionText } from '@/components/MentionText'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { MentionReferences } from '@/components/elements/MentionReferences'
import type { StoryObjectDetail } from '@/lib/api'
import { KINDS, roleLabel } from '@/lib/kinds'
import { categoryLabel } from '@/lib/objects'

interface ObjectDetailViewProps {
  object?: StoryObjectDetail
  onEdit: (object: StoryObjectDetail) => void
}

interface Row {
  key: number
  title: string
  to: string
  meta: string
  notes?: string | null
}

export function ObjectDetailView({ object, onEdit }: ObjectDetailViewProps) {
  if (!object) {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex items-center gap-2 text-muted-foreground">
          <Package className="h-4 w-4" aria-hidden="true" />
          <p>Select an object to see its details.</p>
        </div>
      </section>
    )
  }

  const key = (important: boolean) => (important ? ' · Key' : '')

  return (
    <section aria-label={`${object.name} details`} className="space-y-5 rounded-xl border bg-card p-6 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="flex items-center gap-2 text-2xl font-semibold tracking-tight">
            <ObjectIcon category={object.category} className="h-5 w-5 shrink-0 text-primary" />
            <span className="truncate">{object.name}</span>
          </h2>
          <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
            <Badge variant="secondary">{categoryLabel(object.category)}</Badge>
            <Link to={`/series/${object.seriesId}`} className="underline-offset-4 hover:underline">
              {object.seriesTitle}
            </Link>
          </div>
        </div>
        <Button variant="outline" size="sm" onClick={() => onEdit(object)}>
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" /> Edit
        </Button>
      </div>

      {object.description ? (
        <MentionText
          text={object.description}
          sourceType="OBJECT"
          sourceId={object.id}
          className="whitespace-pre-wrap text-sm text-muted-foreground"
        />
      ) : (
        <p className="text-sm text-muted-foreground">No description provided.</p>
      )}

      <Separator />

      <RowGroup
        label="Books"
        empty="Not in any book yet."
        rows={object.books.map((book) => ({
          key: book.id,
          title: `${book.orderNumber}. ${book.title}`,
          to: `/book/${book.id}`,
          meta: roleLabel(KINDS.OBJECT.roles, book.role) + key(book.important),
          notes: book.notes,
        }))}
      />
      <RowGroup
        label="Chapters"
        empty="Not in any chapter yet."
        rows={object.chapters.map((chapter) => ({
          key: chapter.id,
          title: `${chapter.orderNumber}. ${chapter.title}`,
          to: `/chapter/${chapter.id}`,
          meta: [chapter.bookTitle, roleLabel(KINDS.OBJECT.roles, chapter.role) + key(chapter.important)].filter(Boolean).join(' · '),
          notes: chapter.notes,
        }))}
      />

      <Separator />

      <AsOfSection seriesIds={[object.seriesId]}>
        {(point) => (
          <ElementLinks element={{ id: object.id, kind: 'OBJECT', name: object.name, seriesIds: [object.seriesId] }} asOf={point} />
        )}
      </AsOfSection>

      <Separator />

      <MentionReferences elementId={object.id} />
    </section>
  )
}

function RowGroup({ label, rows, empty }: { label: string; rows: Row[]; empty: string }) {
  return (
    <div>
      <h3 className="mb-2 text-sm font-semibold">{label}</h3>
      {rows.length === 0 ? (
        <p className="text-sm text-muted-foreground">{empty}</p>
      ) : (
        <ul className="space-y-2">
          {rows.map((row) => (
            <li key={row.key} className="text-sm">
              <Link to={row.to} className="font-medium underline-offset-4 hover:underline">
                {row.title}
              </Link>
              <span className="text-muted-foreground"> · {row.meta}</span>
              {row.notes && <p className="whitespace-pre-wrap text-muted-foreground">{row.notes}</p>}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
