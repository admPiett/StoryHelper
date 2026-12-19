import { Link } from 'react-router-dom'
import { Landmark, Pencil } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { MentionText } from '@/components/MentionText'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { MentionReferences } from '@/components/elements/MentionReferences'
import type { OrganizationDetail } from '@/lib/api'
import { KINDS, roleLabel } from '@/lib/kinds'
import { organizationTypeLabel } from '@/lib/organizations'

interface OrganizationDetailViewProps {
  organization?: OrganizationDetail
  onEdit: (organization: OrganizationDetail) => void
}

interface Row {
  key: number
  title: string
  to: string
  meta: string
  notes?: string | null
}

export function OrganizationDetailView({ organization, onEdit }: OrganizationDetailViewProps) {
  if (!organization) {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex items-center gap-2 text-muted-foreground">
          <Landmark className="h-4 w-4" aria-hidden="true" />
          <p>Select an organization to see its details.</p>
        </div>
      </section>
    )
  }

  const roles = KINDS.ORGANIZATION.roles
  const seriesIds = organization.series.map((series) => series.id)
  const key = (important: boolean) => (important ? ' · Key' : '')
  // Books are named with their series only when it's in more than one.
  const seriesTitle = (seriesId: number) =>
    organization.series.length > 1 ? organization.series.find((series) => series.id === seriesId)?.title : undefined

  return (
    <section aria-label={`${organization.name} details`} className="space-y-5 rounded-xl border bg-card p-6 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="flex items-center gap-2 text-2xl font-semibold tracking-tight">
            <Landmark className="h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <span className="truncate">{organization.name}</span>
          </h2>
          <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
            <Badge variant="secondary">{organizationTypeLabel(organization.type)}</Badge>
            {organization.series.length === 0 ? (
              <span>No series</span>
            ) : (
              organization.series.map((series) => (
                <Link key={series.id} to={`/series/${series.id}`} className="underline-offset-4 hover:underline">
                  {series.title}
                </Link>
              ))
            )}
          </div>
        </div>
        <Button variant="outline" size="sm" onClick={() => onEdit(organization)}>
          <Pencil className="mr-1 h-4 w-4" aria-hidden="true" /> Edit
        </Button>
      </div>

      {organization.description ? (
        <MentionText
          text={organization.description}
          sourceType="ORGANIZATION"
          sourceId={organization.id}
          className="whitespace-pre-wrap text-sm text-muted-foreground"
        />
      ) : (
        <p className="text-sm text-muted-foreground">No description provided.</p>
      )}

      <Separator />

      <RowGroup
        label="Books"
        empty="Not in any book yet."
        rows={organization.books.map((book) => ({
          key: book.id,
          title: `${book.orderNumber}. ${book.title}`,
          to: `/book/${book.id}`,
          meta: [seriesTitle(book.seriesId), roleLabel(roles, book.role) + key(book.important)].filter(Boolean).join(' · '),
          notes: book.notes,
        }))}
      />
      <RowGroup
        label="Chapters"
        empty="Not in any chapter yet."
        rows={organization.chapters.map((chapter) => ({
          key: chapter.id,
          title: `${chapter.orderNumber}. ${chapter.title}`,
          to: `/chapter/${chapter.id}`,
          meta: [chapter.bookTitle, roleLabel(roles, chapter.role) + key(chapter.important)].filter(Boolean).join(' · '),
          notes: chapter.notes,
        }))}
      />

      <Separator />

      <AsOfSection seriesIds={seriesIds}>
        {(point) => (
          <ElementLinks
            element={{ id: organization.id, kind: 'ORGANIZATION', name: organization.name, seriesIds }}
            asOf={point}
          />
        )}
      </AsOfSection>

      <Separator />

      <MentionReferences elementId={organization.id} />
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
