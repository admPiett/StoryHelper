import { createContext } from 'react'
import type { JSONContent } from '@tiptap/react'
import { parseMentions } from '@/lib/mentions'

/**
 * A description as the mention editor holds it: a paragraph per line, with a mention node for each
 * {{text|id}}. A mention written by name, {{Name}}, stays as text: saving finds its element.
 */
export function mentionTextToDoc(text: string): JSONContent {
  return {
    type: 'doc',
    content: (text ?? '').split(/\r?\n/).map((line) => {
      const content: JSONContent[] = parseMentions(line).flatMap((part): JSONContent[] => {
        if (part.type === 'text') {
          return part.text ? [{ type: 'text', text: part.text }] : []
        }
        return part.elementId === null
          ? [{ type: 'text', text: part.raw }]
          : [{ type: 'mention', attrs: { id: String(part.elementId), label: part.text } }]
      })
      return content.length ? { type: 'paragraph', content } : { type: 'paragraph' }
    }),
  }
}

/** Text a writer gives a mention: braces would end it early, so they're dropped. */
export function cleanMentionText(text: string): string {
  return text.replace(/\{\{|\}\}/g, '').trim()
}

/**
 * Where a mention being typed starts: the last {{ before the cursor in the same run of text, with no
 * }} after it. What follows it is the query for suggestions.
 */
export function findMentionTrigger(textBefore: string): { start: number; query: string } | null {
  const start = textBefore.lastIndexOf('{{')
  if (start < 0) {
    return null
  }
  const query = textBefore.slice(start + 2)
  return query.includes('}}') ? null : { start, query: query.trimStart() }
}

/** A chip being given its own text: what it shows now, the element's name, and how to change it. */
export interface ChipEdit {
  label: string
  /** The element's name; null if it's gone or not looked up yet. */
  name: string | null
  update: (label: string) => void
}

/** What the editor does when a chip is clicked: offer to change the chip's text. */
export const ChipEditContext = createContext<((edit: ChipEdit) => void) | null>(null)
