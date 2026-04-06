import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import type { Chapter, ChapterRequest } from '@/lib/api'

interface ChapterFormProps {
  chapter?: Chapter
  bookId: number
  isLoading?: boolean
  onSubmit: (request: ChapterRequest) => Promise<void> | void
  onCancel: () => void
}

export function ChapterForm({ chapter, bookId, isLoading, onSubmit, onCancel }: ChapterFormProps) {
  const [title, setTitle] = useState(chapter?.title ?? '')
  const [description, setDescription] = useState(chapter?.description ?? '')
  const [orderNumber, setOrderNumber] = useState<number>(chapter?.orderNumber ?? 1)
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

    setError(null)
    await onSubmit({
      bookId,
      title: title.trim(),
      description: description.trim() || undefined,
      orderNumber,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div className="space-y-1">
        <Label htmlFor="chapter-title">Title</Label>
        <Input
          id="chapter-title"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Chapter title"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="chapter-description">Description</Label>
        <Textarea
          id="chapter-description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="Optional description"
          className="min-h-[100px]"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="chapter-order">Order Number</Label>
        <Input
          id="chapter-order"
          type="number"
          min={1}
          value={orderNumber}
          onChange={(e) => setOrderNumber(Number(e.target.value))}
        />
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving...' : chapter ? 'Update Chapter' : 'Create Chapter'}
        </Button>
      </div>
    </form>
  )
}
