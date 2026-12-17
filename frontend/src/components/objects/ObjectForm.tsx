import { useEffect, useMemo, useState } from 'react'
import { X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { CheckList } from '@/components/CheckList'
import {
  bookApi,
  chapterApi,
  characterApi,
  seriesApi,
  type Book,
  type Chapter,
  type ObjectCharacterRole,
  type SeriesNavigationInfo,
  type StoryObjectCategory,
  type StoryObjectDetail,
  type StoryObjectRequest,
} from '@/lib/api'
import { buildCharacterDisplayName } from '@/lib/characters'
import { OBJECT_CATEGORIES, OBJECT_CHARACTER_ROLES } from '@/lib/objects'

/** What a new object starts with, e.g. the book it was created from. */
export interface ObjectDefaults {
  seriesId?: number
  bookIds?: number[]
  chapterIds?: number[]
  characterIds?: number[]
}

interface ObjectFormProps {
  object?: StoryObjectDetail
  defaults?: ObjectDefaults
  isLoading?: boolean
  onSubmit: (request: StoryObjectRequest) => void | Promise<void>
  onCancel: () => void
}

interface CharacterRow {
  characterId: number
  role: ObjectCharacterRole
  notes: string
}

interface SeriesChoices {
  seriesId: number
  characters: { id: number; name: string }[]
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
  const [characters, setCharacters] = useState<CharacterRow[]>(
    object
      ? object.characters.map((c) => ({ characterId: c.id, role: c.role, notes: c.notes ?? '' }))
      : (defaults?.characterIds ?? []).map((id) => ({ characterId: id, role: 'OWNER', notes: '' })),
  )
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

  // The characters, books and chapters an object in this series can be tied to.
  useEffect(() => {
    if (seriesId === undefined) return
    let cancelled = false
    Promise.all([characterApi.getAll(undefined, seriesId), bookApi.getBySeriesId(seriesId)])
      .then(async ([{ data: characterData }, { data: books }]) => {
        const sortedBooks = [...books].sort((a, b) => a.orderNumber - b.orderNumber)
        const chapterLists = await Promise.all(sortedBooks.map((book) => chapterApi.getByBookId(book.id)))
        if (cancelled) return
        setChoices({
          seriesId,
          characters: characterData
            .map((character) => ({ id: character.id, name: buildCharacterDisplayName(character) || `Character #${character.id}` }))
            .sort((a, b) => a.name.localeCompare(b.name)),
          books: sortedBooks,
          chapters: sortedBooks.flatMap((book, index) =>
            [...chapterLists[index].data]
              .sort((a, b) => a.orderNumber - b.orderNumber)
              .map((chapter) => ({ ...chapter, bookTitle: book.title })),
          ),
        })
      })
      .catch(() => {
        if (!cancelled) setChoices({ seriesId, characters: [], books: [], chapters: [] })
      })
    return () => {
      cancelled = true
    }
  }, [seriesId])

  const loaded = choices?.seriesId === seriesId ? choices : undefined
  const characterNames = useMemo(() => {
    const names = new Map<number, string>()
    object?.characters.forEach((c) => names.set(c.id, c.name))
    loaded?.characters.forEach((c) => names.set(c.id, c.name))
    return names
  }, [object, loaded])
  const addable = loaded?.characters.filter((c) => !characters.some((row) => row.characterId === c.id)) ?? []

  const changeSeries = (value: string) => {
    const next = Number(value)
    if (next === seriesId) return
    // Characters, books and chapters belong to one series, so a new series starts them afresh.
    setSeriesId(next)
    setCharacters([])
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

  const updateRow = (characterId: number, change: Partial<CharacterRow>) =>
    setCharacters((rows) => rows.map((row) => (row.characterId === characterId ? { ...row, ...change } : row)))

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
      characters: characters.map((row) => ({
        characterId: row.characterId,
        role: row.role,
        notes: row.notes.trim() || undefined,
      })),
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
        {object && <p className="text-xs text-muted-foreground">Moving it to another series clears its characters, books and chapters.</p>}
      </div>

      <div className="space-y-1.5">
        <Label htmlFor="object-description">Description</Label>
        <Textarea
          id="object-description"
          rows={4}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="What it looks like, where it came from, what it can do…"
        />
      </div>

      <fieldset className="space-y-2" disabled={seriesId === undefined}>
        <legend className="text-sm font-medium">Characters</legend>
        <p className="text-xs text-muted-foreground">
          Who owns, carries, made or rides it. List every owner it has had, and use the notes for when and how.
        </p>
        {characters.length > 0 && (
          <ul className="space-y-2">
            {characters.map((row) => {
              const label = characterNames.get(row.characterId) ?? `Character #${row.characterId}`
              return (
                <li key={row.characterId} className="space-y-2 rounded-md border p-2">
                  <div className="flex items-center gap-2">
                    <span className="min-w-0 flex-1 truncate text-sm font-medium">{label}</span>
                    <Select value={row.role} onValueChange={(value) => updateRow(row.characterId, { role: value as ObjectCharacterRole })}>
                      <SelectTrigger className="h-8 w-40" aria-label={`${label}'s role`}>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {OBJECT_CHARACTER_ROLES.map((role) => (
                          <SelectItem key={role.value} value={role.value}>
                            {role.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8"
                      aria-label={`Remove ${label}`}
                      onClick={() => setCharacters((rows) => rows.filter((r) => r.characterId !== row.characterId))}
                    >
                      <X className="h-4 w-4" aria-hidden="true" />
                    </Button>
                  </div>
                  <Input
                    aria-label={`Notes on ${label}`}
                    placeholder="Notes, e.g. found it in the troll hoard"
                    value={row.notes}
                    maxLength={5000}
                    onChange={(e) => updateRow(row.characterId, { notes: e.target.value })}
                    className="h-8"
                  />
                </li>
              )
            })}
          </ul>
        )}
        <Select
          value={NONE}
          onValueChange={(value) => setCharacters((rows) => [...rows, { characterId: Number(value), role: 'OWNER', notes: '' }])}
          disabled={addable.length === 0}
        >
          <SelectTrigger aria-label="Add a character">
            <SelectValue
              placeholder={
                seriesId === undefined
                  ? 'Choose a series first'
                  : !loaded
                    ? 'Loading characters…'
                    : addable.length === 0
                      ? 'No more characters in this series'
                      : 'Add a character…'
              }
            />
          </SelectTrigger>
          <SelectContent>
            {addable.map((character) => (
              <SelectItem key={character.id} value={String(character.id)}>
                {character.name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </fieldset>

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
