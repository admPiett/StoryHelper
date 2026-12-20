import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import type { ElementLookup } from '@/lib/api'
import { lookupElements } from '@/lib/elementLookup'
import { KINDS } from '@/lib/kinds'
import { parseMentions } from '@/lib/mentions'

interface MentionTextProps {
  text?: string
  className?: string
}

/**
 * A description with its mentions as links to the elements they point at. A mention of an element
 * that has been deleted is shown greyed and struck through; one written by name, which only text
 * saved outside the app can have, is shown as written.
 */
export function MentionText({ text, className }: MentionTextProps) {
  const parts = useMemo(() => parseMentions(text?.trim() ?? ''), [text])
  const idsKey = useMemo(
    () =>
      [...new Set(parts.flatMap((part) => (part.type === 'mention' && part.elementId ? [part.elementId] : [])))].join(','),
    [parts],
  )
  const [found, setFound] = useState<Map<number, ElementLookup | null>>(() => new Map())

  useEffect(() => {
    if (!idsKey) {
      return
    }
    let cancelled = false
    void lookupElements(idsKey.split(',').map(Number)).then((elements) => {
      if (!cancelled) {
        setFound(elements)
      }
    })
    return () => {
      cancelled = true
    }
  }, [idsKey])

  if (!text) {
    return null
  }

  return (
    <p className={className}>
      {parts.map((part, index) => {
        if (part.type === 'text') {
          return part.text
        }
        if (part.elementId === null) {
          return (
            <span key={index} className="mention-missing text-muted-foreground" title="Not found">
              {part.raw}
            </span>
          )
        }
        // Id 0 marks a mention whose element was gone before mentions had ids.
        const element = part.elementId === 0 ? null : found.get(part.elementId)
        if (element) {
          return (
            <Link
              key={index}
              to={KINDS[element.kind].path(element.id)}
              data-element-id={element.id}
              data-kind={element.kind}
              className="underline underline-offset-2 hover:text-primary"
            >
              {part.text || element.name}
            </Link>
          )
        }
        if (element === null) {
          return (
            <span key={index} className="mention-gone text-muted-foreground line-through" title="Deleted">
              {part.text || 'Deleted'}
            </span>
          )
        }
        return <span key={index}>{part.text}</span>
      })}
    </p>
  )
}
