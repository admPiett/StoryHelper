import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { ChevronRight, Globe, Pencil } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { MentionText } from '@/components/MentionText'
import { SeriesForm } from '@/components/SeriesForm'
import { extractApiError, seriesApi, type SeriesDetail, type SeriesRequest } from '@/lib/api'

/**
 * A series' description and setting: the world its story takes place in. It has its own page
 * because a series with one book opens straight at that book.
 */
export function SeriesAboutPage() {
  const { seriesId } = useParams<{ seriesId: string }>()
  const id = Number(seriesId)
  const [series, setSeries] = useState<SeriesDetail | null>()
  const [editing, setEditing] = useState(false)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    let cancelled = false
    seriesApi
      .getDetails(id)
      .then(({ data }) => !cancelled && setSeries(data))
      .catch((err) => {
        if (cancelled) return
        setSeries(null)
        toast.error(extractApiError(err, "Couldn't load the series"))
      })
    return () => {
      cancelled = true
    }
  }, [id])

  const save = async (request: SeriesRequest) => {
    setSaving(true)
    try {
      const { data } = await seriesApi.update(id, request)
      setSeries(data)
      setEditing(false)
      toast.success('Series saved')
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't save the series"))
    } finally {
      setSaving(false)
    }
  }

  if (series === undefined) {
    return <p className="px-4 py-6 text-muted-foreground">Loading series…</p>
  }
  if (series === null) {
    return (
      <div className="px-4 py-6 text-muted-foreground">
        <p>This series couldn't be found.</p>
        <Link to="/" className="underline-offset-4 hover:underline">
          Back to your series
        </Link>
      </div>
    )
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-6">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <nav aria-label="Breadcrumb" className="flex items-center gap-1 text-sm text-muted-foreground">
            <Link to={`/series/${series.id}`} className="hover:text-foreground hover:underline">
              {series.title}
            </Link>
            <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
            <span aria-current="page">About</span>
          </nav>
          <h1 className="mt-1 flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Globe className="h-6 w-6 shrink-0" aria-hidden="true" /> {series.title}
          </h1>
        </div>
        {!editing && (
          <Button variant="outline" onClick={() => setEditing(true)}>
            <Pencil className="mr-1 h-4 w-4" aria-hidden="true" /> Edit
          </Button>
        )}
      </div>

      {editing ? (
        <Card className="p-5">
          <SeriesForm series={series} isLoading={saving} onSubmit={save} onCancel={() => setEditing(false)} />
        </Card>
      ) : (
        <>
          <section aria-labelledby="series-description-heading" className="space-y-2">
            <h2 id="series-description-heading" className="text-lg font-semibold">
              Description
            </h2>
            {series.description ? (
              <MentionText
                text={series.description}
                sourceType="SERIES"
                sourceId={series.id}
                className="whitespace-pre-wrap text-sm text-muted-foreground"
              />
            ) : (
              <p className="text-sm text-muted-foreground">No description yet.</p>
            )}
          </section>

          <section aria-labelledby="series-setting-heading" className="space-y-2">
            <h2 id="series-setting-heading" className="text-lg font-semibold">
              Setting
            </h2>
            <p className="text-xs text-muted-foreground">The world the story takes place in: its history, peoples, places and powers.</p>
            {series.setting ? (
              <MentionText
                text={series.setting}
                sourceType="SERIES_SETTING"
                sourceId={series.id}
                className="whitespace-pre-wrap text-sm"
              />
            ) : (
              <p className="text-sm text-muted-foreground">No setting yet. Use Edit to write the history of your world.</p>
            )}
          </section>
        </>
      )}
    </div>
  )
}
