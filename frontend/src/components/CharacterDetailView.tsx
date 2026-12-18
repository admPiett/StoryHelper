import { Link } from 'react-router-dom'
import { ArrowLeft, Package, RefreshCcw } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { MentionText } from '@/components/MentionText'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { MentionReferences } from '@/components/elements/MentionReferences'
import type { Character, RelationshipDetail } from '@/lib/api'
import { AsOfList } from '@/components/elements/AsOfList'
import { useCalendar } from '@/hooks/useCalendars'
import type { AsOfPoint } from '@/lib/periods'
import { periodText } from '@/lib/periods'
import { buildCharacterDisplayName } from '@/lib/characters'

export type CharacterDetailStatus = 'loading' | 'ready' | 'error' | 'not-found'

interface CharacterDetailViewProps {
  status: CharacterDetailStatus
  character?: Character
  onBackToList: () => void
  onManageRelationships?: () => void
  onRetry?: () => void
}

export function CharacterDetailView({
  status,
  character,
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

      <AsOfSection seriesIds={character.seriesId != null ? [character.seriesId] : []}>
        {(point) => (
          <>
            <CharacterRelationships character={character} asOf={point} />

            <Separator />

            <ElementLinks
              element={{
                id: character.id,
                kind: 'CHARACTER',
                name: buildCharacterDisplayName(character),
                seriesIds: [character.seriesId],
              }}
              asOf={point}
            />
          </>
        )}
      </AsOfSection>

      <Separator />

      <MentionReferences elementId={character.id} />
    </section>
  )
}

/** The character's relationships with when each is true, as of the page's day. They're changed in Manage Relationships. */
function CharacterRelationships({ character, asOf }: { character: Character; asOf?: AsOfPoint }) {
  return (
    <div>
      <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Relationships</p>
      {(character.relationships ?? []).length === 0 ? (
        <p className="text-sm italic text-muted-foreground">No relationships yet.</p>
      ) : (
        <AsOfList
          items={character.relationships}
          periodOf={(rel) => rel.period}
          point={asOf}
          noun="relationships"
          render={(items) => (
            <ul className="divide-y rounded-md border" aria-label="Relationships">
              {items.map((rel) => (
                <RelationshipRow key={rel.relationshipId} rel={rel} />
              ))}
            </ul>
          )}
        />
      )}
    </div>
  )
}

function RelationshipRow({ rel }: { rel: RelationshipDetail }) {
  const calendar = useCalendar(rel.period?.timelineSeriesId ?? undefined)
  return (
    <li className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 px-3 py-2 text-sm">
      <span>
        <span className="text-muted-foreground">{rel.relationshipType}:</span>{' '}
        <Link to={`/characters/${rel.relatedCharacterId}`} className="font-medium hover:underline">
          {rel.relatedCharacterName}
        </Link>
      </span>
      <span className={rel.period ? 'text-xs' : 'text-xs text-muted-foreground'}>{periodText(rel.period, calendar)}</span>
    </li>
  )
}
