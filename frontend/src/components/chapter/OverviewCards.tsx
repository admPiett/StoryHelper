import { Link } from 'react-router-dom'
import { Card } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import type { ChapterDocumentSummary, ElementLink } from '@/lib/api'
import { formatTimestamp } from '@/lib/format'
import type { ElementParent } from '@/lib/kinds'
import { KIND_LIST, describeElement, elementsOf, roleLabel } from '@/lib/kinds'
import { useCalendars } from '@/hooks/useCalendars'

export function EmptyText({ children }: { children: React.ReactNode }) {
  return <span className="text-sm italic text-muted-foreground">{children}</span>
}

/** A document's word count and save state, linking to its tab. */
export function ProgressTile({
  icon,
  title,
  summary,
  to,
  emptyText,
  footnote,
}: {
  icon: React.ReactNode
  title: string
  summary: ChapterDocumentSummary
  to: string
  emptyText: string
  /** Replaces the "Last saved…" line. */
  footnote?: React.ReactNode
}) {
  return (
    <Link to={to} className="block rounded-lg border p-4 transition-colors hover:bg-muted/50">
      <div className="flex items-center gap-2 font-medium">
        {icon} {title}
      </div>
      {summary.updatedAt ? (
        <>
          <p className="mt-2 text-2xl font-semibold tabular-nums">
            {summary.wordCount.toLocaleString()} <span className="text-sm font-normal text-muted-foreground">words</span>
          </p>
          <p className="text-xs text-muted-foreground">
            {footnote ?? (
              <>
                Last saved {formatTimestamp(summary.updatedAt)} · {summary.versionCount}{' '}
                {summary.versionCount === 1 ? 'version' : 'versions'}
              </>
            )}
          </p>
        </>
      ) : (
        <p className="mt-2 text-sm text-muted-foreground">{emptyText}</p>
      )}
    </Link>
  )
}

export interface HighlightItem {
  key: number
  title: React.ReactNode
  meta?: string
  notes?: string | null
}

/** A short list of what matters most, with a way to add more. */
export function HighlightCard({
  title,
  icon,
  items,
  empty,
  detailsPath,
}: {
  title: string
  icon: React.ReactNode
  items: HighlightItem[]
  empty: string
  detailsPath: string
}) {
  return (
    <Card className="p-5">
      <h2 className="mb-3 flex items-center gap-2 font-semibold">
        {icon} {title}
        {items.length > 0 && <Badge variant="secondary">{items.length}</Badge>}
      </h2>
      {items.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          {empty}{' '}
          <Link to={detailsPath} className="text-foreground underline-offset-4 hover:underline">
            Add on the Details page
          </Link>
        </p>
      ) : (
        <ul className="space-y-3">
          {items.map((item) => (
            <li key={item.key}>
              <p className="text-sm font-medium">{item.title}</p>
              {item.meta && <p className="text-xs text-muted-foreground">{item.meta}</p>}
              {item.notes && <p className="mt-0.5 line-clamp-3 text-sm text-muted-foreground">{item.notes}</p>}
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

/** A card for each kind: the elements that matter most in the chapter or book, as each kind picks them. */
export function ElementHighlights({
  parent,
  elements,
  detailsPath,
}: {
  parent: ElementParent
  elements: ElementLink[]
  detailsPath: string
}) {
  const calendarFor = useCalendars(elements.map((element) => element.timelineSeriesId))
  return (
    <>
      {KIND_LIST.map((kind) => {
        const highlight = kind.highlights[parent]
        const Icon = highlight.icon
        return (
          <HighlightCard
            key={kind.kind}
            title={highlight.title}
            icon={<Icon className="h-4 w-4" aria-hidden="true" />}
            empty={highlight.empty}
            detailsPath={detailsPath}
            items={elementsOf(elements, kind.kind)
              .filter(highlight.picks)
              .map((element) => {
                const href = kind.path?.(element.id)
                const role = highlight.showsRole ? roleLabel(kind.roles, element.role) : undefined
                return {
                  key: element.id,
                  title: href ? (
                    <Link to={href} className="hover:underline">
                      {element.name}
                    </Link>
                  ) : (
                    element.name
                  ),
                  meta: [role, describeElement(element, calendarFor(element.timelineSeriesId))].filter(Boolean).join(' · ') || undefined,
                  notes: element.notes,
                }
              })}
          />
        )
      })}
    </>
  )
}
