import { describe, expect, it } from 'vitest'
import { renderMentionSegments } from '@/lib/mentionRenderer'

describe('mentionRenderer', () => {
  it('renders link and plain text fallbacks', () => {
    const html = renderMentionSegments([
      { type: 'TEXT', text: 'Hello ' },
      { type: 'MENTION_LINK', text: '{{Aria Vale}}', characterId: 10, href: '/characters/10' },
      { type: 'TEXT', text: ' and ' },
      { type: 'MENTION_MISSING', text: '{{Unknown}}' },
    ])

    expect(html).toContain('<a href="/characters/10"')
    expect(html).toContain('{{Aria Vale}}</a>')
    expect(html).toContain('<span class="mention-missing">{{Unknown}}</span>')
  })
})
