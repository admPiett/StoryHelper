import { describe, expect, it } from 'vitest'
import { renderMentionSegments } from '@/lib/mentionRenderer'

describe('mentionRenderer', () => {
  it('links each mention to its element’s page, and keeps missing ones as text', () => {
    const html = renderMentionSegments([
      { type: 'TEXT', text: 'Hello ' },
      { type: 'MENTION_LINK', text: '{{Aria Vale}}', elementId: 10, kind: 'CHARACTER' },
      { type: 'TEXT', text: ' at ' },
      { type: 'MENTION_LINK', text: '{{The Prancing Pony}}', elementId: 11, kind: 'LOCATION' },
      { type: 'TEXT', text: ' with ' },
      { type: 'MENTION_LINK', text: '{{Sting}}', elementId: 12, kind: 'OBJECT' },
      { type: 'TEXT', text: ' and ' },
      { type: 'MENTION_MISSING', text: '{{Unknown}}' },
    ])

    expect(html).toContain('<a href="/characters/10" data-element-id="10" data-kind="CHARACTER">{{Aria Vale}}</a>')
    expect(html).toContain('<a href="/locations?location=11"')
    expect(html).toContain('<a href="/objects?object=12"')
    expect(html).toContain('<span class="mention-missing">{{Unknown}}</span>')
  })

  it('escapes text', () => {
    expect(renderMentionSegments([{ type: 'TEXT', text: '<b>"hi"</b>' }])).toBe('&lt;b&gt;&quot;hi&quot;&lt;/b&gt;')
  })
})
