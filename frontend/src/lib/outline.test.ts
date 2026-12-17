import { describe, expect, it } from 'vitest'
import type { OutlineItem } from '@/lib/outline'
import { countOutlineWords, indent, moveSibling, moveTo, normalize, outdent, outlineToText, parseOutline } from '@/lib/outline'

const outline = (...rows: [string, number][]): OutlineItem[] => rows.map(([text, depth]) => ({ id: text, text, depth }))
const shape = (items: OutlineItem[]) => items.map((item) => `${'-'.repeat(item.depth)}${item.text}`)

describe('outline', () => {
  it('reads stored JSON and ignores anything unreadable', () => {
    expect(parseOutline('[{"id":"a","text":"Arrive","depth":0},{"id":"b","text":"Rest","depth":3}]')).toEqual([
      { id: 'a', text: 'Arrive', depth: 0 },
      { id: 'b', text: 'Rest', depth: 1 },
    ])
    expect(parseOutline('not json')).toEqual([])
    expect(parseOutline('{"text":"x"}')).toEqual([])
    expect(parseOutline('')).toEqual([])
  })

  it('never lets an item be more than one level deeper than the one before', () => {
    expect(shape(normalize(outline(['a', 2], ['b', 5], ['c', 1])))).toEqual(['a', '-b', '-c'])
  })

  it('indents and outdents an item together with its children', () => {
    const items = outline(['Council', 0], ['Arrive', 0], ['Gandalf', 1], ['Bilbo', 0])
    expect(shape(indent(items, 1))).toEqual(['Council', '-Arrive', '--Gandalf', 'Bilbo'])
    // The first item has nothing to nest under.
    expect(indent(items, 0)).toBe(items)
    expect(shape(outdent(indent(items, 1), 1))).toEqual(['Council', 'Arrive', '-Gandalf', 'Bilbo'])
  })

  it('moves an item past its siblings, children included', () => {
    const items = outline(['A', 0], ['A1', 1], ['B', 0], ['C', 0])
    expect(shape(moveSibling(items, 2, -1))).toEqual(['B', 'A', '-A1', 'C'])
    expect(shape(moveSibling(items, 0, 1))).toEqual(['B', 'A', '-A1', 'C'])
    // A child can't leave its parent this way.
    expect(moveSibling(items, 1, -1)).toBe(items)
  })

  it("drags an item with its children to a new place, taking that place's depth", () => {
    const items = outline(['A', 0], ['A1', 1], ['B', 0], ['B1', 1])
    expect(shape(moveTo(items, 0, 3))).toEqual(['B', '-A', '--A1', '-B1'])
    expect(shape(moveTo(items, 2, 0))).toEqual(['B', '-B1', 'A', '-A1'])
    expect(shape(moveTo(items, 0, items.length))).toEqual(['B', '-B1', 'A', '-A1'])
    // Into its own subtree: nothing happens.
    expect(moveTo(items, 0, 1)).toBe(items)
  })

  it('reads as indented text and counts its words', () => {
    const items = outline(['Arrive at Rivendell', 0], ['Gandalf explains', 1])
    expect(outlineToText(items)).toBe('• Arrive at Rivendell\n    • Gandalf explains')
    expect(countOutlineWords(items)).toBe(5)
  })
})
