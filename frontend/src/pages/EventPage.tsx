import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { CalendarRange, Plus, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { EventCard } from '@/components/EventCard'
import { EventDetailView } from '@/components/EventDetailView'
import { EventForm } from '@/components/EventForm'
import type { EventLinks } from '@/components/EventLinksPicker'
import {
  bookApi,
  chapterApi,
  characterApi,
  eventApi,
  extractApiError,
  linkApi,
  locationApi,
  seriesApi,
  type StoryEvent,
  type StoryEventDetail,
  type StoryEventListParams,
  type StoryEventRequest,
  type StoryEventType,
} from '@/lib/api'
import { buildCharacterDisplayName } from '@/lib/characters'
import { EVENT_TYPES } from '@/lib/events'

const PAGE_SIZE = 100
const ALL_TYPES = 'all'

interface Scope {
  params: Pick<StoryEventListParams, 'seriesId' | 'bookId' | 'chapterId' | 'characterId' | 'locationId'>
  key: string
}

/** The list scope comes from the URL, e.g. /events?bookId=3 from a book page. */
function readScope(searchParams: URLSearchParams): Scope {
  const read = (name: string) => {
    const value = Number(searchParams.get(name))
    return Number.isInteger(value) && value > 0 ? value : undefined
  }
  const params = {
    seriesId: read('seriesId'),
    bookId: read('bookId'),
    chapterId: read('chapterId'),
    characterId: read('characterId'),
    locationId: read('locationId'),
  }
  return { params, key: JSON.stringify(params) }
}

const NO_LINKS: EventLinks = { seriesIds: [], bookIds: [], chapterIds: [] }

/**
 * A readable name for the scope, and the places a new event starts in, so an event created
 * from a book page is already in that book and its series. One created from a character's or
 * location's events is linked to it once it's saved.
 */
async function describeScope(params: Scope['params']): Promise<{ label: string; links: EventLinks }> {
  if (params.chapterId) {
    const { data: chapter } = await chapterApi.getById(params.chapterId)
    const { data: book } = await bookApi.getById(chapter.bookId)
    return {
      label: `Chapter: ${chapter.title}`,
      links: { ...NO_LINKS, seriesIds: [book.seriesId], bookIds: [book.id], chapterIds: [chapter.id] },
    }
  }
  if (params.bookId) {
    const { data: book } = await bookApi.getById(params.bookId)
    return { label: `Book: ${book.title}`, links: { ...NO_LINKS, seriesIds: [book.seriesId], bookIds: [book.id] } }
  }
  if (params.seriesId) {
    const { data: series } = await seriesApi.getById(params.seriesId)
    return { label: `Series: ${series.title}`, links: { ...NO_LINKS, seriesIds: [series.seriesId] } }
  }
  if (params.characterId) {
    const { data: character } = await characterApi.getById(params.characterId)
    return {
      label: `Character: ${buildCharacterDisplayName(character)}`,
      links: { ...NO_LINKS, seriesIds: [character.seriesId] },
    }
  }
  if (params.locationId) {
    const { data: location } = await locationApi.getById(params.locationId)
    return { label: `Location: ${location.name}`, links: NO_LINKS }
  }
  return { label: 'All events', links: NO_LINKS }
}

export function EventPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const scope = readScope(searchParams)
  const selectedParam = Number(searchParams.get('event')) || undefined

  const [scopeInfo, setScopeInfo] = useState<{ key: string; label: string; links: EventLinks }>()
  const [events, setEvents] = useState<StoryEvent[]>([])
  const [hasMore, setHasMore] = useState(false)
  const [isLoading, setIsLoading] = useState(true)
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [typeFilter, setTypeFilter] = useState<string>(ALL_TYPES)
  const [detail, setDetail] = useState<StoryEventDetail>()
  const [showForm, setShowForm] = useState(false)
  const [editing, setEditing] = useState<StoryEventDetail>()
  const [deleting, setDeleting] = useState<StoryEvent>()
  const [isSaving, setIsSaving] = useState(false)

  // Without an explicit choice, show the first event in the list.
  const selectedId = selectedParam ?? events[0]?.id
  const shownDetail = detail?.id === selectedId ? detail : undefined

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search.trim()), 300)
    return () => clearTimeout(timer)
  }, [search])

  useEffect(() => {
    let cancelled = false
    describeScope(scope.params)
      .then((info) => {
        if (!cancelled) setScopeInfo({ key: scope.key, ...info })
      })
      .catch(() => {
        if (!cancelled) setScopeInfo({ key: scope.key, label: 'Filtered events', links: NO_LINKS })
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key])

  const loadEvents = useCallback(async () => {
    try {
      const { data } = await eventApi.getAll({
        ...scope.params,
        page: 0,
        size: PAGE_SIZE,
        type: typeFilter === ALL_TYPES ? undefined : (typeFilter as StoryEventType),
        search: debouncedSearch || undefined,
      })
      setEvents(data.content)
      setHasMore(data.hasNext)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load events"))
    } finally {
      setIsLoading(false)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key, typeFilter, debouncedSearch])

  useEffect(() => {
    void loadEvents()
  }, [loadEvents])

  const loadDetail = useCallback(async (eventId: number) => {
    try {
      const { data } = await eventApi.getById(eventId)
      setDetail(data)
      return data
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load the event"))
      return undefined
    }
  }, [])

  useEffect(() => {
    if (selectedId !== undefined) void loadDetail(selectedId)
  }, [loadDetail, selectedId])

  const selectEvent = (eventId: number | undefined) => {
    setSearchParams((params) => {
      const next = new URLSearchParams(params)
      if (eventId === undefined) next.delete('event')
      else next.set('event', String(eventId))
      return next
    })
  }

  const openEditor = async (eventId: number) => {
    const data = detail?.id === eventId ? detail : await loadDetail(eventId)
    if (!data) return
    setEditing(data)
    setShowForm(true)
  }

  const closeForm = () => {
    setShowForm(false)
    setEditing(undefined)
  }

  const handleSave = async (request: StoryEventRequest) => {
    setIsSaving(true)
    try {
      const { data } = editing ? await eventApi.update(editing.id, request) : await eventApi.create(request)
      // A new event made from a character's or location's events is linked to it, with the default role.
      const scopeElementId = scope.params.characterId ?? scope.params.locationId
      if (!editing && scopeElementId) {
        await linkApi.create(data.id, { otherId: scopeElementId }).catch((err) => {
          toast.error(extractApiError(err, `${data.name} was created, but couldn't be linked`))
        })
      }
      closeForm()
      setDetail(data)
      selectEvent(data.id)
      await loadEvents()
      toast.success(`${data.name} ${editing ? 'updated' : 'created'}`)
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't ${editing ? 'update' : 'create'} the event`))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleting) return
    try {
      await eventApi.delete(deleting.id)
      toast.success(`${deleting.name} deleted`)
      if (selectedParam === deleting.id) selectEvent(undefined)
      await loadEvents()
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the event"))
    } finally {
      setDeleting(undefined)
    }
  }

  const scopeLabel = scopeInfo?.key === scope.key ? scopeInfo.label : '…'
  const isScoped = Object.values(scope.params).some((value) => value !== undefined)

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-10 border-b bg-card">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-4">
          <div className="flex min-w-0 items-center gap-2">
            <CalendarRange className="h-6 w-6 shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0">
              <h1 className="text-xl font-bold tracking-tight">Events</h1>
              <p className="truncate text-sm text-muted-foreground">
                {scopeLabel}
                {isScoped && (
                  <>
                    {' · '}
                    <Link to="/events" className="underline-offset-4 hover:underline">
                      Show all events
                    </Link>
                  </>
                )}
              </p>
            </div>
          </div>
          <Button
            onClick={() => {
              setEditing(undefined)
              setShowForm(true)
            }}
          >
            <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New Event
          </Button>
        </div>
      </header>

      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-sm text-muted-foreground" aria-live="polite">
            {isLoading ? 'Loading…' : `${events.length}${hasMore ? '+' : ''} event${events.length === 1 ? '' : 's'}, in timeline order`}
          </p>
          <div className="flex w-full flex-col gap-2 sm:w-auto sm:flex-row">
            <Select value={typeFilter} onValueChange={setTypeFilter}>
              <SelectTrigger className="sm:w-36" aria-label="Filter by type">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_TYPES}>All types</SelectItem>
                {EVENT_TYPES.map((type) => (
                  <SelectItem key={type} value={type}>
                    {type}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <div className="relative sm:w-72">
              <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <Input
                aria-label="Search events"
                placeholder="Search events..."
                className="pl-9"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
        </div>

        <div className="grid gap-6 xl:grid-cols-[1.1fr_1fr]">
          <section aria-label="Event list" className="space-y-4">
            {isLoading ? (
              <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                {Array.from({ length: 4 }).map((_, index) => (
                  <div key={index} className="h-40 animate-pulse rounded-lg bg-muted" />
                ))}
              </div>
            ) : events.length === 0 ? (
              <Card className="p-10 text-center text-muted-foreground">
                <CalendarRange className="mx-auto mb-3 h-10 w-10 opacity-40" aria-hidden="true" />
                <p className="font-medium">No events here yet</p>
                <p className="mt-1 text-sm">Create an event to start building your timeline.</p>
              </Card>
            ) : (
              <>
                <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                  {events.map((event) => (
                    <EventCard
                      key={event.id}
                      event={event}
                      isSelected={event.id === selectedId}
                      onView={(next) => selectEvent(next.id)}
                      onEdit={(next) => void openEditor(next.id)}
                      onDelete={setDeleting}
                    />
                  ))}
                </div>
                {hasMore && (
                  <p className="text-sm text-muted-foreground">
                    Showing the first {PAGE_SIZE} events. Search or filter by type to find others.
                  </p>
                )}
              </>
            )}
          </section>

          <EventDetailView
            event={shownDetail}
            onEdit={(event) => void openEditor(event.id)}
            onRelationshipsChanged={async () => {
              if (selectedId !== undefined) await loadDetail(selectedId)
            }}
            onOpenEvent={selectEvent}
          />
        </div>
      </main>

      <Dialog open={showForm} onOpenChange={(open) => !open && closeForm()}>
        <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit Event' : 'New Event'}</DialogTitle>
          </DialogHeader>
          <EventForm
            key={editing?.id ?? 'new'}
            event={editing}
            defaultLinks={scopeInfo?.key === scope.key ? scopeInfo.links : NO_LINKS}
            isLoading={isSaving}
            onSubmit={handleSave}
            onCancel={closeForm}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleting} onOpenChange={(open) => !open && setDeleting(undefined)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete event?</AlertDialogTitle>
            <AlertDialogDescription>
              {deleting
                ? `Delete ${deleting.name}? Its links and its relationships to other events will be removed. The related events themselves are kept.`
                : 'Delete this event?'}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete}>Delete</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
