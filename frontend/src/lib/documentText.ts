import { diffLines, diffWords } from 'diff'
import type { DocumentKind } from '@/lib/api'
import { outlineToText, parseOutline } from '@/lib/outline'

/**
 * Plain text of the editor's HTML, one paragraph per line. DOMParser builds an inert document:
 * nothing in it runs or loads.
 */
export function htmlToPlainText(html: string): string {
  if (!html) return ''
  const doc = new DOMParser().parseFromString(html, 'text/html')
  const blocks = doc.body.querySelectorAll('p, h1, h2, h3, h4, h5, h6, li, blockquote > p, hr, pre')
  if (blocks.length === 0) return doc.body.textContent?.trim() ?? ''
  const lines: string[] = []
  blocks.forEach((block) => {
    if (block.tagName === 'HR') {
      lines.push('* * *')
    } else if (!block.querySelector('p, li')) {
      lines.push((block.textContent ?? '').trim())
    }
  })
  return lines.join('\n')
}

/** A document's content as comparable plain text. */
export function documentToText(kind: DocumentKind, content: string): string {
  return kind === 'outline' ? outlineToText(parseOutline(content)) : htmlToPlainText(content)
}

export interface DiffPart {
  value: string
  added?: boolean
  removed?: boolean
}

/** Outline: line by line. Text: word by word. */
export function diffDocuments(kind: DocumentKind, before: string, after: string): DiffPart[] {
  const oldText = documentToText(kind, before)
  const newText = documentToText(kind, after)
  if (kind === 'outline') {
    // End every line with a newline so adding a line at the end doesn't mark the line before it as changed.
    const terminated = (value: string) => (value ? `${value}\n` : value)
    return diffLines(terminated(oldText), terminated(newText))
  }
  return diffWords(oldText, newText)
}

export function diffStats(parts: DiffPart[]): { added: number; removed: number } {
  let added = 0
  let removed = 0
  for (const part of parts) {
    const words = part.value.split(/\s+/).filter((token) => /[\p{L}\p{N}]/u.test(token)).length
    if (part.added) added += words
    if (part.removed) removed += words
  }
  return { added, removed }
}
