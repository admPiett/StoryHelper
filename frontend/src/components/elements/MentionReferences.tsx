import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import type { MentionReference, MentionSourceType } from '@/lib/api'
import { extractApiError, linkApi } from '@/lib/api'
import { mentionSourcePath } from '@/lib/mentions'

const SOURCE_LABELS: Record<MentionSourceType, string> = {
  SERIES: 'Series',
  SERIES_SETTING: 'Series settings',
  BOOK: 'Books',
  CHAPTER: 'Chapters',
  CHARACTER: 'Characters',
  LOCATION: 'Locations',
  EVENT: 'Events',
  OBJECT: 'Objects',
  ORGANIZATION: 'Organizations',
}

/** The descriptions that mention an element, grouped by what they belong to. */
export function MentionReferences({ elementId }: { elementId: number }) {
  const [references, setReferences] = useState<MentionReference[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false
    linkApi
      .getReferences(elementId)
      .then(({ data }) => {
        if (cancelled) return
        setReferences(data)
        setError(null)
      })
      .catch((err) => {
        if (cancelled) return
        setReferences([])
        setError(extractApiError(err, "Couldn't load where this is mentioned"))
      })
    return () => {
      cancelled = true
    }
  }, [elementId])

  // The server sends them by kind of source, so groups keep that order.
  const groups = new Map<MentionSourceType, MentionReference[]>()
  for (const reference of references ?? []) {
    groups.set(reference.sourceType, [...(groups.get(reference.sourceType) ?? []), reference])
  }

  return (
    <section aria-label="Mentioned in">
      <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Mentioned In</p>
      {references === null ? (
        <p className="text-sm text-muted-foreground">Loading…</p>
      ) : error ? (
        <p className="text-sm text-destructive">{error}</p>
      ) : groups.size === 0 ? (
        <p className="text-sm text-muted-foreground">No references found.</p>
      ) : (
        <div className="space-y-2 text-sm">
          {[...groups].map(([sourceType, items]) => (
            <div key={sourceType}>
              <p className="font-medium">{SOURCE_LABELS[sourceType]}</p>
              <ul className="list-disc pl-5 text-muted-foreground">
                {items.map((item) => (
                  <li key={`${sourceType}-${item.sourceId}`}>
                    <Link to={mentionSourcePath(sourceType, item.sourceId)} className="hover:underline">
                      {item.sourceTitle}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
