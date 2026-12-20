import { useEffect, useMemo, useState } from 'react'
import { mentionApi, type MentionSourceType, type MentionSuggestion, extractApiError } from '@/lib/api'
import { Textarea } from '@/components/ui/textarea'
import { Button } from '@/components/ui/button'
import { KINDS, typeLabel } from '@/lib/kinds'
import { buildMentionToken, getMentionTriggerContext, replaceMentionQuery } from '@/lib/mentions'

interface MentionInputProps {
  id?: string
  value: string
  onChange: (value: string) => void
  sourceType: MentionSourceType
  sourceId?: number
  placeholder?: string
  className?: string
}

/** "Location · Town": what a suggestion is, so names that repeat can be told apart. */
function describeSuggestion(suggestion: MentionSuggestion): string {
  return [KINDS[suggestion.kind].label, typeLabel(suggestion.kind, suggestion.type)].filter(Boolean).join(' · ')
}

/**
 * A description field where typing {{ suggests characters, locations, events and objects to mention.
 * Those in the description's own series come first.
 */
export function MentionInput({
  id,
  value,
  onChange,
  sourceType,
  sourceId,
  placeholder,
  className,
}: MentionInputProps) {
  const [suggestions, setSuggestions] = useState<MentionSuggestion[]>([])
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [cursorPosition, setCursorPosition] = useState(value.length)

  const triggerContext = useMemo(
    () => getMentionTriggerContext(value, cursorPosition),
    [value, cursorPosition],
  )

  useEffect(() => {
    let cancelled = false

    const load = async () => {
      if (!triggerContext.isTriggered) {
        setSuggestions([])
        setError(null)
        return
      }

      setIsLoading(true)
      setError(null)

      try {
        const response = await mentionApi.getSuggestions(triggerContext.query, { sourceType, sourceId })
        if (!cancelled) {
          setSuggestions(response.data)
        }
      } catch (err) {
        if (!cancelled) {
          setSuggestions([])
          setError(extractApiError(err, 'Failed to load mention suggestions'))
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false)
        }
      }
    }

    void load()
    return () => {
      cancelled = true
    }
  }, [triggerContext.isTriggered, triggerContext.query, sourceId, sourceType])

  const handleSelectSuggestion = (suggestion: MentionSuggestion) => {
    const nextValue = replaceMentionQuery(value, triggerContext, suggestion.name, suggestion.elementId)
    onChange(nextValue)
    setSuggestions([])
    setCursorPosition(nextValue.length)
  }

  return (
    <div className="space-y-2">
      <Textarea
        id={id}
        value={value}
        onChange={(e) => {
          onChange(e.target.value)
          setCursorPosition(e.target.selectionStart ?? e.target.value.length)
        }}
        onKeyUp={(e) => {
          const target = e.currentTarget
          setCursorPosition(target.selectionStart ?? target.value.length)
        }}
        placeholder={placeholder}
        className={className}
      />

      {triggerContext.isTriggered && (
        <div className="rounded-md border bg-background p-2 text-sm">
          {isLoading && <p className="text-muted-foreground">Loading suggestions...</p>}
          {!isLoading && !suggestions.length && !error && (
            <p className="text-muted-foreground">Nothing with that name yet.</p>
          )}
          {error && <p className="text-destructive">{error}</p>}

          {!isLoading && suggestions.length > 0 && (
            <div className="space-y-1" role="listbox" aria-label="Mention suggestions">
              {suggestions.map((suggestion) => (
                <Button
                  key={suggestion.elementId}
                  type="button"
                  variant="ghost"
                  className="h-auto w-full justify-start px-2 py-1 text-left"
                  onClick={() => handleSelectSuggestion(suggestion)}
                >
                  <span>{buildMentionToken(suggestion.name)}</span>
                  <span className="ml-2 text-xs text-muted-foreground">{describeSuggestion(suggestion)}</span>
                </Button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
