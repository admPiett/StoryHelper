import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import type { LocationDetail, LocationRequest, LocationType } from '@/lib/api'

const LOCATION_TYPES: LocationType[] = [
  'Inn',
  'House',
  'Building',
  'Farm',
  'Town',
  'City',
  'Region',
  'Country',
  'Island',
  'Mountain',
  'Landmass',
]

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
      seriesIds: location?.associatedSeries?.map((item) => item.id) ?? defaultSeriesIds,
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

      <div className="space-y-1">
        <Label htmlFor="location-description">Description</Label>
        <Textarea
          id="location-description"
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          placeholder="Optional location details"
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
