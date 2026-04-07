import { useEffect, useMemo, useState } from 'react'
import { mentionApi, type MentionSourceType, extractApiError } from '@/lib/api'
import { Textarea } from '@/components/ui/textarea'
import { Button } from '@/components/ui/button'
import { buildMentionToken, getMentionTriggerContext, replaceMentionQuery } from '@/lib/mentions'

interface CharacterMentionInputProps {
  id?: string
  value: string
  onChange: (value: string) => void
  sourceType: MentionSourceType
  sourceId?: number
  placeholder?: string
  className?: string
}

interface Suggestion {
  characterId: number
  displayName: string
  disambiguationLabel?: string
}

export function CharacterMentionInput({
  id,
  value,
  onChange,
  sourceType,
  sourceId,
  placeholder,
  className,
}: CharacterMentionInputProps) {
  const [suggestions, setSuggestions] = useState<Suggestion[]>([])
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
        const response = await mentionApi.getSuggestions(triggerContext.query)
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

  const handleSelectSuggestion = (displayName: string) => {
    const nextValue = replaceMentionQuery(value, triggerContext, displayName)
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
            <p className="text-muted-foreground">No matching characters found.</p>
          )}
          {error && <p className="text-destructive">{error}</p>}

          {!isLoading && suggestions.length > 0 && (
            <div className="space-y-1" role="listbox" aria-label="Mention suggestions">
              {suggestions.map((suggestion) => (
                <Button
                  key={`${suggestion.characterId}-${suggestion.displayName}`}
                  type="button"
                  variant="ghost"
                  className="h-auto w-full justify-start px-2 py-1 text-left"
                  onClick={() => handleSelectSuggestion(suggestion.displayName)}
                >
                  <span>{buildMentionToken(suggestion.displayName)}</span>
                  {suggestion.disambiguationLabel && (
                    <span className="ml-2 text-xs text-muted-foreground">{suggestion.disambiguationLabel}</span>
                  )}
                </Button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
