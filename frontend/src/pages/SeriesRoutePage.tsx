import { useEffect, useState } from 'react'
import { Navigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import type { SeriesNavigationInfo } from '@/lib/api'
import { seriesApi } from '@/lib/api'
import { BookSelectionPage } from '@/pages/BookSelectionPage'
import { MentionText } from '@/components/MentionText'
import { Card } from '@/components/ui/card'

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
          <h2 className="font-semibold">{seriesInfo.title}</h2>
          <MentionText
            text={seriesInfo.description}
            sourceType="SERIES"
            sourceId={seriesInfo.seriesId}
            className="text-sm text-muted-foreground"
          />
        </Card>
      </div>
      <BookSelectionPage />
    </>
  )
}
