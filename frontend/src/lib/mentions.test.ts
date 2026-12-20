import { describe, expect, it } from 'vitest'
import { buildMentionToken, getMentionTriggerContext, parseMentions, replaceMentionQuery } from '@/lib/mentions'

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

describe('choosing a suggestion', () => {
  it('writes the chosen element with its id in place of what was typed', () => {
    const value = 'Met {{Ari and left'
    const context = getMentionTriggerContext(value, 'Met {{Ari'.length)
    expect(replaceMentionQuery(value, context, 'Aria Vale', 42)).toBe('Met {{Aria Vale|42}} and left')
    expect(buildMentionToken(' Bree ')).toBe('{{Bree}}')
  })
})
