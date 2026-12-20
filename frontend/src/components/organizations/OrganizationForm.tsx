import { useEffect, useMemo, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { MentionEditor } from '@/components/MentionEditor'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { CheckList } from '@/components/CheckList'
import {
  bookApi,
  chapterApi,
  seriesApi,
  type Book,
  type Chapter,
  type OrganizationDetail,
  type OrganizationRequest,
  type OrganizationType,
  type SeriesNavigationInfo,
} from '@/lib/api'
import { ORGANIZATION_TYPES } from '@/lib/organizations'

/** What a new organization starts with, e.g. the book it was created from. */
export interface OrganizationDefaults {
  seriesIds?: number[]
  bookIds?: number[]
  chapterIds?: number[]
}

interface OrganizationFormProps {
  organization?: OrganizationDetail
  defaults?: OrganizationDefaults
  isLoading?: boolean
  onSubmit: (request: OrganizationRequest) => void | Promise<void>
  onCancel: () => void
}

/** The books and chapters of one series, in reading order. */
interface SeriesContents {
  books: Book[]
  chapters: (Chapter & { bookTitle: string })[]
}

const NONE = ''

async function loadContents(seriesId: number): Promise<SeriesContents> {
  const { data: books } = await bookApi.getBySeriesId(seriesId)
  const sortedBooks = [...books].sort((a, b) => a.orderNumber - b.orderNumber)
  const chapterLists = await Promise.all(sortedBooks.map((book) => chapterApi.getByBookId(book.id)))
  return {
    books: sortedBooks,
    chapters: sortedBooks.flatMap((book, index) =>
      [...chapterLists[index].data]
        .sort((a, b) => a.orderNumber - b.orderNumber)
        .map((chapter) => ({ ...chapter, bookTitle: book.title })),
    ),
  }
}

function toggled(current: Set<number>, id: number, checked: boolean): Set<number> {
  const next = new Set(current)
  if (checked) next.add(id)
  else next.delete(id)
  return next
}

/**
 * An organization can be in any number of series, or none. Its books and chapters are chosen from the
 * series ticked; a chapter brings its book, and leaving a series or book leaves what's in it.
 */
export function OrganizationForm({ organization, defaults, isLoading, onSubmit, onCancel }: OrganizationFormProps) {
  const [seriesList, setSeriesList] = useState<SeriesNavigationInfo[]>()
  const [name, setName] = useState(organization?.name ?? '')
  const [type, setType] = useState<OrganizationType | typeof NONE>(organization?.type ?? NONE)
  const [description, setDescription] = useState(organization?.description ?? '')
  const [seriesIds, setSeriesIds] = useState<Set<number>>(
    new Set(organization ? organization.series.map((s) => s.id) : defaults?.seriesIds),
  )
  const [bookIds, setBookIds] = useState<Set<number>>(
    new Set(organization ? organization.books.map((b) => b.id) : defaults?.bookIds),
  )
  const [chapterIds, setChapterIds] = useState<Set<number>>(
    new Set(organization ? organization.chapters.map((c) => c.id) : defaults?.chapterIds),
  )
  const [contents, setContents] = useState<Record<number, SeriesContents>>({})
  const [error, setError] = useState<string>()

  useEffect(() => {
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => !cancelled && setSeriesList(data))
      .catch(() => !cancelled && setSeriesList([]))
    return () => {
      cancelled = true
    }
  }, [])

  // Load the books and chapters of each series as it's ticked.
  const missing = [...seriesIds].filter((id) => !(id in contents)).sort((a, b) => a - b)
  const missingKey = missing.join(',')
  useEffect(() => {
    if (!missingKey) return
    let cancelled = false
    for (const id of missingKey.split(',').map(Number)) {
      loadContents(id)
        .catch((): SeriesContents => ({ books: [], chapters: [] }))
        .then((loaded) => {
          if (!cancelled) setContents((current) => ({ ...current, [id]: loaded }))
        })
    }
    return () => {
      cancelled = true
    }
  }, [missingKey])

  // Ticked series in the order the series list shows them.
  const ticked = useMemo(
    () => (seriesList ?? []).filter((series) => seriesIds.has(series.seriesId)),
    [seriesList, seriesIds],
  )
  const several = ticked.length > 1
  const books = ticked.flatMap((series) =>
    (contents[series.seriesId]?.books ?? []).map((book) => ({ book, seriesTitle: series.title })),
  )
  const chapters = ticked.flatMap((series) => contents[series.seriesId]?.chapters ?? [])
  const stillLoading = missing.length > 0

  const toggleSeries = (id: number, checked: boolean) => {
    setSeriesIds((current) => toggled(current, id, checked))
    if (checked) return
    // Leaving a series leaves its books and chapters.
    const left = contents[id]
    if (!left) return
    setBookIds((current) => new Set([...current].filter((bookId) => !left.books.some((book) => book.id === bookId))))
    setChapterIds((current) =>
      new Set([...current].filter((chapterId) => !left.chapters.some((chapter) => chapter.id === chapterId))),
    )
  }

  const toggleBook = (id: number, checked: boolean) => {
    setBookIds((current) => toggled(current, id, checked))
    // A chapter needs its book, so leaving the book leaves its chapters too.
    if (!checked) {
      setChapterIds((current) =>
        new Set([...current].filter((chapterId) => chapters.find((chapter) => chapter.id === chapterId)?.bookId !== id)),
      )
    }
  }

  const toggleChapter = (id: number, checked: boolean) => {
    setChapterIds((current) => toggled(current, id, checked))
    const bookId = chapters.find((chapter) => chapter.id === id)?.bookId
    if (checked && bookId !== undefined) setBookIds((current) => new Set(current).add(bookId))
  }

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault()
    if (!name.trim()) return setError('Name is required')
    if (type === NONE) return setError('Choose a type')
    setError(undefined)
    void onSubmit({
      name: name.trim(),
      type,
      description: description.trim() || undefined,
      seriesIds: [...seriesIds],
      bookIds: [...bookIds],
      chapterIds: [...chapterIds],
    })
  }

  const emptyText = (what: string) =>
    seriesIds.size === 0 ? 'Tick a series first.' : stillLoading ? 'Loading…' : `No ${what} in the series ticked.`

  return (
    <form onSubmit={handleSubmit} className="space-y-5" noValidate>
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-1.5">
          <Label htmlFor="organization-name">Name</Label>
          <Input
            id="organization-name"
            value={name}
            maxLength={255}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. The White Council"
          />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="organization-type">Type</Label>
          <Select value={type} onValueChange={(value) => setType(value as OrganizationType)}>
            <SelectTrigger id="organization-type" aria-label="Type">
              <SelectValue placeholder="Choose a type" />
            </SelectTrigger>
            <SelectContent>
              {ORGANIZATION_TYPES.map((option) => (
                <SelectItem key={option.value} value={option.value}>
                  {option.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
      </div>

      <div className="space-y-1.5">
        <p className="text-sm font-medium">Series</p>
        <CheckList
          label="Series"
          items={(seriesList ?? []).map((series) => ({ id: series.seriesId, label: series.title }))}
          selected={seriesIds}
          onToggle={toggleSeries}
          emptyText={seriesList ? 'No series yet.' : 'Loading…'}
        />
        <p className="text-xs text-muted-foreground">
          Any number, or none. Its name must be free in each series and book it's in.
        </p>
      </div>

      <div className="space-y-1.5">
        <Label htmlFor="organization-description">Description</Label>
        <MentionEditor
          id="organization-description"
          value={description}
          onChange={setDescription}
          sourceType="ORGANIZATION"
          sourceId={organization?.id}
          placeholder="What it is, who leads it, what it wants… Type {{ to mention someone or something."
        />
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-1.5">
          <p className="text-sm font-medium">Books</p>
          <CheckList
            label="Books"
            items={books.map(({ book, seriesTitle }) => ({
              id: book.id,
              label: `${book.orderNumber}. ${book.title}`,
              hint: several ? seriesTitle : undefined,
            }))}
            selected={bookIds}
            onToggle={toggleBook}
            emptyText={emptyText('books')}
          />
        </div>
        <div className="space-y-1.5">
          <p className="text-sm font-medium">Chapters</p>
          <CheckList
            label="Chapters"
            items={chapters.map((chapter) => ({
              id: chapter.id,
              label: `${chapter.orderNumber}. ${chapter.title}`,
              hint: chapter.bookTitle,
            }))}
            selected={chapterIds}
            onToggle={toggleChapter}
            emptyText={emptyText('chapters')}
          />
          <p className="text-xs text-muted-foreground">A chapter adds its book.</p>
        </div>
      </div>

      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel} disabled={isLoading}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving…' : organization ? 'Save changes' : 'Create organization'}
        </Button>
      </div>
    </form>
  )
}
