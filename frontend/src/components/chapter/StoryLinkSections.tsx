import { useCallback } from 'react'
import { CalendarRange, MapPin, Package, Users } from 'lucide-react'
import type { LinkCandidate } from '@/components/chapter/LinkSection'
import { LinkSection } from '@/components/chapter/LinkSection'
import type {
  ChapterCharacterLink,
  ChapterEventLink,
  ChapterLinkRequest,
  ChapterLocationLink,
  ChapterObjectLink,
  LinkKind,
} from '@/lib/api'
import { characterApi, eventApi, locationApi, objectApi } from '@/lib/api'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'
import { buildCharacterDisplayName } from '@/lib/characters'
import { CHARACTER_ROLES, EVENT_ROLES, LOCATION_ROLES, OBJECT_ROLES } from '@/lib/chapterRoles'
import { categoryLabel } from '@/lib/objects'
import { useCalendars } from '@/hooks/useCalendars'
import { formatDays } from '@/lib/calendar'

interface StoryLinkSectionsProps {
  /** "chapter" or "book". */
  parentNoun: string
  seriesId: number
  characters: ChapterCharacterLink[]
  events: ChapterEventLink[]
  locations: ChapterLocationLink[]
  objects: ChapterObjectLink[]
  descriptions: Record<LinkKind, string>
  onSave: (kind: LinkKind, targetId: number, request: ChapterLinkRequest) => Promise<void>
  onRemove: (kind: LinkKind, targetId: number) => Promise<void>
  /** Extra buttons for the Characters section, and a number to change when its choices should reload. */
  characterActions?: React.ReactNode
  characterCandidatesVersion?: number
}

/** The Details page of a chapter or book: its characters, events, locations and objects, and how each features. */
export function StoryLinkSections({
  parentNoun,
  seriesId,
  characters,
  events,
  locations,
  objects,
  descriptions,
  onSave,
  onRemove,
  characterActions,
  characterCandidatesVersion,
}: StoryLinkSectionsProps) {
  const calendarFor = useCalendars([seriesId, ...events.map((event) => event.timelineSeriesId)])
  const loadCharacters = useCallback(async (): Promise<LinkCandidate[]> => {
    // Characters belong to one series, so only this series' characters can be linked.
    const { data } = await characterApi.getAll(undefined, seriesId)
    return data
      .map((character) => ({
        id: character.id,
        name: buildCharacterDisplayName(character) || `Character #${character.id}`,
        inSeries: true,
      }))
      .sort((a, b) => a.name.localeCompare(b.name))
  }, [seriesId])

  const loadEvents = useCallback(async (): Promise<LinkCandidate[]> => {
    const { data } = await eventApi.getAll({ size: 100 })
    return data.content.map((event) => ({
      id: event.id,
      name: event.name,
      // Day numbers here: the choices are loaded once, before calendars may have loaded.
      meta: formatDays(null, event.startDay, event.endDay),
      inSeries: event.seriesIds.includes(seriesId),
    }))
  }, [seriesId])

  const loadLocations = useCallback(async (): Promise<LinkCandidate[]> => {
    const { data } = await locationApi.getAll({ size: 100 })
    return data.content
      .map((location) => ({
        id: location.id,
        name: location.name,
        meta: location.type,
        inSeries: location.seriesIds.includes(seriesId),
      }))
      .sort((a, b) => a.name.localeCompare(b.name))
  }, [seriesId])

  const loadObjects = useCallback(async (): Promise<LinkCandidate[]> => {
    // Objects belong to one series, so only this series' objects can be linked.
    const { data } = await objectApi.getAll({ seriesId, size: 100 })
    return data.content.map((object) => ({
      id: object.id,
      name: object.name,
      meta: categoryLabel(object.category),
      inSeries: true,
    }))
  }, [seriesId])

  return (
    <div className="space-y-6">
      <LinkSection
        parentNoun={parentNoun}
        title="Characters"
        description={descriptions.characters}
        icon={<Users className="h-5 w-5 text-muted-foreground" aria-hidden="true" />}
        noun="character"
        roles={CHARACTER_ROLES}
        defaultRole="MAJOR"
        showImportant={false}
        items={characters.map((character) => ({
          id: character.id,
          name: character.name,
          href: buildCharacterDetailPath(character.id),
          role: character.role,
          notes: character.notes,
        }))}
        loadCandidates={loadCharacters}
        candidatesVersion={characterCandidatesVersion}
        onSave={(id, request) => onSave('characters', id, request)}
        onRemove={(id) => onRemove('characters', id)}
        actions={characterActions}
      />
      <LinkSection
        parentNoun={parentNoun}
        title="Events"
        description={descriptions.events}
        icon={<CalendarRange className="h-5 w-5 text-muted-foreground" aria-hidden="true" />}
        noun="event"
        roles={EVENT_ROLES}
        defaultRole="OCCURS"
        showImportant
        items={events.map((event) => ({
          id: event.id,
          name: event.name,
          meta: `${event.type} · ${formatDays(calendarFor(event.timelineSeriesId), event.startDay, event.endDay)}`,
          href: `/events?event=${event.id}`,
          role: event.role,
          important: event.important,
          notes: event.notes,
        }))}
        loadCandidates={loadEvents}
        onSave={(id, request) => onSave('events', id, request)}
        onRemove={(id) => onRemove('events', id)}
      />
      <LinkSection
        parentNoun={parentNoun}
        title="Locations"
        description={descriptions.locations}
        icon={<MapPin className="h-5 w-5 text-muted-foreground" aria-hidden="true" />}
        noun="location"
        roles={LOCATION_ROLES}
        defaultRole="SETTING"
        showImportant
        items={locations.map((location) => ({
          id: location.id,
          name: location.name,
          meta: location.type,
          role: location.role,
          important: location.important,
          notes: location.notes,
        }))}
        loadCandidates={loadLocations}
        onSave={(id, request) => onSave('locations', id, request)}
        onRemove={(id) => onRemove('locations', id)}
      />
      <LinkSection
        parentNoun={parentNoun}
        title="Objects"
        description={descriptions.objects}
        icon={<Package className="h-5 w-5 text-muted-foreground" aria-hidden="true" />}
        noun="object"
        roles={OBJECT_ROLES}
        defaultRole="APPEARS"
        showImportant
        items={objects.map((object) => ({
          id: object.id,
          name: object.name,
          meta: categoryLabel(object.category),
          href: `/objects?object=${object.id}`,
          role: object.role,
          important: object.important,
          notes: object.notes,
        }))}
        loadCandidates={loadObjects}
        onSave={(id, request) => onSave('objects', id, request)}
        onRemove={(id) => onRemove('objects', id)}
      />
    </div>
  )
}
