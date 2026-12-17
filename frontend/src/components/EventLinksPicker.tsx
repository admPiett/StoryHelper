import { useEffect, useMemo, useState } from 'react'
import { CheckList, type CheckListItem } from '@/components/CheckList'
import {
  bookApi,
  chapterApi,
  characterApi,
  locationApi,
  seriesApi,
  type Book,
  type Chapter,
  type Character,
  type Location,
  type SeriesNavigationInfo,
} from '@/lib/api'
import { buildCharacterDisplayName } from '@/lib/characters'

export interface EventLinks {
  seriesIds: number[]
  bookIds: number[]
  chapterIds: number[]
  characterIds: number[]
  locationIds: number[]
}

interface EventLinksPickerProps {
  value: EventLinks
  onChange: (next: EventLinks) => void
}

const toggle = (ids: number[], id: number, checked: boolean) =>
  checked ? (ids.includes(id) ? ids : [...ids, id]) : ids.filter((other) => other !== id)

/**
 * Choose what an event is linked to. Books appear under a ticked series and chapters under a
 * ticked book, so a book or chapter can't be linked without its parent; unticking a parent
 * unticks everything under it.
 */
export function EventLinksPicker({ value, onChange }: EventLinksPickerProps) {
  const [series, setSeries] = useState<SeriesNavigationInfo[]>([])
  const [booksBySeries, setBooksBySeries] = useState<Record<number, Book[]>>({})
  const [chaptersByBook, setChaptersByBook] = useState<Record<number, Chapter[]>>({})
  const [characters, setCharacters] = useState<Character[]>([])
  const [locations, setLocations] = useState<Location[]>([])
  const [loadError, setLoadError] = useState(false)

  useEffect(() => {
    let cancelled = false
    Promise.all([seriesApi.getAll(), characterApi.getAll(), locationApi.getAll({ page: 0, size: 100 })])
      .then(([seriesRes, charactersRes, locationsRes]) => {
        if (cancelled) return
        setSeries(seriesRes.data)
        setCharacters(charactersRes.data)
        setLocations(locationsRes.data.content)
      })
      .catch(() => {
        if (!cancelled) setLoadError(true)
      })
    return () => {
      cancelled = true
    }
  }, [])

  // Load books for ticked series and chapters for ticked books, once each.
  const seriesKey = value.seriesIds.join(',')
  useEffect(() => {
    const missing = value.seriesIds.filter((id) => !(id in booksBySeries))
    if (missing.length === 0) return
    let cancelled = false
    Promise.all(missing.map((id) => bookApi.getBySeriesId(id).then(({ data }) => [id, data] as const)))
      .then((entries) => {
        if (!cancelled) setBooksBySeries((prev) => ({ ...prev, ...Object.fromEntries(entries) }))
      })
      .catch(() => {
        if (!cancelled) setLoadError(true)
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- reload only when the ticked series change
  }, [seriesKey])

  const bookKey = value.bookIds.join(',')
  useEffect(() => {
    const missing = value.bookIds.filter((id) => !(id in chaptersByBook))
    if (missing.length === 0) return
    let cancelled = false
    Promise.all(missing.map((id) => chapterApi.getByBookId(id).then(({ data }) => [id, data] as const)))
      .then((entries) => {
        if (!cancelled) setChaptersByBook((prev) => ({ ...prev, ...Object.fromEntries(entries) }))
      })
      .catch(() => {
        if (!cancelled) setLoadError(true)
      })
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- reload only when the ticked books change
  }, [bookKey])

  const toggleSeries = (seriesId: number, checked: boolean) => {
    if (checked) {
      onChange({ ...value, seriesIds: toggle(value.seriesIds, seriesId, true) })
      return
    }
    const droppedBooks = new Set((booksBySeries[seriesId] ?? []).map((book) => book.id))
    const droppedChapters = new Set(
      [...droppedBooks].flatMap((bookId) => (chaptersByBook[bookId] ?? []).map((chapter) => chapter.id)),
    )
    onChange({
      ...value,
      seriesIds: toggle(value.seriesIds, seriesId, false),
      bookIds: value.bookIds.filter((id) => !droppedBooks.has(id)),
      chapterIds: value.chapterIds.filter((id) => !droppedChapters.has(id)),
    })
  }

  const toggleBook = (bookId: number, checked: boolean) => {
    const droppedChapters = checked ? new Set<number>() : new Set((chaptersByBook[bookId] ?? []).map((c) => c.id))
    onChange({
      ...value,
      bookIds: toggle(value.bookIds, bookId, checked),
      chapterIds: value.chapterIds.filter((id) => !droppedChapters.has(id)),
    })
  }

  const seriesTitles = useMemo(() => new Map(series.map((s) => [s.seriesId, s.title])), [series])

  // Characters from the ticked series come first.
  const characterItems: CheckListItem[] = useMemo(() => {
    const inScope = (character: Character) => value.seriesIds.includes(character.seriesId)
    return [...characters]
      .sort((a, b) => Number(inScope(b)) - Number(inScope(a)))
      .map((character) => ({
        id: character.id,
        label: buildCharacterDisplayName(character) || `Character #${character.id}`,
        hint: seriesTitles.get(character.seriesId),
      }))
  }, [characters, seriesTitles, value.seriesIds])

  const locationItems: CheckListItem[] = useMemo(
    () => locations.map((location) => ({ id: location.id, label: location.name, hint: location.type })),
    [locations],
  )

  const selectedSeries = new Set(value.seriesIds)
  const selectedBooks = new Set(value.bookIds)
  const selectedChapters = new Set(value.chapterIds)

  return (
    <div className="space-y-4">
      {loadError && <p className="text-sm text-destructive">Some options couldn't be loaded.</p>}

      <fieldset className="space-y-1.5">
        <legend className="text-sm font-medium">Series, books and chapters</legend>
        <p className="text-xs text-muted-foreground">Tick a series to see its books, and a book to see its chapters.</p>
        {series.length === 0 ? (
          <p className="text-xs text-muted-foreground">No series yet.</p>
        ) : (
          <ul className="max-h-56 overflow-y-auto rounded-md border p-1 text-sm">
            {series.map((s) => {
              const seriesChecked = selectedSeries.has(s.seriesId)
              const books = booksBySeries[s.seriesId]
              return (
                <li key={s.seriesId}>
                  <TreeCheckbox
                    label={s.title}
                    checked={seriesChecked}
                    onChange={(checked) => toggleSeries(s.seriesId, checked)}
                  />
                  {seriesChecked && (
                    <ul className="ml-6">
                      {books === undefined ? (
                        <li className="px-2 py-1 text-xs text-muted-foreground">Loading books…</li>
                      ) : books.length === 0 ? (
                        <li className="px-2 py-1 text-xs text-muted-foreground">No books in this series.</li>
                      ) : (
                        books.map((book) => {
                          const bookChecked = selectedBooks.has(book.id)
                          const chapters = chaptersByBook[book.id]
                          return (
                            <li key={book.id}>
                              <TreeCheckbox
                                label={`${book.orderNumber}. ${book.title}`}
                                checked={bookChecked}
                                onChange={(checked) => toggleBook(book.id, checked)}
                              />
                              {bookChecked && (
                                <ul className="ml-6">
                                  {chapters === undefined ? (
                                    <li className="px-2 py-1 text-xs text-muted-foreground">Loading chapters…</li>
                                  ) : chapters.length === 0 ? (
                                    <li className="px-2 py-1 text-xs text-muted-foreground">No chapters in this book.</li>
                                  ) : (
                                    chapters.map((chapter) => (
                                      <li key={chapter.id}>
                                        <TreeCheckbox
                                          label={`${chapter.orderNumber}. ${chapter.title}`}
                                          checked={selectedChapters.has(chapter.id)}
                                          onChange={(checked) =>
                                            onChange({ ...value, chapterIds: toggle(value.chapterIds, chapter.id, checked) })}
                                        />
                                      </li>
                                    ))
                                  )}
                                </ul>
                              )}
                            </li>
                          )
                        })
                      )}
                    </ul>
                  )}
                </li>
              )
            })}
          </ul>
        )}
      </fieldset>

      <div className="space-y-1.5">
        <p className="text-sm font-medium">Characters</p>
        <CheckList
          label="Characters"
          items={characterItems}
          selected={new Set(value.characterIds)}
          onToggle={(id, checked) => onChange({ ...value, characterIds: toggle(value.characterIds, id, checked) })}
          emptyText="No characters yet."
        />
      </div>

      <div className="space-y-1.5">
        <p className="text-sm font-medium">Locations</p>
        <CheckList
          label="Locations"
          items={locationItems}
          selected={new Set(value.locationIds)}
          onToggle={(id, checked) => onChange({ ...value, locationIds: toggle(value.locationIds, id, checked) })}
          emptyText="No locations yet."
        />
      </div>
    </div>
  )
}

function TreeCheckbox({ label, checked, onChange }: { label: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return (
    <label className="flex cursor-pointer items-center gap-2 rounded px-2 py-1 hover:bg-accent">
      <input
        type="checkbox"
        className="h-4 w-4 shrink-0 accent-primary"
        checked={checked}
        onChange={(event) => onChange(event.target.checked)}
      />
      <span className="truncate">{label}</span>
    </label>
  )
}
