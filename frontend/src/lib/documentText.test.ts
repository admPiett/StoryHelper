import { describe, expect, it } from 'vitest'
import { diffDocuments, diffStats, htmlToPlainText } from '@/lib/documentText'

describe('documentText', () => {
  it('turns editor HTML into one line per paragraph, with scene breaks', () => {
    const html =
      '<h2>Part one</h2><p>It was <strong>dark</strong>.</p><hr><ul><li><p>a list item</p></li></ul><blockquote><p>A quote</p></blockquote>'
    expect(htmlToPlainText(html)).toBe('Part one\nIt was dark.\n* * *\na list item\nA quote')
    expect(htmlToPlainText('')).toBe('')
  })

  it('compares text word by word and outlines line by line', () => {
    const text = diffDocuments('text', '<p>The ring was cold.</p>', '<p>The ring was heavy and cold.</p>')
    expect(text.filter((part) => part.added).map((part) => part.value.trim())).toEqual(['heavy and'])
    expect(diffStats(text)).toEqual({ added: 2, removed: 0 })

    const before = JSON.stringify([{ id: 'a', text: 'Arrive', depth: 0 }])
    const after = JSON.stringify([
      { id: 'a', text: 'Arrive', depth: 0 },
      { id: 'b', text: 'Council', depth: 1 },
    ])
    const lines = diffDocuments('outline', before, after)
    expect(lines.filter((part) => part.added).map((part) => part.value)).toEqual(['    • Council\n'])
  })
})
