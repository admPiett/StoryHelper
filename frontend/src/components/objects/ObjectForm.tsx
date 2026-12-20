import { useEffect, useState } from 'react'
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
  type SeriesNavigationInfo,
  type StoryObjectCategory,
  type StoryObjectDetail,
  type StoryObjectRequest,
} from '@/lib/api'
import { OBJECT_CATEGORIES } from '@/lib/objects'

/** What a new object starts with, e.g. the book it was created from. */
export interface ObjectDefaults {
  seriesId?: number
  bookIds?: number[]
  chapterIds?: number[]
}

interface ObjectFormProps {
  object?: StoryObjectDetail
  defaults?: ObjectDefaults
  isLoading?: boolean
  onSubmit: (request: StoryObjectRequest) => void | Promise<void>
  onCancel: () => void
}

interface SeriesChoices {
  seriesId: number
  books: Book[]
  chapters: (Chapter & { bookTitle: string })[]
}

const NONE = ''

export function ObjectForm({ object, defaults, isLoading, onSubmit, onCancel }: ObjectFormProps) {
  const [seriesList, setSeriesList] = useState<SeriesNavigationInfo[]>([])
  const [seriesId, setSeriesId] = useState<number | undefined>(object?.seriesId ?? defaults?.seriesId)
  const [name, setName] = useState(object?.name ?? '')
  const [category, setCategory] = useState<StoryObjectCategory | typeof NONE>(object?.category ?? NONE)
  const [description, setDescription] = useState(object?.description ?? '')
  const [bookIds, setBookIds] = useState<Set<number>>(new Set(object ? object.books.map((b) => b.id) : defaults?.bookIds))
  const [chapterIds, setChapterIds] = useState<Set<number>>(
    new Set(object ? object.chapters.map((c) => c.id) : defaults?.chapterIds),
  )
  const [choices, setChoices] = useState<SeriesChoices>()
  const [error, setError] = useState<string>()

  useEffect(() => {
    seriesApi
      .getAll()
      .then(({ data }) => setSeriesList(data))
      .catch(() => setSeriesList([]))
  }, [])

  // The books and chapters an object in this series can be in.
  useEffect(() => {
    if (seriesId === undefined) return
    let cancelled = false
    bookApi
      .getBySeriesId(seriesId)
      .then(async ({ data: books }) => {
        const sortedBooks = [...books].sort((a, b) => a.orderNumber - b.orderNumber)
        const chapterLists = await Promise.all(sortedBooks.map((book) => chapterApi.getByBookId(book.id)))
        if (cancelled) return
        setChoices({
          seriesId,
          books: sortedBooks,
          chapters: sortedBooks.flatMap((book, index) =>
            [...chapterLists[index].data]
              .sort((a, b) => a.orderNumber - b.orderNumber)
              .map((chapter) => ({ ...chapter, bookTitle: book.title })),
          ),
        })
      })
      .catch(() => {
        if (!cancelled) setChoices({ seriesId, books: [], chapters: [] })
      })
    return () => {
      cancelled = true
    }
  }, [seriesId])

  const loaded = choices?.seriesId === seriesId ? choices : undefined

  const changeSeries = (value: string) => {
    const next = Number(value)
    if (next === seriesId) return
    // Books and chapters belong to one series, so a new series starts them afresh.
    setSeriesId(next)
    setBookIds(new Set())
    setChapterIds(new Set())
  }

  const toggleBook = (id: number, checked: boolean) => {
    setBookIds((current) => {
      const next = new Set(current)
      if (checked) next.add(id)
      else next.delete(id)
      return next
    })
    // A chapter needs its book, so leaving the book leaves its chapters too.
    if (!checked && loaded) {
      setChapterIds((current) => {
        const next = new Set(current)
        loaded.chapters.filter((chapter) => chapter.bookId === id).forEach((chapter) => next.delete(chapter.id))
        return next
      })
    }
  }

  const toggleChapter = (id: number, checked: boolean) => {
    setChapterIds((current) => {
      const next = new Set(current)
      if (checked) next.add(id)
      else next.delete(id)
      return next
    })
    const bookId = loaded?.chapters.find((chapter) => chapter.id === id)?.bookId
    if (checked && bookId !== undefined) setBookIds((current) => new Set(current).add(bookId))
  }

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault()
    if (seriesId === undefined) return setError('Choose the series the object belongs to')
    if (!name.trim()) return setError('Name is required')
    if (category === NONE) return setError('Choose a category')
    setError(undefined)
    void onSubmit({
      seriesId,
      name: name.trim(),
      category,
      description: description.trim() || undefined,
      bookIds: [...bookIds],
      chapterIds: [...chapterIds],
    })
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-5" noValidate>
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-1.5">
          <Label htmlFor="object-name">Name</Label>
          <Input id="object-name" value={name} maxLength={255} onChange={(e) => setName(e.target.value)} placeholder="e.g. Sting" />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="object-category">Category</Label>
          <Select value={category} onValueChange={(value) => setCategory(value as StoryObjectCategory)}>
            <SelectTrigger id="object-category" aria-label="Category">
              <SelectValue placeholder="Choose a category" />
            </SelectTrigger>
            <SelectContent>
              {OBJECT_CATEGORIES.map((option) => (
                <SelectItem key={option.value} value={option.value}>
                  {option.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
      </div>

      <div className="space-y-1.5">
        <Label htmlFor="object-series">Series</Label>
        <Select value={seriesId === undefined ? NONE : String(seriesId)} onValueChange={changeSeries}>
          <SelectTrigger id="object-series" aria-label="Series">
            <SelectValue placeholder="Choose a series" />
          </SelectTrigger>
          <SelectContent>
            {seriesList.map((series) => (
              <SelectItem key={series.seriesId} value={String(series.seriesId)}>
                {series.title}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        {object && <p className="text-xs text-muted-foreground">Moving it to another series clears its books and chapters. Unlink its characters first.</p>}
      </div>

      <div className="space-y-1.5">
        <Label htmlFor="object-description">Description</Label>
        <MentionEditor
          id="object-description"
          value={description}
          onChange={setDescription}
          sourceType="OBJECT"
          sourceId={object?.id}
          placeholder="What it looks like, where it came from, what it can do… Type {{ to mention someone or something."
        />
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-1.5">
          <p className="text-sm font-medium">Books</p>
          <CheckList
            label="Books"
            items={(loaded?.books ?? []).map((book) => ({ id: book.id, label: `${book.orderNumber}. ${book.title}` }))}
            selected={bookIds}
            onToggle={toggleBook}
            emptyText={seriesId === undefined ? 'Choose a series first.' : loaded ? 'This series has no books yet.' : 'Loading…'}
          />
        </div>
        <div className="space-y-1.5">
          <p className="text-sm font-medium">Chapters</p>
          <CheckList
            label="Chapters"
            items={(loaded?.chapters ?? []).map((chapter) => ({
              id: chapter.id,
              label: `${chapter.orderNumber}. ${chapter.title}`,
              hint: chapter.bookTitle,
            }))}
            selected={chapterIds}
            onToggle={toggleChapter}
            emptyText={seriesId === undefined ? 'Choose a series first.' : loaded ? 'No chapters yet.' : 'Loading…'}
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
          {isLoading ? 'Saving…' : object ? 'Save changes' : 'Create object'}
        </Button>
      </div>
    </form>
  )
}
