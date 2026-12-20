import { describe, expect, it } from 'vitest'
import { buildMentionToken, parseMentions } from '@/lib/mentions'
import { cleanMentionText, findMentionTrigger, mentionTextToDoc } from '@/lib/mentionDoc'

describe('parseMentions', () => {
  it('splits text and mentions, reading the id after the last bar', () => {
    expect(parseMentions('At {{ Strider | 17 }} and {{A|b|9}}, by {{Frodo}}.')).toEqual([
      { type: 'text', text: 'At ' },
      { type: 'mention', text: 'Strider', elementId: 17, raw: '{{ Strider | 17 }}' },
      { type: 'text', text: ' and ' },
      { type: 'mention', text: 'A|b', elementId: 9, raw: '{{A|b|9}}' },
      { type: 'text', text: ', by ' },
      { type: 'mention', text: 'Frodo', elementId: null, raw: '{{Frodo}}' },
      { type: 'text', text: '.' },
    ])
  })

  it('leaves empty and unfinished braces as text', () => {
    expect(parseMentions('{{}} and {{ }} and {{open')).toEqual([{ type: 'text', text: '{{}} and {{ }} and {{open' }])
    expect(parseMentions('{{|42}}')).toEqual([{ type: 'mention', text: '', elementId: 42, raw: '{{|42}}' }])
  })
})

describe('mention editor text', () => {
  it('writes a mention as {{text|id}}, or {{Name}} without an id', () => {
    expect(buildMentionToken(' Strider ', 17)).toBe('{{Strider|17}}')
    expect(buildMentionToken(' Bree ')).toBe('{{Bree}}')
  })

  it('finds the mention being typed', () => {
    expect(findMentionTrigger('Met {{ Ari')).toEqual({ start: 4, query: 'Ari' })
    expect(findMentionTrigger('Met {{Aria}} and')).toBeNull()
    expect(findMentionTrigger('No braces')).toBeNull()
  })

  it('drops braces from text a chip is given', () => {
    expect(cleanMentionText(' the {{Vale}} ')).toBe('the Vale')
  })

  it('makes a paragraph per line, with a chip per mention that has an id', () => {
    expect(mentionTextToDoc('At {{the Vale|1}}\n\n{{Frodo}}')).toEqual({
      type: 'doc',
      content: [
        { type: 'paragraph', content: [{ type: 'text', text: 'At ' }, { type: 'mention', attrs: { id: '1', label: 'the Vale' } }] },
        { type: 'paragraph' },
        { type: 'paragraph', content: [{ type: 'text', text: '{{Frodo}}' }] },
      ],
    })
  })
})
