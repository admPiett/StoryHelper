import { useEffect, useState } from 'react'
import type { Chapter, StoryEvent } from '@/lib/api'
import { bookApi, chapterApi, eventApi } from '@/lib/api'

export interface ChapterOption extends Chapter {
  bookTitle: string
}

/** The events and chapters on a series' timeline, which periods can follow and "as of" can pick. */
export interface TimelineAnchors {
  timeline: number
  events: StoryEvent[]
  /** In book order, then chapter order. */
  chapters: ChapterOption[]
}

/**
 * Loads the events and chapters on a series' timeline: undefined while loading or with no series.
 * Events dated on another series' timeline are left out, since they can't be placed on this one.
 */
export function useTimelineAnchors(timeline: number | undefined): TimelineAnchors | undefined {
  const [loaded, setLoaded] = useState<TimelineAnchors>()

  useEffect(() => {
    if (timeline === undefined) return
    let cancelled = false
    Promise.all([eventApi.getAll({ seriesId: timeline, page: 0, size: 100 }), bookApi.getBySeriesId(timeline)])
      .then(async ([{ data: events }, { data: books }]) => {
        const sortedBooks = [...books].sort((a, b) => a.orderNumber - b.orderNumber)
        const chapterLists = await Promise.all(sortedBooks.map((book) => chapterApi.getByBookId(book.id)))
        if (cancelled) return
        setLoaded({
          timeline,
          events: events.content.filter((event) => event.timelineSeriesId == null || event.timelineSeriesId === timeline),
          chapters: sortedBooks.flatMap((book, index) =>
            [...chapterLists[index].data]
              .sort((a, b) => a.orderNumber - b.orderNumber)
              .map((chapter) => ({ ...chapter, bookTitle: book.title })),
          ),
        })
      })
      .catch(() => {
        if (!cancelled) setLoaded({ timeline, events: [], chapters: [] })
      })
    return () => {
      cancelled = true
    }
  }, [timeline])

  return loaded?.timeline === timeline ? loaded : undefined
}
