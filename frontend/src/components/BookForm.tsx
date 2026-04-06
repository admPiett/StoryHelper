import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import type { Book, BookRequest } from '@/lib/api'

interface BookFormProps {
  book?: Book
  defaultSeriesId?: number
  existingOrderNumbers?: number[]
  isLoading?: boolean
  onSubmit: (request: BookRequest) => Promise<void> | void
  onCancel: () => void
}

export function BookForm({
  book,
  defaultSeriesId,
  existingOrderNumbers = [],
  isLoading,
  onSubmit,
  onCancel,
}: BookFormProps) {
  const [title, setTitle] = useState(book?.title ?? '')
  const [description, setDescription] = useState(book?.description ?? '')
  const [orderNumber, setOrderNumber] = useState<number>(book?.orderNumber ?? 1)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    if (!title.trim()) {
      setError('Title is required')
      return
    }
    if (!Number.isInteger(orderNumber) || orderNumber < 1) {
      setError('Order number must be a positive integer')
      return
    }

    const duplicate = existingOrderNumbers.includes(orderNumber)
      && (!book || book.orderNumber !== orderNumber)
    if (duplicate) {
      setError('Order number already exists in this series')
      return
    }

    setError(null)
    await onSubmit({
      seriesId: defaultSeriesId,
      title: title.trim(),
      description: description.trim() || undefined,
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
        <Textarea
          id="book-description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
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
          value={orderNumber}
          onChange={(e) => setOrderNumber(Number(e.target.value))}
        />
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
