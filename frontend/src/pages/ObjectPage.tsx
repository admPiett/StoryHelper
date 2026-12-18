import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Package, Plus, Search } from 'lucide-react'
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
import { ObjectCard } from '@/components/objects/ObjectCard'
import { ObjectDetailView } from '@/components/objects/ObjectDetailView'
import { ObjectForm, type ObjectDefaults } from '@/components/objects/ObjectForm'
import {
  bookApi,
  chapterApi,
  characterApi,
  extractApiError,
  linkApi,
  objectApi,
  seriesApi,
  type StoryObject,
  type StoryObjectCategory,
  type StoryObjectDetail,
  type StoryObjectListParams,
  type StoryObjectRequest,
} from '@/lib/api'
import { buildCharacterDisplayName } from '@/lib/characters'
import { OBJECT_CATEGORIES } from '@/lib/objects'

const PAGE_SIZE = 100
const ALL_CATEGORIES = 'all'

interface Scope {
  params: Pick<StoryObjectListParams, 'seriesId' | 'bookId' | 'chapterId' | 'characterId'>
  key: string
}

/** The list scope comes from the URL, e.g. /objects?bookId=3 from a book page. */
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
  }
  return { params, key: JSON.stringify(params) }
}

/**
 * A readable name for the scope, and what a new object starts with, so an object created from a
 * book's list is already in that book and its series. One created from a character's objects is
 * linked to that character, as its owner, once it's saved.
 */
async function describeScope(params: Scope['params']): Promise<{ label: string; defaults: ObjectDefaults }> {
  if (params.chapterId) {
    const { data: chapter } = await chapterApi.getById(params.chapterId)
    const { data: book } = await bookApi.getById(chapter.bookId)
    return {
      label: `Chapter: ${chapter.title}`,
      defaults: { seriesId: book.seriesId, bookIds: [book.id], chapterIds: [chapter.id] },
    }
  }
  if (params.bookId) {
    const { data: book } = await bookApi.getById(params.bookId)
    return { label: `Book: ${book.title}`, defaults: { seriesId: book.seriesId, bookIds: [book.id] } }
  }
  if (params.characterId) {
    const { data: character } = await characterApi.getById(params.characterId)
    return {
      label: `Character: ${buildCharacterDisplayName(character)}`,
      defaults: { seriesId: character.seriesId },
    }
  }
  if (params.seriesId) {
    const { data: series } = await seriesApi.getById(params.seriesId)
    return { label: `Series: ${series.title}`, defaults: { seriesId: series.seriesId } }
  }
  return { label: 'All objects', defaults: {} }
}

