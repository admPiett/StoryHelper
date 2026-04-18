import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { BookOpen, FolderOpen, MapPinned, Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { SeriesForm } from '@/components/SeriesForm'
import { MentionText } from '@/components/MentionText'
import type { SeriesNavigationInfo } from '@/lib/api'
import { extractApiError, seriesApi } from '@/lib/api'

export function SeriesSelectionPage() {
  const navigate = useNavigate()
  const [series, setSeries] = useState<SeriesNavigationInfo[]>([])
  const [loading, setLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [showSeriesForm, setShowSeriesForm] = useState(false)

  useEffect(() => {
    const load = async () => {
      setLoading(true)
      try {
        const { data } = await seriesApi.getAll()
        setSeries(data)
      } catch (err) {
        toast.error(extractApiError(err, 'Failed to load series'))
      } finally {
        setLoading(false)
      }
    }
    void load()
  }, [])

  const onSelect = (entry: SeriesNavigationInfo) => {
    if (entry.nextStep === 'BOOK_DIRECT' && entry.defaultBookId) {
      navigate(`/book/${entry.defaultBookId}`)
      return
    }
    navigate(`/series/${entry.seriesId}`)
  }

  const handleCreateSeries = async (payload: { title: string; description?: string }) => {
    setIsSaving(true)
    try {
      await seriesApi.create(payload)
      const { data } = await seriesApi.getAll()
      setSeries(data)
      setShowSeriesForm(false)
      toast.success('Series created')
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to create series'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <div className="min-h-screen bg-background">
      <header className="border-b bg-card sticky top-0 z-10">
        <div className="max-w-6xl mx-auto px-4 py-4 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <BookOpen className="h-6 w-6 text-primary" />
            <h1 className="text-xl font-bold tracking-tight">Story Helper</h1>
            <span className="text-muted-foreground text-sm hidden sm:inline">· Select Series</span>
          </div>
          <div className="flex items-center gap-2">
            <Button variant="outline" onClick={() => navigate('/locations')}>
              <MapPinned className="h-4 w-4 mr-1" /> Locations
            </Button>
            <Button onClick={() => setShowSeriesForm(true)}>
              <Plus className="h-4 w-4 mr-1" /> Create Series
            </Button>
          </div>
        </div>
      </header>

      <main className="max-w-6xl mx-auto px-4 py-6">
        {loading ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="h-28 rounded-lg bg-muted animate-pulse" />
            ))}
          </div>
        ) : series.length === 0 ? (
          <Card className="p-10 text-center text-muted-foreground">
            <FolderOpen className="h-10 w-10 mx-auto mb-3 opacity-40" />
            <p className="font-medium">No series available yet</p>
            <p className="text-sm mt-1">Create your first series to begin organizing your story.</p>
            <div className="mt-4">
              <Button onClick={() => setShowSeriesForm(true)}>
                <Plus className="h-4 w-4 mr-1" /> Create Series
              </Button>
            </div>
          </Card>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {series.map((entry) => (
              <Card key={entry.seriesId} className="p-4 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <h2 className="font-semibold leading-tight">{entry.title}</h2>
                  <Badge variant="secondary">{entry.bookCount} books</Badge>
                </div>
                <div className="text-sm text-muted-foreground">
                  {entry.nextStep === 'BOOK_DIRECT' ? 'Opens directly to the only book' : 'Choose a book or view series characters'}
                </div>
                <MentionText
                  text={entry.description}
                  sourceType="SERIES"
                  sourceId={entry.seriesId}
                  className="text-sm text-muted-foreground"
                />
                <Button className="w-full" onClick={() => onSelect(entry)}>
                  Open Series
                </Button>
              </Card>
            ))}
          </div>
        )}
      </main>

      <Dialog open={showSeriesForm} onOpenChange={setShowSeriesForm}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>Create Series</DialogTitle>
          </DialogHeader>
          <SeriesForm
            isLoading={isSaving}
            onSubmit={handleCreateSeries}
            onCancel={() => setShowSeriesForm(false)}
          />
        </DialogContent>
      </Dialog>
    </div>
  )
}
