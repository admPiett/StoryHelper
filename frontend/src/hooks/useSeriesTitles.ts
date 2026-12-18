import { useEffect, useState } from 'react'
import { seriesApi } from '@/lib/api'

/** Every series' title by id, loaded only when needed (when there's a series to choose). */
export function useSeriesTitles(needed: boolean): Record<number, string> {
  const [titles, setTitles] = useState<Record<number, string>>({})

  useEffect(() => {
    if (!needed) return
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => !cancelled && setTitles(Object.fromEntries(data.map((series) => [series.seriesId, series.title]))))
      .catch(() => undefined)
    return () => {
      cancelled = true
    }
  }, [needed])

  return titles
}
