import { useCallback, useEffect, useState } from 'react'
import { toast } from 'sonner'
import type { LinkCandidate } from '@/components/chapter/LinkSection'
import { LinkSection } from '@/components/chapter/LinkSection'
import type { ElementKind, LinkedElement, LinkRequest } from '@/lib/api'
import { elementApi, extractApiError, linkApi } from '@/lib/api'
import { KINDS, typeLabel } from '@/lib/kinds'
import type { LinkSide } from '@/lib/links'
import { linkSides } from '@/lib/links'

/** The element whose links are shown. */
export interface LinkedFrom {
  id: number
  kind: ElementKind
  name: string
  /** The series it's in, to list those series' elements first when adding links. */
  seriesIds: number[]
}

/**
 * An element's links to other kinds: a section for each kind it can be linked to, with how each one
 * is linked, notes, and adding more. A link made here shows on the other element's page too.
 */
export function ElementLinks({ element }: { element: LinkedFrom }) {
  const [links, setLinks] = useState<LinkedElement[] | null>(null)

  useEffect(() => {
    let cancelled = false
    linkApi
      .getAll(element.id)
      .then(({ data }) => !cancelled && setLinks(data))
      .catch((err) => {
        if (cancelled) return
        setLinks([])
        toast.error(extractApiError(err, `Couldn't load the links of ${element.name}`))
      })
    return () => {
      cancelled = true
    }
  }, [element.id, element.name])

  const save = useCallback(
    async (otherId: number, request: LinkRequest) => {
      const { data } = await linkApi.save(element.id, otherId, { role: request.role, notes: request.notes })
      setLinks(data)
    },
    [element.id],
  )

  const remove = useCallback(
    async (otherId: number) => {
      const { data } = await linkApi.remove(element.id, otherId)
      setLinks(data)
    },
    [element.id],
  )

  return (
    <div className="space-y-4">
      {linkSides(element.kind).map((side) => (
        <LinksToKind
          key={side.other}
          element={element}
          side={side}
          links={links === null ? null : links.filter((link) => link.kind === side.other)}
          onSave={save}
          onRemove={remove}
        />
      ))}
    </div>
  )
}

function LinksToKind({
  element,
  side,
  links,
  onSave,
  onRemove,
}: {
  element: LinkedFrom
  side: LinkSide
  links: LinkedElement[] | null
  onSave: (otherId: number, request: LinkRequest) => Promise<void>
  onRemove: (otherId: number) => Promise<void>
}) {
  const other = KINDS[side.other]
  const own = KINDS[element.kind]
  // Two kinds that are each in exactly one series can only be linked within it.
  const sameSeriesOnly = own.singleSeries && other.singleSeries
  const seriesKey = element.seriesIds.join(',')

  const loadCandidates = useCallback(async (): Promise<LinkCandidate[]> => {
    const seriesIds = seriesKey ? seriesKey.split(',').map(Number) : []
    const candidates = await elementApi.listAll({ kind: side.other, seriesId: sameSeriesOnly ? seriesIds[0] : undefined })
    return candidates
      .filter((candidate) => candidate.id !== element.id)
      .map((candidate) => ({
        id: candidate.id,
        name: candidate.name,
        meta: typeLabel(candidate.kind, candidate.type),
        inSeries: candidate.seriesIds.some((id) => seriesIds.includes(id)),
      }))
  }, [element.id, side.other, sameSeriesOnly, seriesKey])

  const Icon = other.icon
  return (
    <LinkSection
      parentNoun={own.noun}
      title={other.plural}
      description={side.description}
      icon={<Icon className="h-4 w-4" aria-hidden="true" />}
      noun={other.noun}
      roles={side.roles}
      defaultRole={side.defaultRole}
      showImportant={false}
      headingLevel="h3"
      items={(links ?? []).map((link) => ({
        id: link.id,
        name: link.name,
        meta: typeLabel(link.kind, link.type),
        href: other.path(link.id),
        role: link.role,
        notes: link.notes,
      }))}
      loadCandidates={loadCandidates}
      onSave={onSave}
      onRemove={onRemove}
      notesPlaceholder={(name) => `How ${name} and ${element.name} are linked…`}
      notesLabel={(name) => `Notes on ${name}`}
      removedMessage={(name) => `Unlinked ${name} from ${element.name}`}
    />
  )
}
