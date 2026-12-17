import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import { extractApiError, mentionApi, type Chapter, type ChapterRequest } from '@/lib/api'

interface ChapterFormProps {
  chapter?: Chapter
  bookId: number
  /** Number of chapters already in the book. */
  chapterCount?: number
  isLoading?: boolean
  onSubmit: (request: ChapterRequest) => Promise<void> | void
  onCancel: () => void
}

export function ChapterForm({ chapter, bookId, chapterCount = 0, isLoading, onSubmit, onCancel }: ChapterFormProps) {
  // A new chapter can go anywhere up to the end; an existing one can move within the book.
  const maxOrderNumber = chapter ? Math.max(chapterCount, 1) : chapterCount + 1
  const [title, setTitle] = useState(chapter?.title ?? '')
  const [description, setDescription] = useState(chapter?.description ?? '')
  const [orderNumber, setOrderNumber] = useState<number>(chapter?.orderNumber ?? chapterCount + 1)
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
          sourceType: 'CHAPTER',
          sourceId: chapter?.id ?? 0,
          description: normalizedDescription,
        })
      } catch (err) {
        setError(extractApiError(err, 'Description mentions could not be resolved'))
        return
      }
    }

    await onSubmit({
      bookId,
      title: title.trim(),
      description: normalizedDescription || undefined,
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
        <CharacterMentionInput
          id="chapter-description"
          value={description}
          onChange={setDescription}
          sourceType="CHAPTER"
          sourceId={chapter?.id}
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
          max={maxOrderNumber}
          value={orderNumber}
          onChange={(e) => setOrderNumber(Number(e.target.value))}
        />
        <p className="text-xs text-muted-foreground">
          Other chapters in the book move up or down to make room.
        </p>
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
