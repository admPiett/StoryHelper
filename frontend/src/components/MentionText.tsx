import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { mentionApi, type MentionSourceType } from '@/lib/api'
import { renderMentionSegments } from '@/lib/mentionRenderer'

interface MentionTextProps {
  text?: string
  sourceType: MentionSourceType
  sourceId: number
  className?: string
}

export function MentionText({ text, sourceType, sourceId, className }: MentionTextProps) {
  const containerRef = useRef<HTMLParagraphElement>(null)
  const [html, setHtml] = useState('')
  const location = useLocation()
  const navigate = useNavigate()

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

  useEffect(() => {
    const container = containerRef.current
    if (!container) {
      return
    }

    const handleClick = (event: MouseEvent) => {
      const target = event.target
      if (!(target instanceof HTMLElement)) {
        return
      }

      // Mentions link to pages in the app: open them without reloading.
      const link = target.closest('a[data-element-id]')
      if (!(link instanceof HTMLAnchorElement)) {
        return
      }

      const href = link.getAttribute('href')
      if (!href?.startsWith('/')) {
        return
      }

      const nextUrl = new URL(href, window.location.origin)
      const nextPath = `${nextUrl.pathname}${nextUrl.search}`

      event.preventDefault()
      navigate(nextPath, { replace: nextPath === `${location.pathname}${location.search}` })
    }

    container.addEventListener('click', handleClick)
    return () => {
      container.removeEventListener('click', handleClick)
    }
  }, [location.pathname, location.search, navigate])

  if (!text) {
    return null
  }

  return <p ref={containerRef} className={className} dangerouslySetInnerHTML={{ __html: html }} />
}
