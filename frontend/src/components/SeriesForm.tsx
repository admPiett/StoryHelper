import { useState } from 'react'
import { extractApiError, mentionApi, type MentionSourceType, type SeriesDetail, type SeriesRequest } from '@/lib/api'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { MentionEditor } from '@/components/MentionEditor'

interface SeriesFormProps {
  /** The series being edited; a new one when left out. */
  series?: SeriesDetail
  isLoading?: boolean
  onSubmit: (data: SeriesRequest) => Promise<void> | void
  onCancel: () => void
}

/** A series' title, description and setting: the world its story takes place in. */
export function SeriesForm({ series, isLoading, onSubmit, onCancel }: SeriesFormProps) {
  const [title, setTitle] = useState(series?.title ?? '')
  const [description, setDescription] = useState(series?.description ?? '')
  const [setting, setSetting] = useState(series?.setting ?? '')
  const [error, setError] = useState<string | null>(null)

  // Check a text's {{mentions}} before saving, so a name that matches nothing is shown here.
  const checkMentions = async (sourceType: MentionSourceType, text: string, label: string) => {
    if (!text) return true
    try {
      await mentionApi.resolveDescriptionMentions({ sourceType, sourceId: series?.id ?? 0, description: text })
      return true
    } catch (err) {
      setError(extractApiError(err, `${label} mentions could not be resolved`))
      return false
    }
  }

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()

    const normalizedTitle = title.trim()
    if (!normalizedTitle) {
      setError('Series title is required')
      return
    }

    setError(null)
    const normalizedDescription = description.trim()
    const normalizedSetting = setting.trim()
    if (!(await checkMentions('SERIES', normalizedDescription, 'Description'))) return
    if (!(await checkMentions('SERIES_SETTING', normalizedSetting, 'Setting'))) return

    await onSubmit({
      title: normalizedTitle,
      description: normalizedDescription || undefined,
      setting: normalizedSetting || undefined,
    })
  }

  const saveLabel = series ? 'Save changes' : 'Create Series'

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
        <MentionEditor
          id="series-description"
          value={description}
          onChange={setDescription}
          sourceType="SERIES"
          sourceId={series?.id}
          placeholder="Optional: what the series is about"
          className="min-h-[100px]"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="series-setting">Setting</Label>
        <MentionEditor
          id="series-setting"
          value={setting}
          onChange={setSetting}
          sourceType="SERIES_SETTING"
          sourceId={series?.id}
          placeholder="Optional: the world the story takes place in, such as its history, peoples, places and powers. Type {{ to mention someone or something."
          className="min-h-[200px]"
        />
      </div>

      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving…' : saveLabel}
        </Button>
      </div>
    </form>
  )
}
