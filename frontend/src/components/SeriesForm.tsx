import { useState } from 'react'
import type { SeriesRequest } from '@/lib/api'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'

interface SeriesFormProps {
  isLoading?: boolean
  onSubmit: (data: SeriesRequest) => Promise<void> | void
  onCancel: () => void
}

export function SeriesForm({ isLoading, onSubmit, onCancel }: SeriesFormProps) {
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()

    const normalizedTitle = title.trim()
    if (!normalizedTitle) {
      setError('Series title is required')
      return
    }

    setError(null)
    await onSubmit({
      title: normalizedTitle,
      description: description.trim() || undefined,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div className="space-y-1">
        <Label htmlFor="series-title">Title</Label>
        <Input
          id="series-title"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Series title"
          autoFocus
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="series-description">Description</Label>
        <Textarea
          id="series-description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="Optional description"
          className="min-h-[100px]"
        />
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>Cancel</Button>
        <Button type="submit" disabled={isLoading}>{isLoading ? 'Creating...' : 'Create Series'}</Button>
      </div>
    </form>
  )
}
