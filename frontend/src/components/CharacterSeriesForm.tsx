import { useMemo, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import type { Book, Chapter, CharacterRequest } from '@/lib/api'

interface CharacterSeriesFormProps {
  seriesId: number
  books: Book[]
  chapters: Chapter[]
  isLoading?: boolean
  onSubmit: (payload: {
    character: CharacterRequest
    selectedBookIds: number[]
    selectedChapterIds: number[]
  }) => Promise<void> | void
  onCancel: () => void
}

export function CharacterSeriesForm({
  seriesId,
  books,
  chapters,
  isLoading,
  onSubmit,
  onCancel,
}: CharacterSeriesFormProps) {
  const [middleName, setMiddleName] = useState('')
  const [firstName, setFirstName] = useState('')
  const [lastName, setLastName] = useState('')
  const [title, setTitle] = useState('')
  const [age, setAge] = useState('')
  const [biography, setBiography] = useState('')
  const [height, setHeight] = useState('')
  const [weight, setWeight] = useState('')
  const [gender, setGender] = useState('')
  const [eyeColor, setEyeColor] = useState('')
  const [hairColor, setHairColor] = useState('')
  const [selectedBookIds, setSelectedBookIds] = useState<number[]>([])
  const [selectedChapterIds, setSelectedChapterIds] = useState<number[]>([])
  const [error, setError] = useState<string | null>(null)

  const chaptersByBook = useMemo(() => {
    const map = new Map<number, Chapter[]>()
    for (const chapter of chapters) {
      const list = map.get(chapter.bookId) ?? []
      list.push(chapter)
      map.set(chapter.bookId, list)
    }
    return map
  }, [chapters])

  const toggleBook = (bookId: number) => {
    setSelectedBookIds((prev) =>
      prev.includes(bookId) ? prev.filter((id) => id !== bookId) : [...prev, bookId],
    )
  }

  const toggleChapter = (chapterId: number) => {
    setSelectedChapterIds((prev) =>
      prev.includes(chapterId) ? prev.filter((id) => id !== chapterId) : [...prev, chapterId],
    )
  }

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()

    if (!firstName.trim() && !lastName.trim()) {
      setError('At least first name or last name is required')
      return
    }
    if (selectedBookIds.length === 0) {
      setError('Character must be associated with at least one book')
      return
    }

    setError(null)

    const ageNumber = age.trim() ? Number(age) : undefined
    await onSubmit({
      character: {
        seriesId,
        firstName: firstName.trim() || undefined,
        middleName: middleName.trim() || undefined,
        lastName: lastName.trim() || undefined,
        title: title.trim() || undefined,
        age: Number.isFinite(ageNumber) ? ageNumber : undefined,
        biography: biography.trim() || undefined,
        height: height.trim() || undefined,
        weight: weight.trim() || undefined,
        gender: gender.trim() || undefined,
        eyeColor: eyeColor.trim() || undefined,
        hairColor: hairColor.trim() || undefined,
      },
      selectedBookIds,
      selectedChapterIds,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <p className="text-sm text-muted-foreground">Series #{seriesId}</p>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
        <div className="space-y-1">
          <Label htmlFor="char-title">Title</Label>
          <Input id="char-title" value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-first">First Name</Label>
          <Input id="char-first" value={firstName} onChange={(e) => setFirstName(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-middle">Middle Name</Label>
          <Input id="char-middle" value={middleName} onChange={(e) => setMiddleName(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-last">Last Name</Label>
          <Input id="char-last" value={lastName} onChange={(e) => setLastName(e.target.value)} />
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
        <div className="space-y-1">
          <Label htmlFor="char-age">Age</Label>
          <Input id="char-age" type="number" min={0} value={age} onChange={(e) => setAge(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-height">Height</Label>
          <Input id="char-height" value={height} onChange={(e) => setHeight(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-weight">Weight</Label>
          <Input id="char-weight" value={weight} onChange={(e) => setWeight(e.target.value)} />
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
        <div className="space-y-1">
          <Label htmlFor="char-gender">Gender</Label>
          <Input id="char-gender" value={gender} onChange={(e) => setGender(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-eye">Eye Color</Label>
          <Input id="char-eye" value={eyeColor} onChange={(e) => setEyeColor(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="char-hair">Hair Color</Label>
          <Input id="char-hair" value={hairColor} onChange={(e) => setHairColor(e.target.value)} />
        </div>
      </div>

      <div className="space-y-1">
        <Label htmlFor="char-bio">Biography</Label>
        <Textarea id="char-bio" value={biography} onChange={(e) => setBiography(e.target.value)} className="min-h-[90px]" />
      </div>

      <div className="space-y-2">
        <Label>Associate Books (required)</Label>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-2 rounded-md border p-3 max-h-48 overflow-y-auto">
          {books.map((book) => (
            <label key={book.id} className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={selectedBookIds.includes(book.id)}
                onChange={() => toggleBook(book.id)}
              />
              <span>#{book.orderNumber} {book.title}</span>
            </label>
          ))}
        </div>
      </div>

      <div className="space-y-2">
        <Label>Associate Chapters (optional)</Label>
        <div className="rounded-md border p-3 max-h-56 overflow-y-auto space-y-3">
          {books.map((book) => {
            const list = chaptersByBook.get(book.id) ?? []
            if (!list.length) return null
            return (
              <div key={book.id}>
                <p className="text-xs text-muted-foreground mb-1">{book.title}</p>
                <div className="grid grid-cols-1 gap-1">
                  {list.map((chapter) => (
                    <label key={chapter.id} className="flex items-center gap-2 text-sm">
                      <input
                        type="checkbox"
                        checked={selectedChapterIds.includes(chapter.id)}
                        onChange={() => toggleChapter(chapter.id)}
                      />
                      <span>#{chapter.orderNumber} {chapter.title}</span>
                    </label>
                  ))}
                </div>
              </div>
            )
          })}
        </div>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>Cancel</Button>
        <Button type="submit" disabled={isLoading}>{isLoading ? 'Saving...' : 'Create Character'}</Button>
      </div>
    </form>
  )
}
