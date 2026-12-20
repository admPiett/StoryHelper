import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { MentionEditor } from '@/components/MentionEditor'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import type { LocationDetail, LocationRequest, LocationType, SeriesNavigationInfo } from '@/lib/api'
import { seriesApi } from '@/lib/api'
import { LOCATION_TYPES } from '@/lib/locations'

interface LocationFormProps {
  location?: LocationDetail
  defaultSeriesIds?: number[]
  defaultBookIds?: number[]
  isLoading?: boolean
  onSubmit: (request: LocationRequest) => Promise<void> | void
  onCancel: () => void
}

export function LocationForm({
  location,
  defaultSeriesIds = [],
  defaultBookIds = [],
  isLoading,
  onSubmit,
  onCancel,
}: LocationFormProps) {
  const [name, setName] = useState(location?.name ?? '')
  const [description, setDescription] = useState(location?.description ?? '')
  const [type, setType] = useState<LocationType>(location?.type ?? 'Town')
  const [error, setError] = useState<string | null>(null)
  // Series are chosen when creating; an existing location's series are changed on its page.
  const creating = !location
  const [seriesIds, setSeriesIds] = useState<number[]>(defaultSeriesIds)
  const [seriesOptions, setSeriesOptions] = useState<SeriesNavigationInfo[] | null>(null)

  useEffect(() => {
    if (!creating) return
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => !cancelled && setSeriesOptions(data))
      .catch(() => !cancelled && setSeriesOptions([]))
    return () => {
      cancelled = true
    }
  }, [creating])

  const toggleSeries = (id: number, checked: boolean) =>
    setSeriesIds((current) => (checked ? [...current, id] : current.filter((seriesId) => seriesId !== id)))

  useEffect(() => {
    setName(location?.name ?? '')
    setDescription(location?.description ?? '')
    setType(location?.type ?? 'Town')
    setError(null)
  }, [location])

  const handleSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!name.trim()) {
      setError('Name is required')
      return
    }

    setError(null)
    await onSubmit({
      name: name.trim(),
      description: description.trim() || undefined,
      type,
      seriesIds: location ? (location.associatedSeries ?? []).map((item) => item.id) : seriesIds,
      bookIds: location?.associatedBooks?.map((item) => item.id) ?? defaultBookIds,
    })
  }

  return (
    <form className="space-y-4" onSubmit={handleSubmit}>
      <div className="space-y-1">
        <Label htmlFor="location-name">Name</Label>
        <Input
          id="location-name"
          value={name}
          onChange={(event) => setName(event.target.value)}
          placeholder="e.g. Winterfell"
        />
      </div>

      <div className="space-y-1">
        <Label htmlFor="location-type">Type</Label>
        <Select value={type} onValueChange={(value: LocationType) => setType(value)}>
          <SelectTrigger id="location-type">
            <SelectValue placeholder="Select type" />
          </SelectTrigger>
          <SelectContent>
            {LOCATION_TYPES.map((locationType) => (
              <SelectItem key={locationType} value={locationType}>
                {locationType}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {creating && (
        <fieldset className="space-y-1">
          <legend className="text-sm font-medium">Series</legend>
          {seriesOptions === null ? (
            <p className="text-sm text-muted-foreground">Loading series…</p>
          ) : seriesOptions.length === 0 ? (
            <p className="text-sm text-muted-foreground">There are no series yet.</p>
          ) : (
            <div className="max-h-40 space-y-1 overflow-y-auto rounded-md border p-2">
              {seriesOptions.map((series) => (
                <label key={series.seriesId} className="flex items-center gap-2 text-sm">
                  <input
                    type="checkbox"
                    className="h-4 w-4"
                    checked={seriesIds.includes(series.seriesId)}
                    onChange={(event) => toggleSeries(series.seriesId, event.target.checked)}
                  />
                  {series.title}
                </label>
              ))}
            </div>
          )}
          <p className="text-xs text-muted-foreground">
            A link to a character, event or object can only be given dates on a series both are in.
          </p>
        </fieldset>
      )}

      <div className="space-y-1">
        <Label htmlFor="location-description">Description</Label>
        <MentionEditor
          id="location-description"
          value={description}
          onChange={setDescription}
          sourceType="LOCATION"
          sourceId={location?.id}
          placeholder="Optional location details. Type {{ to mention a character, place, event, object or organization."
          className="min-h-[120px]"
        />
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={isLoading}>
          {isLoading ? 'Saving...' : location ? 'Update Location' : 'Create Location'}
        </Button>
      </div>
    </form>
  )
}
