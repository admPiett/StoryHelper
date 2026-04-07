import { useState } from 'react'
import { extractApiError, mentionApi, type SeriesRequest } from '@/lib/api'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'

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
    const normalizedDescription = description.trim()

    if (normalizedDescription) {
      try {
        await mentionApi.resolveDescriptionMentions({
          sourceType: 'SERIES',
          sourceId: 0,
          description: normalizedDescription,
        })
      } catch (err) {
        setError(extractApiError(err, 'Description mentions could not be resolved'))
        return
      }
    }

    await onSubmit({
      title: normalizedTitle,
      description: normalizedDescription || undefined,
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
        <CharacterMentionInput
          id="series-description"
          value={description}
          onChange={setDescription}
          sourceType="SERIES"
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
