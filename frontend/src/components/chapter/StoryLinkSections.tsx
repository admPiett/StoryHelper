import { useCallback } from 'react'
import type { LinkCandidate } from '@/components/chapter/LinkSection'
import { LinkSection } from '@/components/chapter/LinkSection'
import type { ChapterLinkRequest, ElementKind, ElementLink, StoryCalendar } from '@/lib/api'
import { elementApi } from '@/lib/api'
import type { ElementParent, KindDefinition } from '@/lib/kinds'
import { KIND_LIST, describeElement, elementsOf, typeLabel } from '@/lib/kinds'
import { useCalendars } from '@/hooks/useCalendars'

/** What a page adds to one kind's section. */
export interface SectionExtras {
  /** Buttons beside the heading. */
  actions?: React.ReactNode
  /** Change it to load the section's choices again, e.g. after creating an element. */
  candidatesVersion?: number
}

interface StoryLinkSectionsProps {
  parent: ElementParent
  seriesId: number
  elements: ElementLink[]
  onSave: (elementId: number, request: ChapterLinkRequest) => Promise<void>
  onRemove: (elementId: number) => Promise<void>
  extras?: Partial<Record<ElementKind, SectionExtras>>
}

/** The Details page of a chapter or book: a section for each kind of element, and how each one features. */
export function StoryLinkSections({ parent, seriesId, elements, onSave, onRemove, extras }: StoryLinkSectionsProps) {
  const calendarFor = useCalendars([seriesId, ...elements.map((element) => element.timelineSeriesId)])
  return (
    <div className="space-y-6">
      {KIND_LIST.map((kind) => (
        <KindSection
          key={kind.kind}
          kind={kind}
          parent={parent}
          seriesId={seriesId}
          elements={elementsOf(elements, kind.kind)}
          calendarFor={calendarFor}
          onSave={onSave}
          onRemove={onRemove}
          extras={extras?.[kind.kind]}
        />
      ))}
    </div>
  )
}

function KindSection({
  kind,
  parent,
  seriesId,
  elements,
  calendarFor,
  onSave,
  onRemove,
  extras,
}: {
  kind: KindDefinition
  parent: ElementParent
  seriesId: number
  elements: ElementLink[]
  calendarFor: (seriesId?: number | null) => StoryCalendar | null | undefined
  onSave: (elementId: number, request: ChapterLinkRequest) => Promise<void>
  onRemove: (elementId: number) => Promise<void>
  extras?: SectionExtras
}) {
  const loadCandidates = useCallback(async (): Promise<LinkCandidate[]> => {
    // A kind with one series can only join that series' chapters and books.
    const candidates = await elementApi.listAll({ kind: kind.kind, seriesId: kind.singleSeries ? seriesId : undefined })
    return candidates.map((candidate) => ({
      id: candidate.id,
      name: candidate.name,
      meta: typeLabel(candidate.kind, candidate.type),
      inSeries: candidate.seriesIds.includes(seriesId),
    }))
  }, [kind, seriesId])
  const Icon = kind.icon

  return (
    <LinkSection
      parentNoun={parent}
      title={kind.plural}
      description={kind.details[parent]}
      icon={<Icon className="h-5 w-5 text-muted-foreground" aria-hidden="true" />}
      noun={kind.noun}
      roles={kind.roles}
      defaultRole={kind.defaultRole}
      showImportant={kind.keyFlag}
      items={elements.map((element) => ({
        id: element.id,
        name: element.name,
        meta: describeElement(element, calendarFor(element.timelineSeriesId)),
        href: kind.path?.(element.id),
        role: element.role,
        important: kind.keyFlag ? element.important : undefined,
        notes: element.notes,
      }))}
      loadCandidates={loadCandidates}
      candidatesVersion={extras?.candidatesVersion}
      onSave={onSave}
      onRemove={onRemove}
      actions={extras?.actions}
    />
  )
}
