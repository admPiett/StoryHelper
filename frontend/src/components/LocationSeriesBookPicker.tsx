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
import {
  bookApi,
  extractApiError,
  locationApi,
  seriesApi,
  type Book,
  type LocationDetail,
  type SeriesNavigationInfo,
} from '@/lib/api'

interface LocationSeriesBookPickerProps {
  location: LocationDetail
  defaultSeriesId?: number
  onUpdated: (locationId: number) => Promise<void>
}

export function LocationSeriesBookPicker({
  location,
  defaultSeriesId,
  onUpdated,
}: LocationSeriesBookPickerProps) {
  const [seriesOptions, setSeriesOptions] = useState<SeriesNavigationInfo[]>([])
  const [bookOptions, setBookOptions] = useState<Book[]>([])
  const [selectedSeriesId, setSelectedSeriesId] = useState<string>('')
  const [selectedBookSeriesId, setSelectedBookSeriesId] = useState<string>('')
  const [selectedBookId, setSelectedBookId] = useState<string>('')
  const [isLoadingSeries, setIsLoadingSeries] = useState(true)
  const [isLoadingBooks, setIsLoadingBooks] = useState(false)
  const [isSaving, setIsSaving] = useState(false)

  const associatedSeriesIds = useMemo(
    () => new Set(location.associatedSeries.map((item) => item.id)),
    [location.associatedSeries],
  )
  const associatedBookIds = useMemo(
    () => new Set(location.associatedBooks.map((item) => item.id)),
    [location.associatedBooks],
  )

  const availableSeries = useMemo(
    () => seriesOptions.filter((item) => !associatedSeriesIds.has(item.seriesId)),
    [associatedSeriesIds, seriesOptions],
  )
  const availableBooks = useMemo(
    () => bookOptions.filter((item) => !associatedBookIds.has(item.id)),
    [associatedBookIds, bookOptions],
  )

  useEffect(() => {
    setIsLoadingSeries(true)
    void seriesApi.getAll()
      .then(({ data }) => {
        setSeriesOptions(data)
        const nextSeriesId = defaultSeriesId != null
          ? String(defaultSeriesId)
          : data[0]?.seriesId != null
            ? String(data[0].seriesId)
            : ''
        setSelectedBookSeriesId(nextSeriesId)
      })
      .catch((error) => {
        toast.error(extractApiError(error, 'Failed to load series options'))
      })
      .finally(() => {
        setIsLoadingSeries(false)
      })
  }, [defaultSeriesId])

  useEffect(() => {
    if (!selectedBookSeriesId) {
      setBookOptions([])
      return
    }

    setIsLoadingBooks(true)
    void bookApi.getBySeriesId(Number(selectedBookSeriesId))
      .then(({ data }) => {
        setBookOptions(data)
      })
      .catch((error) => {
        toast.error(extractApiError(error, 'Failed to load book options'))
        setBookOptions([])
      })
      .finally(() => {
        setIsLoadingBooks(false)
      })
  }, [selectedBookSeriesId])

  const handleAddSeries = async () => {
    if (!selectedSeriesId) {
      toast.error('Select a series to associate')
      return
    }

    setIsSaving(true)
    try {
      await locationApi.addSeriesAssociation(location.id, Number(selectedSeriesId))
      setSelectedSeriesId('')
      await onUpdated(location.id)
      toast.success('Series association added')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to add series association'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleRemoveSeries = async (seriesId: number) => {
    try {
      await locationApi.removeSeriesAssociation(location.id, seriesId)
      await onUpdated(location.id)
      toast.success('Series association removed')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to remove series association'))
    }
  }

  const handleAddBook = async () => {
    if (!selectedBookId) {
      toast.error('Select a book to associate')
      return
    }

    setIsSaving(true)
    try {
      await locationApi.addBookAssociation(location.id, Number(selectedBookId))
      setSelectedBookId('')
      await onUpdated(location.id)
      toast.success('Book association added')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to add book association'))
    } finally {
      setIsSaving(false)
    }
  }

  const handleRemoveBook = async (bookId: number) => {
    try {
      await locationApi.removeBookAssociation(location.id, bookId)
      await onUpdated(location.id)
      toast.success('Book association removed')
    } catch (error) {
      toast.error(extractApiError(error, 'Failed to remove book association'))
    }
  }

  return (
    <div className="grid gap-4 md:grid-cols-2">
      <div className="space-y-3">
        <div>
          <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Series</p>
          {location.associatedSeries.length === 0 ? (
            <p className="text-sm text-muted-foreground">No series associations.</p>
          ) : (
            <div className="space-y-2">
              {location.associatedSeries.map((series) => (
                <div
                  key={series.id}
                  className="flex items-center justify-between rounded-lg border bg-muted/40 px-3 py-2"
                >
                  <span className="text-sm font-medium">{series.title}</span>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button variant="ghost" size="icon" className="h-8 w-8">
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>Remove series association?</AlertDialogTitle>
                        <AlertDialogDescription>
                          Remove {location.name} from the series {series.title}?
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>Cancel</AlertDialogCancel>
                        <AlertDialogAction onClick={() => handleRemoveSeries(series.id)}>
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
          <p className="text-sm font-medium">Add Series Association</p>
          <div className="space-y-1">
            <Label className="text-xs">Series</Label>
            <Select value={selectedSeriesId} onValueChange={setSelectedSeriesId}>
              <SelectTrigger>
                <SelectValue placeholder={isLoadingSeries ? 'Loading series...' : 'Select series...'} />
              </SelectTrigger>
              <SelectContent>
                {availableSeries.map((series) => (
                  <SelectItem key={series.seriesId} value={String(series.seriesId)}>
                    {series.title}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <Button onClick={handleAddSeries} disabled={isSaving || isLoadingSeries || !selectedSeriesId}>
            <Plus className="mr-1 h-4 w-4" />
            {isSaving ? 'Saving...' : 'Add Series'}
          </Button>
        </div>
      </div>

      <div className="space-y-3">
        <div>
          <p className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted-foreground">Books</p>
          {location.associatedBooks.length === 0 ? (
            <p className="text-sm text-muted-foreground">No book associations.</p>
          ) : (
            <div className="space-y-2">
              {location.associatedBooks.map((book) => (
                <div
                  key={book.id}
                  className="flex items-center justify-between rounded-lg border bg-muted/40 px-3 py-2"
                >
                  <span className="text-sm font-medium">{book.title}</span>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button variant="ghost" size="icon" className="h-8 w-8">
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>Remove book association?</AlertDialogTitle>
                        <AlertDialogDescription>
                          Remove {location.name} from the book {book.title}?
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>Cancel</AlertDialogCancel>
                        <AlertDialogAction onClick={() => handleRemoveBook(book.id)}>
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
          <p className="text-sm font-medium">Add Book Association</p>
          <div className="space-y-1">
            <Label className="text-xs">Browse Series</Label>
            <Select value={selectedBookSeriesId} onValueChange={setSelectedBookSeriesId}>
              <SelectTrigger>
                <SelectValue placeholder={isLoadingSeries ? 'Loading series...' : 'Select series...'} />
              </SelectTrigger>
              <SelectContent>
                {seriesOptions.map((series) => (
                  <SelectItem key={series.seriesId} value={String(series.seriesId)}>
                    {series.title}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-1">
            <Label className="text-xs">Book</Label>
            <Select value={selectedBookId} onValueChange={setSelectedBookId}>
              <SelectTrigger>
                <SelectValue placeholder={isLoadingBooks ? 'Loading books...' : 'Select book...'} />
              </SelectTrigger>
              <SelectContent>
                {availableBooks.map((book) => (
                  <SelectItem key={book.id} value={String(book.id)}>
                    #{book.orderNumber} {book.title}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <Button onClick={handleAddBook} disabled={isSaving || isLoadingBooks || !selectedBookId}>
            <Plus className="mr-1 h-4 w-4" />
            {isSaving ? 'Saving...' : 'Add Book'}
          </Button>
        </div>
      </div>
    </div>
  )
}