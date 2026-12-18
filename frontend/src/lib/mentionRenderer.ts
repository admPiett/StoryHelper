import type { RenderedMentionSegment } from './api'
import { KINDS } from './kinds'

function escapeHtml(text: string): string {
  return text
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

/**
 * Converts rendered mention segments into a safe HTML string for display surfaces. A mention links
 * to the page of the element it names, whatever its kind.
 */
export function renderMentionSegments(segments: RenderedMentionSegment[]): string {
  if (!segments.length) {
    return ''
  }

  return segments
    .map((segment) => {
      const safeText = escapeHtml(segment.text)
      if (segment.type === 'MENTION_LINK' && segment.elementId !== undefined && segment.kind) {
        const href = escapeHtml(KINDS[segment.kind].path(segment.elementId))
        return `<a href="${href}" data-element-id="${segment.elementId}" data-kind="${segment.kind}">${safeText}</a>`
      }
      if (segment.type === 'MENTION_MISSING') {
        return `<span class="mention-missing">${safeText}</span>`
      }
      return safeText
    })
    .join('')
}
