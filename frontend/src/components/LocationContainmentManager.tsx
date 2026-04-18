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
import { extractApiError, type Location, type LocationDetail, locationApi } from '@/lib/api'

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

  const directChildIds = useMemo(
    () => new Set(location.containedLocations.map((item) => item.id)),
    [location.containedLocations],
  )

  const availableChildren = useMemo(
    () => availableLocations.filter((candidate) => candidate.id !== location.id && !directChildIds.has(candidate.id)),
    [availableLocations, directChildIds, location.id],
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

  const handleRemoveChild = async (childId: number) => {
    try {
      await locationApi.removeContained(location.id, childId)
      await onUpdated(location.id)
      toast.success('Containment removed')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to remove containment'))
    }
  }

  const handleRemoveParent = async (parentId: number) => {
    try {
      await locationApi.removeContained(parentId, location.id)
      await onUpdated(location.id)
      toast.success('Containment removed')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to remove containment'))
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
                <div
                  key={item.id}
                  className="flex items-center justify-between rounded-lg border bg-muted/40 px-3 py-2"
                >
                  <div className="text-sm text-muted-foreground">
                    <span className="font-medium text-foreground">{item.name}</span>
                    {' '}
                    <span>· {item.type}</span>
                  </div>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button variant="ghost" size="icon" className="h-8 w-8">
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
                        <AlertDialogAction onClick={() => handleRemoveChild(item.id)}>
                          Remove
                        </AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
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
              <div
                key={item.id}
                className="flex items-center justify-between rounded-lg border bg-muted/40 px-3 py-2"
              >
                <div className="text-sm text-muted-foreground">
                  <span className="font-medium text-foreground">{item.name}</span>
                  {' '}
                  <span>· {item.type}</span>
                </div>
                <AlertDialog>
                  <AlertDialogTrigger asChild>
                    <Button variant="ghost" size="icon" className="h-8 w-8">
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
                      <AlertDialogAction onClick={() => handleRemoveParent(item.id)}>
                        Remove
                      </AlertDialogAction>
                    </AlertDialogFooter>
                  </AlertDialogContent>
                </AlertDialog>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}