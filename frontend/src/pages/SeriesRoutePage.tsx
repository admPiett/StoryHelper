import { useEffect, useState } from 'react'
import { Navigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import type { SeriesNavigationInfo } from '@/lib/api'
import { seriesApi } from '@/lib/api'
import { BookSelectionPage } from '@/pages/BookSelectionPage'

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

  return <BookSelectionPage />
}
