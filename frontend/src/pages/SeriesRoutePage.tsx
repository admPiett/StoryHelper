import { useEffect, useState } from 'react'
import { Navigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { CalendarDays, CalendarRange, Globe, MapPinned, Package } from 'lucide-react'
import type { SeriesNavigationInfo } from '@/lib/api'
import { seriesApi } from '@/lib/api'
import { BookSelectionPage } from '@/pages/BookSelectionPage'
import { MentionText } from '@/components/MentionText'
import { Card } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Link } from 'react-router-dom'

export function SeriesRoutePage() {
  const { seriesId } = useParams<{ seriesId: string }>()
  const seriesIdNum = Number(seriesId)
  const [seriesInfo, setSeriesInfo] = useState<SeriesNavigationInfo | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    if (!Number.isFinite(seriesIdNum)) {
      setLoading(false)
      return
    }
    const load = async () => {
      setLoading(true)
      try {
        const { data } = await seriesApi.getById(seriesIdNum)
        setSeriesInfo(data)
      } catch {
        toast.error('Failed to load series')
      } finally {
        setLoading(false)
      }
    }
    void load()
  }, [seriesIdNum])

  if (!Number.isFinite(seriesIdNum)) {
    return <Navigate to="/" replace />
  }

  if (loading) {
    return <div className="min-h-screen flex items-center justify-center text-muted-foreground">Loading series...</div>
  }

  if (!seriesInfo) {
    return <Navigate to="/" replace />
  }

  if (seriesInfo.nextStep === 'BOOK_DIRECT' && seriesInfo.defaultBookId) {
    return <Navigate to={`/book/${seriesInfo.defaultBookId}`} replace />
  }

  return (
    <>
      <div className="max-w-6xl mx-auto px-4 pt-4">
        <Card className="p-4 space-y-2">
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-2">
              <h2 className="font-semibold">{seriesInfo.title}</h2>
              <MentionText
                text={seriesInfo.description}
                sourceType="SERIES"
                sourceId={seriesInfo.seriesId}
                className="text-sm text-muted-foreground"
              />
            </div>
            <div className="flex shrink-0 gap-2">
              <Button asChild variant="outline">
                <Link to={`/locations?seriesId=${seriesInfo.seriesId}`}>
                  <MapPinned className="h-4 w-4 mr-1" /> Locations
                </Link>
              </Button>
              <Button asChild variant="outline">
                <Link to={`/events?seriesId=${seriesInfo.seriesId}`}>
                  <CalendarRange className="h-4 w-4 mr-1" /> Events
                </Link>
              </Button>
              <Button asChild variant="outline">
                <Link to={`/objects?seriesId=${seriesInfo.seriesId}`}>
                  <Package className="h-4 w-4 mr-1" /> Objects
                </Link>
              </Button>
              <Button asChild variant="outline">
                <Link to={`/series/${seriesInfo.seriesId}/calendar`}>
                  <CalendarDays className="h-4 w-4 mr-1" /> Calendar
                </Link>
              </Button>
              <Button asChild variant="outline">
                <Link to={`/series/${seriesInfo.seriesId}/about`}>
                  <Globe className="h-4 w-4 mr-1" /> About
                </Link>
              </Button>
            </div>
          </div>
        </Card>
      </div>
      <BookSelectionPage />
    </>
  )
}
