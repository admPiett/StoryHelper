import { useEffect, useMemo, useState } from 'react'
import { toast } from 'sonner'
import { Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog'
import { Label } from '@/components/ui/label'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { PeriodLine } from '@/components/elements/PeriodLine'
import {
  type ContainedLocation,
  extractApiError,
  type Location,
  type LocationDetail,
  locationApi,
  type PeriodRequest,
} from '@/lib/api'

interface LocationContainmentManagerProps {
  location: LocationDetail
  availableLocations: Location[]
  onUpdated: (locationId: number) => Promise<void>
}

export function LocationContainmentManager({
  location,
  availableLocations,
  onUpdated,
}: LocationContainmentManagerProps) {
  const [targetChildId, setTargetChildId] = useState<string>('')
  const [validationMessage, setValidationMessage] = useState<string>('')
  const [isChecking, setIsChecking] = useState(false)
  const [isSaving, setIsSaving] = useState(false)

  // A location can be inside another more than once, for different periods, so ones already inside are offered too.
  const availableChildren = useMemo(
    () => availableLocations.filter((candidate) => candidate.id !== location.id),
    [availableLocations, location.id],
  )

  useEffect(() => {
    if (!targetChildId) {
      setValidationMessage('')
      return
    }

    const childId = Number(targetChildId)
    if (childId === location.id) {
      setValidationMessage('A location cannot be contained within itself.')
      return
    }

    let cancelled = false
    setIsChecking(true)
    void locationApi.wouldCreateCycle(location.id, childId)
      .then(({ data }) => {
        if (cancelled) {
          return
        }
        setValidationMessage(data.wouldCreateCycle ? (data.reason || 'This containment would create a cycle.') : '')
      })
      .catch((error) => {
        if (cancelled) {
          return
        }
        setValidationMessage(extractApiError(error, 'Unable to validate containment.'))
      })
      .finally(() => {
        if (!cancelled) {
          setIsChecking(false)
        }
      })

    return () => {
      cancelled = true
    }
  }, [location.id, targetChildId])

  const handleAdd = async () => {
    if (!targetChildId) {
      toast.error('Select a location to contain')
      return
    }
    if (validationMessage) {
      toast.error(validationMessage)
      return
    }

    setIsSaving(true)
    try {
      await locationApi.addContained(location.id, Number(targetChildId))
      setTargetChildId('')
      await onUpdated(location.id)
      toast.success('Containment added')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to add containment'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleRemove = async (item: ContainedLocation) => {
    try {
      await locationApi.removeContainment(item.containmentId)
      await onUpdated(location.id)
      toast.success('Containment removed')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to remove containment'))
    }
  }

  // Errors are shown, then passed on to keep the period editor open.
  const handleSavePeriod = async (item: ContainedLocation, period: PeriodRequest | undefined) => {
    try {
      await locationApi.updateContainment(item.containmentId, period)
      await onUpdated(location.id)
    } catch (error) {
      toast.error(extractApiError(error, "Couldn't save when the containment is true"))
      throw error
    }
  }

  return (
    <div className="grid gap-4 md:grid-cols-2">
      <div className="space-y-3">
        <div>
          <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">
            Contained Locations
          </p>
          {location.containedLocations.length === 0 ? (
            <p className="text-sm text-muted-foreground">No contained locations yet.</p>
          ) : (
            <div className="space-y-2">
              {location.containedLocations.map((item) => (
                <div key={item.containmentId} className="space-y-2 rounded-lg border bg-muted/40 px-3 py-2">
                  <div className="flex items-center justify-between">
                    <div className="text-sm text-muted-foreground">
                      <span className="font-medium text-foreground">{item.name}</span>
                      {' '}
                      <span>· {item.type}</span>
                    </div>
                    <AlertDialog>
                      <AlertDialogTrigger asChild>
                        <Button variant="ghost" size="icon" className="h-8 w-8" aria-label={`Remove ${item.name} from inside ${location.name}`}>
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </AlertDialogTrigger>
                      <AlertDialogContent>
                        <AlertDialogHeader>
                          <AlertDialogTitle>Remove containment?</AlertDialogTitle>
                          <AlertDialogDescription>
                            Remove {item.name} from inside {location.name}?
                          </AlertDialogDescription>
                        </AlertDialogHeader>
                        <AlertDialogFooter>
                          <AlertDialogCancel>Cancel</AlertDialogCancel>
                          <AlertDialogAction onClick={() => handleRemove(item)}>
                            Remove
                          </AlertDialogAction>
                        </AlertDialogFooter>
                      </AlertDialogContent>
                    </AlertDialog>
                  </div>
                  <PeriodLine
                    period={item.period}
                    sharedSeriesIds={item.sharedSeriesIds ?? []}
                    pairLabel={`${location.name} and ${item.name}`}
                    subject={`${item.name} is inside ${location.name}`}
                    onSave={(period) => handleSavePeriod(item, period)}
                  />
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-lg border bg-muted/30 p-4 space-y-3">
          <p className="text-sm font-medium">Add Contained Location</p>
          <div className="space-y-1">
            <Label className="text-xs">Location</Label>
            <Select value={targetChildId} onValueChange={setTargetChildId}>
              <SelectTrigger>
                <SelectValue placeholder="Select location..." />
              </SelectTrigger>
              <SelectContent>
                {availableChildren.map((candidate) => (
                  <SelectItem key={candidate.id} value={String(candidate.id)}>
                    {candidate.name} · {candidate.type}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          {validationMessage ? (
            <p className="text-sm text-destructive">{validationMessage}</p>
          ) : isChecking ? (
            <p className="text-sm text-muted-foreground">Checking containment rules...</p>
          ) : null}
          <Button onClick={handleAdd} disabled={isSaving || isChecking || !targetChildId || !!validationMessage}>
            <Plus className="mr-1 h-4 w-4" />
            {isSaving ? 'Adding...' : 'Add Containment'}
          </Button>
        </div>
      </div>

      <div>
        <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Inside</p>
        {location.parentLocations.length === 0 ? (
          <p className="text-sm text-muted-foreground">This location is not contained by another location.</p>
        ) : (
          <div className="space-y-2">
            {location.parentLocations.map((item) => (
              <div key={item.containmentId} className="space-y-2 rounded-lg border bg-muted/40 px-3 py-2">
                <div className="flex items-center justify-between">
                  <div className="text-sm text-muted-foreground">
                    <span className="font-medium text-foreground">{item.name}</span>
                    {' '}
                    <span>· {item.type}</span>
                  </div>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button variant="ghost" size="icon" className="h-8 w-8" aria-label={`Remove ${location.name} from inside ${item.name}`}>
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>Remove containment?</AlertDialogTitle>
                        <AlertDialogDescription>
                          Remove {location.name} from inside {item.name}?
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>Cancel</AlertDialogCancel>
                        <AlertDialogAction onClick={() => handleRemove(item)}>
                          Remove
                        </AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                </div>
                <PeriodLine
                  period={item.period}
                  sharedSeriesIds={item.sharedSeriesIds ?? []}
                  pairLabel={`${item.name} and ${location.name}`}
                  subject={`${location.name} is inside ${item.name}`}
                  onSave={(period) => handleSavePeriod(item, period)}
                />
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}