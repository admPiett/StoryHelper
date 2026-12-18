import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { MapPinned, Plus, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { LocationCard } from '@/components/LocationCard'
import { LocationDetailView } from '@/components/LocationDetailView'
import { LocationForm } from '@/components/LocationForm'
import { extractApiError, type Location, type LocationDetail, type LocationRequest, locationApi } from '@/lib/api'

export function LocationPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const seriesIdParam = searchParams.get('seriesId')
  const bookIdParam = searchParams.get('bookId')
  const seriesId = seriesIdParam ? Number(seriesIdParam) : undefined
  const bookId = bookIdParam ? Number(bookIdParam) : undefined
  // ?location= opens that location, as links to a location's page do.
  const locationParam = searchParams.get('location')
  const requestedLocationId = locationParam ? Number(locationParam) : undefined

  const [locations, setLocations] = useState<Location[]>([])
  const [selectedLocation, setSelectedLocation] = useState<LocationDetail | undefined>()
  const [selectedLocationId, setSelectedLocationId] = useState<number | undefined>(requestedLocationId)
  // Following a link to another location while this page is open selects it too.
  const [followedLocationId, setFollowedLocationId] = useState(requestedLocationId)
  if (requestedLocationId !== followedLocationId) {
    setFollowedLocationId(requestedLocationId)
    if (requestedLocationId != null) setSelectedLocationId(requestedLocationId)
  }
  const [search, setSearch] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [showForm, setShowForm] = useState(false)
  const [editingLocation, setEditingLocation] = useState<LocationDetail | undefined>()
  const [deletingLocation, setDeletingLocation] = useState<Location | undefined>()

  const scopeLabel = useMemo(() => {
    if (bookId) {
      return `Book #${bookId}`
    }
    if (seriesId) {
      return `Series #${seriesId}`
    }
    return 'Global'
  }, [bookId, seriesId])

  const loadLocations = useCallback(async (searchTerm?: string) => {
    setIsLoading(true)
    try {
      const { data } = await locationApi.getAll({
        page: 0,
        size: 100,
        seriesId,
        bookId,
        search: searchTerm || undefined,
      })
      setLocations(data.content)
      setSelectedLocationId((current) => {
        // The location asked for stays open even when the list (or its search) leaves it out.
        if (current && (current === requestedLocationId || data.content.some((location) => location.id === current))) {
          return current
        }
        return data.content[0]?.id
      })
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to load locations'))
    } finally {
      setIsLoading(false)
    }
  }, [bookId, seriesId, requestedLocationId])

  const loadLocationDetail = useCallback(async (locationId: number) => {
    try {
      const { data } = await locationApi.getById(locationId)
      setSelectedLocation(data)
      return data
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to load location details'))
      setSelectedLocation(undefined)
      return undefined
    }
  }, [])

  useEffect(() => {
    void loadLocations()
  }, [loadLocations])

  useEffect(() => {
    if (selectedLocationId == null) {
      setSelectedLocation(undefined)
      return
    }
    void loadLocationDetail(selectedLocationId)
  }, [loadLocationDetail, selectedLocationId])

  useEffect(() => {
    const timer = setTimeout(() => {
      void loadLocations(search)
    }, 300)
    return () => clearTimeout(timer)
  }, [loadLocations, search])

  const handleCreate = async (request: LocationRequest) => {
    setIsSaving(true)
    try {
      const payload: LocationRequest = {
        ...request,
        // The form starts with the page's series ticked, so an empty list means none were wanted.
        seriesIds: request.seriesIds ?? [],
        bookIds: request.bookIds && request.bookIds.length > 0 ? request.bookIds : bookId ? [bookId] : [],
      }
      const { data } = await locationApi.create(payload)
      setShowForm(false)
      setEditingLocation(undefined)
      await loadLocations(search)
      setSelectedLocationId(data.id)
      setSelectedLocation(data)
      toast.success(`${data.name} created`)
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to create location'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleUpdate = async (request: LocationRequest) => {
    if (!editingLocation) {
      return
    }

    setIsSaving(true)
    try {
      const { data } = await locationApi.update(editingLocation.id, request)
      setShowForm(false)
      setEditingLocation(undefined)
      await loadLocations(search)
      setSelectedLocationId(data.id)
      setSelectedLocation(data)
      toast.success(`${data.name} updated`)
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to update location'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deletingLocation) {
      return
    }

    try {
      await locationApi.delete(deletingLocation.id)
      toast.success(`${deletingLocation.name} deleted`)
      if (selectedLocationId === deletingLocation.id) {
        setSelectedLocationId(undefined)
        setSelectedLocation(undefined)
      }
      await loadLocations(search)
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to delete location'))
    } finally {
      setDeletingLocation(undefined)
    }
  }

  const refreshSelectedLocation = useCallback(async (locationId: number) => {
    await loadLocations(search)
    setSelectedLocationId(locationId)
    await loadLocationDetail(locationId)
  }, [loadLocationDetail, loadLocations, search])

  return (
    <div className="min-h-screen bg-background">
      <header className="border-b bg-card sticky top-0 z-10">
        <div className="max-w-7xl mx-auto px-4 py-4 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <MapPinned className="h-6 w-6 text-primary" />
            <div>
              <h1 className="text-xl font-bold tracking-tight">Locations</h1>
              <p className="text-sm text-muted-foreground">Scope: {scopeLabel}</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <Button variant="outline" onClick={() => navigate(-1)}>
              Back
            </Button>
            <Button onClick={() => { setEditingLocation(undefined); setShowForm(true) }}>
              <Plus className="h-4 w-4 mr-1" />
              New Location
            </Button>
          </div>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 py-6 space-y-6">
        <div className="flex flex-col sm:flex-row gap-3 items-start sm:items-center justify-between">
          <div className="text-sm text-muted-foreground">
            {locations.length} location{locations.length !== 1 ? 's' : ''}
          </div>
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search locations..."
              className="pl-9"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
        </div>

        <div className="grid gap-6 xl:grid-cols-[1.25fr_0.95fr]">
          <section className="space-y-4">
            {isLoading ? (
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                {Array.from({ length: 4 }).map((_, index) => (
                  <div key={index} className="h-48 rounded-lg bg-muted animate-pulse" />
                ))}
              </div>
            ) : locations.length === 0 ? (
              <Card className="p-10 text-center text-muted-foreground">
                <MapPinned className="h-10 w-10 mx-auto mb-3 opacity-40" />
                <p className="font-medium">No locations in this scope yet</p>
                <p className="text-sm mt-1">Create your first location to start mapping your world.</p>
              </Card>
            ) : (
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                {locations.map((location) => (
                  <LocationCard
                    key={location.id}
                    location={location}
                    onView={(nextLocation) => setSelectedLocationId(nextLocation.id)}
                    onEdit={(nextLocation) => {
                      setSelectedLocationId(nextLocation.id)
                      void loadLocationDetail(nextLocation.id).then((data) => {
                        if (!data) {
                          return
                        }
                        setEditingLocation(data)
                        setShowForm(true)
                      })
                    }}
                    onDelete={(nextLocation) => setDeletingLocation(nextLocation)}
                  />
                ))}
              </div>
            )}
          </section>

          <LocationDetailView
            location={selectedLocation}
            availableLocations={locations}
            defaultSeriesId={seriesId}
            onBackToList={() => {
              setSelectedLocationId(undefined)
              setSelectedLocation(undefined)
            }}
            onContainmentUpdated={refreshSelectedLocation}
            onAssociationUpdated={refreshSelectedLocation}
          />
        </div>
      </main>

      <Dialog open={showForm} onOpenChange={setShowForm}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editingLocation ? 'Edit Location' : 'Create Location'}</DialogTitle>
          </DialogHeader>
          <LocationForm
            location={editingLocation}
            defaultSeriesIds={seriesId ? [seriesId] : []}
            defaultBookIds={bookId ? [bookId] : []}
            isLoading={isSaving}
            onSubmit={editingLocation ? handleUpdate : handleCreate}
            onCancel={() => {
              setEditingLocation(undefined)
              setShowForm(false)
            }}
          />
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deletingLocation} onOpenChange={(open) => !open && setDeletingLocation(undefined)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete location?</AlertDialogTitle>
            <AlertDialogDescription>
              {deletingLocation
                ? `Delete ${deletingLocation.name}?${selectedLocation?.id === deletingLocation.id && (selectedLocation.containedLocations.length > 0 || selectedLocation.parentLocations.length > 0)
                  ? ` This will remove ${selectedLocation.parentLocations.length + selectedLocation.containedLocations.length} containment link${selectedLocation.parentLocations.length + selectedLocation.containedLocations.length === 1 ? '' : 's'}.`
                  : ' Existing containment links will be removed.'}`
                : 'Delete this location?'}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete}>Delete</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
