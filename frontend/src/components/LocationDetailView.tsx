import { ArrowLeft, MapPinned } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { LocationContainmentManager } from '@/components/LocationContainmentManager'
import { LocationSeriesBookPicker } from '@/components/LocationSeriesBookPicker'
import { MentionText } from '@/components/MentionText'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { MentionReferences } from '@/components/elements/MentionReferences'
import type { Location, LocationDetail } from '@/lib/api'

interface LocationDetailViewProps {
  location?: LocationDetail
  availableLocations: Location[]
  defaultSeriesId?: number
  onBackToList: () => void
  onContainmentUpdated: (locationId: number) => Promise<void>
  onAssociationUpdated: (locationId: number) => Promise<void>
}

export function LocationDetailView({
  location,
  availableLocations,
  defaultSeriesId,
  onBackToList,
  onContainmentUpdated,
  onAssociationUpdated,
}: LocationDetailViewProps) {
  if (!location) {
    return (
      <section className="rounded-xl border bg-card p-6 shadow-sm">
        <div className="flex items-center gap-2 text-muted-foreground">
          <MapPinned className="h-4 w-4" />
          <p>Select a location to view its details.</p>
        </div>
      </section>
    )
  }

  return (
    <section className="rounded-xl border bg-card p-6 shadow-sm space-y-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h2 className="text-2xl font-semibold tracking-tight">{location.name}</h2>
          <div className="mt-2 flex flex-wrap gap-2">
            <Badge variant="secondary">{location.type}</Badge>
          </div>
        </div>
        <Button variant="ghost" onClick={onBackToList}>
          <ArrowLeft className="h-4 w-4" />
          Back to List
        </Button>
      </div>

      <div>
        <p className="mb-1 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Description</p>
        {location.description ? (
          <MentionText
            text={location.description}
            sourceType="LOCATION"
            sourceId={location.id}
            className="text-sm whitespace-pre-wrap text-muted-foreground"
          />
        ) : (
          <p className="text-sm text-muted-foreground">No description provided.</p>
        )}
      </div>

      <Separator />

      <div className="grid gap-4 md:grid-cols-2">
        <LocationSeriesBookPicker
          location={location}
          defaultSeriesId={defaultSeriesId}
          onUpdated={onAssociationUpdated}
        />
      </div>

      <Separator />

      <AsOfSection seriesIds={(location.associatedSeries ?? []).map((series) => series.id)}>
        {(point) => (
          <>
            <LocationContainmentManager
              location={location}
              availableLocations={availableLocations}
              onUpdated={onContainmentUpdated}
              asOf={point}
            />

            <Separator />

            <ElementLinks
              element={{
                id: location.id,
                kind: 'LOCATION',
                name: location.name,
                seriesIds: (location.associatedSeries ?? []).map((series) => series.id),
              }}
              asOf={point}
            />
          </>
        )}
      </AsOfSection>

      <Separator />

      <MentionReferences elementId={location.id} />
    </section>
  )
}
