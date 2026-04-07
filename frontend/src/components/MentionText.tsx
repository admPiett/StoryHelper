import { useEffect, useState } from 'react'
import { mentionApi, type MentionSourceType } from '@/lib/api'
import { renderMentionSegments } from '@/lib/mentionRenderer'

interface MentionTextProps {
  text?: string
  sourceType: MentionSourceType
  sourceId: number
  className?: string
}

export function MentionText({ text, sourceType, sourceId, className }: MentionTextProps) {
  const [html, setHtml] = useState('')

  useEffect(() => {
    const sourceText = text?.trim()
    if (!sourceText) {
      setHtml('')
      return
    }

    let cancelled = false
    const load = async () => {
      try {
        const { data } = await mentionApi.previewDescriptionRender({
          sourceType,
          sourceId,
          description: sourceText,
        })
        if (!cancelled) {
          setHtml(renderMentionSegments(data))
        }
      } catch {
        if (!cancelled) {
          setHtml(sourceText)
        }
      }
    }

    void load()
    return () => {
      cancelled = true
    }
  }, [text, sourceType, sourceId])

  if (!text) {
    return null
  }

  return <p className={className} dangerouslySetInnerHTML={{ __html: html }} />
}
