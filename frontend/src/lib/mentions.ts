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

export function buildMentionToken(displayName: string): string {
  return `{{${displayName.trim()}}}`
}

export function replaceMentionQuery(
  value: string,
  context: MentionTriggerContext,
  displayName: string,
): string {
  if (!context.isTriggered || context.triggerStart < 0) {
    return value
  }

  const prefix = value.slice(0, context.triggerStart)
  const suffix = value.slice(context.cursorPosition)
  return `${prefix}${buildMentionToken(displayName)}${suffix}`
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
