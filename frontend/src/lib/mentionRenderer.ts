import type { RenderedMentionSegment } from './api'

function escapeHtml(text: string): string {
  return text
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

/**
 * Converts rendered mention segments into a safe HTML string for display surfaces.
 */
export function renderMentionSegments(segments: RenderedMentionSegment[]): string {
  if (!segments.length) {
    return ''
  }

  return segments
    .map((segment) => {
      const safeText = escapeHtml(segment.text)
      if (segment.type === 'MENTION_LINK' && segment.href) {
        const safeHref = escapeHtml(segment.href)
        return `<a href="${safeHref}" data-character-id="${segment.characterId ?? ''}">${safeText}</a>`
      }
      if (segment.type === 'MENTION_MISSING') {
        return `<span class="mention-missing">${safeText}</span>`
      }
      return safeText
    })
    .join('')
}
