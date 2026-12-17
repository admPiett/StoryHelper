import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import { extractApiError, mentionApi, type Book, type BookRequest } from '@/lib/api'

interface BookFormProps {
  book?: Book
  defaultSeriesId?: number
  /** Number of books already in the series. */
  bookCount?: number
  isLoading?: boolean
  onSubmit: (request: BookRequest) => Promise<void> | void
  onCancel: () => void
}

export function BookForm({
  book,
  defaultSeriesId,
  bookCount = 0,
  isLoading,
  onSubmit,
  onCancel,
}: BookFormProps) {
  // A new book can go anywhere up to the end; an existing one can move within the series.
  const maxOrderNumber = book ? Math.max(bookCount, 1) : bookCount + 1
  const [title, setTitle] = useState(book?.title ?? '')
  const [description, setDescription] = useState(book?.description ?? '')
  const [orderNumber, setOrderNumber] = useState<number>(book?.orderNumber ?? bookCount + 1)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    if (!title.trim()) {
      setError('Title is required')
      return
    }
    if (!Number.isInteger(orderNumber) || orderNumber < 1 || orderNumber > maxOrderNumber) {
      setError(`Order number must be between 1 and ${maxOrderNumber}`)
      return
    }

    setError(null)
    const normalizedDescription = description.trim()

    if (normalizedDescription) {
      try {
        await mentionApi.resolveDescriptionMentions({
          sourceType: 'BOOK',
          sourceId: book?.id ?? 0,
          description: normalizedDescription,
        })
      } catch (err) {
        setError(extractApiError(err, 'Description mentions could not be resolved'))
        return
      }
    }

    await onSubmit({
      seriesId: defaultSeriesId,
      title: title.trim(),
      description: normalizedDescription || undefined,
      orderNumber,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div className="space-y-1">
        <Label htmlFor="book-title">Title</Label>
        <Input
          id="book-title"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Book title"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="book-description">Description</Label>
        <CharacterMentionInput
          id="book-description"
          value={description}
          onChange={setDescription}
          sourceType="BOOK"
          sourceId={book?.id}
          placeholder="Optional description"
          className="min-h-[100px]"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="book-order">Order Number</Label>
        <Input
          id="book-order"
          type="number"
          min={1}
          max={maxOrderNumber}
          value={orderNumber}
          onChange={(e) => setOrderNumber(Number(e.target.value))}
        />
        <p className="text-xs text-muted-foreground">
          Other books in the series move up or down to make room.
        </p>
      </div>

      <p className="text-xs text-muted-foreground">
        {defaultSeriesId
          ? `This book will be added to series #${defaultSeriesId}.`
          : 'No series selected: creating a book will auto-create a stand-alone series.'}
      </p>

      {error && <p className="text-sm text-destructive">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving...' : book ? 'Update Book' : 'Create Book'}
        </Button>
      </div>
    </form>
  )
}