export function ObjectPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const scope = readScope(searchParams)
  const selectedParam = Number(searchParams.get('object')) || undefined

  const [scopeInfo, setScopeInfo] = useState<{ key: string; label: string; defaults: ObjectDefaults }>()
  const [objects, setObjects] = useState<StoryObject[]>([])
  const [hasMore, setHasMore] = useState(false)
  const [isLoading, setIsLoading] = useState(true)
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [categoryFilter, setCategoryFilter] = useState<string>(ALL_CATEGORIES)
  const [detail, setDetail] = useState<StoryObjectDetail>()
  const [showForm, setShowForm] = useState(false)
  const [editing, setEditing] = useState<StoryObjectDetail>()
  const [deleting, setDeleting] = useState<StoryObject>()
  const [isSaving, setIsSaving] = useState(false)

  // Without an explicit choice, show the first object in the list.
  const selectedId = selectedParam ?? objects[0]?.id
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
        if (!cancelled) setScopeInfo({ key: scope.key, label: 'Filtered objects', defaults: {} })
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key])

  const loadObjects = useCallback(async () => {
    try {
      const { data } = await objectApi.getAll({
        ...scope.params,
        page: 0,
        size: PAGE_SIZE,
        category: categoryFilter === ALL_CATEGORIES ? undefined : (categoryFilter as StoryObjectCategory),
        search: debouncedSearch || undefined,
      })
      setObjects(data.content)
      setHasMore(data.hasNext)
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load objects"))
    } finally {
      setIsLoading(false)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- scope.key captures scope.params
  }, [scope.key, categoryFilter, debouncedSearch])

  useEffect(() => {
    void loadObjects()
  }, [loadObjects])

  const loadDetail = useCallback(async (objectId: number) => {
    try {
      const { data } = await objectApi.getById(objectId)
      setDetail(data)
      return data
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't load the object"))
      return undefined
    }
  }, [])

  useEffect(() => {
    if (selectedId !== undefined) void loadDetail(selectedId)
  }, [loadDetail, selectedId])

  const selectObject = (objectId: number | undefined) => {
    setSearchParams((params) => {
      const next = new URLSearchParams(params)
      if (objectId === undefined) next.delete('object')
      else next.set('object', String(objectId))
      return next
    })
  }

  const openEditor = async (objectId: number) => {
    const data = detail?.id === objectId ? detail : await loadDetail(objectId)
    if (!data) return
    setEditing(data)
    setShowForm(true)
  }

  const closeForm = () => {
    setShowForm(false)
    setEditing(undefined)
  }

  const handleSave = async (request: StoryObjectRequest) => {
    setIsSaving(true)
    try {
      const { data } = editing ? await objectApi.update(editing.id, request) : await objectApi.create(request)
      if (!editing && scope.params.characterId) {
        await linkApi.create(data.id, { otherId: scope.params.characterId, role: 'OWNER' }).catch((err) => {
          toast.error(extractApiError(err, `${data.name} was created, but couldn't be linked to its owner`))
        })
      }
      closeForm()
      setDetail(data)
      selectObject(data.id)
      await loadObjects()
      toast.success(`${data.name} ${editing ? 'updated' : 'created'}`)
    } catch (err) {
      toast.error(extractApiError(err, `Couldn't ${editing ? 'update' : 'create'} the object`))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleting) return
    try {
      await objectApi.delete(deleting.id)
      toast.success(`${deleting.name} deleted`)
      if (selectedParam === deleting.id) selectObject(undefined)
      await loadObjects()
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the object"))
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
            <Package className="h-6 w-6 shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0">
              <h1 className="text-xl font-bold tracking-tight">Objects</h1>
              <p className="truncate text-sm text-muted-foreground">
                {scopeLabel}
                {isScoped && (
                  <>
                    {' · '}
                    <Link to="/objects" className="underline-offset-4 hover:underline">
                      Show all objects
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
            <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> New Object
          </Button>
        </div>
      </header>

      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-sm text-muted-foreground" aria-live="polite">
            {isLoading ? 'Loading…' : `${objects.length}${hasMore ? '+' : ''} object${objects.length === 1 ? '' : 's'}`}
          </p>
          <div className="flex w-full flex-col gap-2 sm:w-auto sm:flex-row">
            <Select value={categoryFilter} onValueChange={setCategoryFilter}>
              <SelectTrigger className="sm:w-40" aria-label="Filter by category">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_CATEGORIES}>All categories</SelectItem>
                {OBJECT_CATEGORIES.map((option) => (
                  <SelectItem key={option.value} value={option.value}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <div className="relative sm:w-72">
              <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <Input
                aria-label="Search objects"
                placeholder="Search objects..."
                className="pl-9"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
        </div>

        <div className="grid gap-6 xl:grid-cols-[1.1fr_1fr]">
          <section aria-label="Object list" className="space-y-4">
            {isLoading ? (
              <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                {Array.from({ length: 4 }).map((_, index) => (
                  <div key={index} className="h-40 animate-pulse rounded-lg bg-muted" />
                ))}
              </div>
            ) : objects.length === 0 ? (
              <Card className="p-10 text-center text-muted-foreground">
                <Package className="mx-auto mb-3 h-10 w-10 opacity-40" aria-hidden="true" />
                <p className="font-medium">No objects here yet</p>
                <p className="mt-1 text-sm">Create one for a sword, a ring, a ship or a horse.</p>
              </Card>
            ) : (
              <>
                <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                  {objects.map((object) => (
                    <ObjectCard
                      key={object.id}
                      object={object}
                      isSelected={object.id === selectedId}
                      onView={(next) => selectObject(next.id)}
                      onEdit={(next) => void openEditor(next.id)}
                      onDelete={setDeleting}
                    />
                  ))}
                </div>
                {hasMore && (
                  <p className="text-sm text-muted-foreground">
                    Showing the first {PAGE_SIZE} objects. Search or filter by category to find others.
                  </p>
                )}
              </>
            )}
          </section>

          <ObjectDetailView object={shownDetail} onEdit={(object) => void openEditor(object.id)} />
        </div>
      </main>

      <Dialog open={showForm} onOpenChange={(open) => !open && closeForm()}>
        <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit Object' : 'New Object'}</DialogTitle>
          </DialogHeader>
          <ObjectForm
            key={editing?.id ?? 'new'}
            object={editing}
            defaults={scopeInfo?.key === scope.key ? scopeInfo.defaults : undefined}
            isLoading={isSaving}
            onSubmit={handleSave}
            onCancel={closeForm}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleting} onOpenChange={(open) => !open && setDeleting(undefined)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete object?</AlertDialogTitle>
            <AlertDialogDescription>
              {deleting
                ? `Delete ${deleting.name}? It will be removed from every character, book and chapter. This can't be undone.`
                : 'Delete this object?'}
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
