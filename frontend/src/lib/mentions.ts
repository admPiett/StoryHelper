import type { MentionSourceType } from '@/lib/api'
import { KINDS } from '@/lib/kinds'

export interface MentionTriggerContext {
  isTriggered: boolean
  query: string
  triggerStart: number
  cursorPosition: number
}

/**
 * Detects whether the current cursor is inside a mention trigger like "{{name".
 */
export function getMentionTriggerContext(value: string, cursorPosition: number): MentionTriggerContext {
  const safeValue = value ?? ''
  const safeCursor = Math.max(0, Math.min(cursorPosition, safeValue.length))
  const textBeforeCursor = safeValue.slice(0, safeCursor)
  const triggerStart = textBeforeCursor.lastIndexOf('{{')

  if (triggerStart < 0) {
    return {
      isTriggered: false,
      query: '',
      triggerStart: -1,
      cursorPosition: safeCursor,
    }
  }

  const textAfterTrigger = textBeforeCursor.slice(triggerStart + 2)
  if (textAfterTrigger.includes('}}')) {
    return {
      isTriggered: false,
      query: '',
      triggerStart: -1,
      cursorPosition: safeCursor,
    }
  }

  return {
    isTriggered: true,
    query: textAfterTrigger.trimStart(),
    triggerStart,
    cursorPosition: safeCursor,
  }
}

/** A mention as it's stored: {{text|id}}, or {{Name}} for one by name. */
export function buildMentionToken(displayName: string, elementId?: number): string {
  return elementId === undefined ? `{{${displayName.trim()}}}` : `{{${displayName.trim()}|${elementId}}}`
}

export function replaceMentionQuery(
  value: string,
  context: MentionTriggerContext,
  displayName: string,
  elementId?: number,
): string {
  if (!context.isTriggered || context.triggerStart < 0) {
    return value
  }

  const prefix = value.slice(0, context.triggerStart)
  const suffix = value.slice(context.cursorPosition)
  return `${prefix}${buildMentionToken(displayName, elementId)}${suffix}`
}

/**
 * A piece of a description: plain text, or a mention with the text it shows and the id of the
 * element it points at (null for one written by name).
 */
export type MentionPart =
  | { type: 'text'; text: string }
  | { type: 'mention'; text: string; elementId: number | null; raw: string }

const MENTION = /\{\{(.*?)\}\}/g
const WITH_ID = /^(.*)\|\s*(\d{1,18})\s*$/

/** Splits a description into text and mentions, by the same rules as the server. */
export function parseMentions(value: string): MentionPart[] {
  const parts: MentionPart[] = []
  let cursor = 0
  for (const match of value.matchAll(MENTION)) {
    const inner = match[1] ?? ''
    const withId = WITH_ID.exec(inner)
    if (!withId && !inner.trim()) {
      continue
    }
    const start = match.index ?? 0
    if (start > cursor) {
      parts.push({ type: 'text', text: value.slice(cursor, start) })
    }
    parts.push(
      withId
        ? { type: 'mention', text: withId[1].trim(), elementId: Number(withId[2]), raw: match[0] }
        : { type: 'mention', text: inner.trim(), elementId: null, raw: match[0] },
    )
    cursor = start + match[0].length
  }
  if (cursor < value.length) {
    parts.push({ type: 'text', text: value.slice(cursor) })
  }
  return parts
}

/** Where a description lives: the series' About page, the book or chapter page, or the element's own page. */
export function mentionSourcePath(sourceType: MentionSourceType, sourceId: number): string {
  switch (sourceType) {
    case 'SERIES':
    case 'SERIES_SETTING':
      return `/series/${sourceId}/about`
    case 'BOOK':
      return `/book/${sourceId}`
    case 'CHAPTER':
      return `/chapter/${sourceId}`
    default:
      return KINDS[sourceType].path(sourceId)
  }
}
