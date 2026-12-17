import { Link } from 'react-router-dom'
import { ArrowLeft, Package, RefreshCcw } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { MentionText } from '@/components/MentionText'
import type { Character, CharacterReferenceItem } from '@/lib/api'
import { buildCharacterDisplayName } from '@/lib/characters'

export type CharacterDetailStatus = 'loading' | 'ready' | 'error' | 'not-found'

interface CharacterDetailViewProps {
  status: CharacterDetailStatus
  character?: Character
  referenceItems: CharacterReferenceItem[]
  onBackToList: () => void
  onManageRelationships?: () => void
  onRetry?: () => void
}

function groupReferenceItems(referenceItems: CharacterReferenceItem[]): Array<[string, CharacterReferenceItem[]]> {
  return Object.entries(
    referenceItems.reduce<Record<string, CharacterReferenceItem[]>>((accumulator, item) => {
      const key = item.sourceType
      if (!accumulator[key]) {
        accumulator[key] = []
      }
      accumulator[key].push(item)
      return accumulator
    }, {}),
  )
}

export function CharacterDetailView({
  status,
  character,
  referenceItems,
  onBackToList,
  onManageRelationships,
  onRetry,
}: CharacterDetailViewProps) {
  if (status === 'loading') {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="space-y-3 animate-pulse">
          <div className="h-5 w-48 rounded bg-muted" />
          <div className="h-4 w-24 rounded bg-muted" />
          <div className="h-24 rounded bg-muted" />
        </div>
      </section>
    )
  }

  if (status === 'not-found') {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex flex-col gap-4 items-start">
          <div>
            <h2 className="text-xl font-semibold">Character not found</h2>
            <p className="text-sm text-muted-foreground">
              The requested character could not be loaded. Return to the character list to choose another record.
            </p>
          </div>
          <Button variant="outline" onClick={onBackToList}>
            <ArrowLeft className="h-4 w-4" />
            Back to Characters
          </Button>
        </div>
      </section>
    )
  }

  if (status === 'error') {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex flex-col gap-4 items-start">
          <div>
            <h2 className="text-xl font-semibold">Unable to load character</h2>
            <p className="text-sm text-muted-foreground">
              The detail view could not be loaded right now. Retry or return to the character list.
            </p>
          </div>
          <div className="flex gap-2">
            {onRetry && (
              <Button variant="outline" onClick={onRetry}>
                <RefreshCcw className="h-4 w-4" />
                Retry
              </Button>
            )}
            <Button variant="ghost" onClick={onBackToList}>
              <ArrowLeft className="h-4 w-4" />
              Back to Characters
            </Button>
          </div>
        </div>
      </section>
    )
  }

  if (!character) {
    return null
  }

  const groupedReferenceItems = groupReferenceItems(referenceItems)

  return (
    <section className="rounded-xl border bg-card p-6 shadow-sm space-y-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h2 className="text-2xl font-semibold tracking-tight">{buildCharacterDisplayName(character)}</h2>
          <div className="mt-2 flex flex-wrap gap-2">
            {character.age !== undefined && <Badge variant="secondary">Age {character.age}</Badge>}
            {character.gender && <Badge variant="outline">{character.gender}</Badge>}
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          {onManageRelationships && (
            <Button variant="outline" onClick={onManageRelationships}>
              Manage Relationships
            </Button>
          )}
          <Button asChild variant="outline">
            <Link to={`/objects?characterId=${character.id}`}>
              <Package className="h-4 w-4" aria-hidden="true" />
              Objects
            </Link>
          </Button>
          <Button variant="ghost" onClick={onBackToList}>
            <ArrowLeft className="h-4 w-4" />
            Back to Characters
          </Button>
        </div>
      </div>

      {(character.height || character.weight || character.eyeColor || character.hairColor) && (
        <div className="grid grid-cols-1 gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
          {character.height && <div><span className="text-muted-foreground">Height:</span> {character.height}</div>}
          {character.weight && <div><span className="text-muted-foreground">Weight:</span> {character.weight}</div>}
          {character.eyeColor && <div><span className="text-muted-foreground">Eyes:</span> {character.eyeColor}</div>}
          {character.hairColor && <div><span className="text-muted-foreground">Hair:</span> {character.hairColor}</div>}
        </div>
      )}

      {character.biography && (
        <>
          <Separator />
          <div>
            <p className="mb-1 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Biography</p>
            <MentionText
              text={character.biography}
              sourceType="CHARACTER"
              sourceId={character.id}
              className="text-sm whitespace-pre-wrap"
            />
          </div>
        </>
      )}

      <Separator />

      <div>
        <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Mentioned In</p>
        {groupedReferenceItems.length === 0 ? (
          <p className="text-sm text-muted-foreground">No references found.</p>
        ) : (
          <div className="space-y-2 text-sm">
            {groupedReferenceItems.map(([sourceType, items]) => (
              <div key={sourceType}>
                <p className="font-medium">{sourceType}</p>
                <ul className="list-disc pl-5 text-muted-foreground">
                  {items.map((item) => (
                    <li key={`${sourceType}-${item.sourceId}`}>{item.sourceTitle}</li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  )
}