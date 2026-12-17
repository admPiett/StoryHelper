import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useParams } from 'react-router-dom'
import { BookOpen, ChevronLeft, ChevronRight, FileText, LayoutList, ListTree, PenLine } from 'lucide-react'
import { Button } from '@/components/ui/button'
import type { ChapterPage } from '@/lib/api'
import { chapterPageApi, extractApiError } from '@/lib/api'
import { cn } from '@/lib/utils'
import type { ChapterOutletContext } from '@/pages/chapter/chapterContext'
import { CHAPTER_TABS, chapterPath } from '@/pages/chapter/chapterContext'

const TAB_ICONS = { '': LayoutList, details: FileText, outline: ListTree, write: PenLine } as const

/**
 * A chapter's own pages: header with where it sits in the book, previous/next chapter, and tabs for
 * Overview, Details, Outline and Write.
 */
export function ChapterLayout() {
  const { chapterId } = useParams<{ chapterId: string }>()
  const id = Number(chapterId)
  const location = useLocation()
  const [loaded, setLoaded] = useState<{ id: number; page: ChapterPage } | null>(null)
  const [failure, setFailure] = useState<{ id: number; message: string } | null>(null)

  const reload = useCallback(async () => {
    try {
      const { data } = await chapterPageApi.getPage(id)
      setLoaded({ id, page: data })
      setFailure(null)
    } catch (err) {
      setFailure({ id, message: extractApiError(err, "Couldn't load this chapter") })
    }
  }, [id])

  useEffect(() => {
    let cancelled = false
    chapterPageApi
      .getPage(id)
      .then(({ data }) => {
        if (!cancelled) setLoaded({ id, page: data })
      })
      .catch((err) => {
        if (!cancelled) setFailure({ id, message: extractApiError(err, "Couldn't load this chapter") })
      })
    return () => {
      cancelled = true
    }
  }, [id])

  const setPage = useCallback((page: ChapterPage) => setLoaded({ id: page.chapter.id, page }), [])

  const page = loaded?.id === id ? loaded.page : null
  // Keep the same tab when moving to the previous or next chapter.
  const currentSegment = location.pathname.split('/')[3] ?? ''

  if (failure?.id === id && !page) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16 text-center">
        <p className="text-lg font-medium">{failure.message}</p>
        <Button asChild variant="link">
          <Link to="/">Back to your series</Link>
        </Button>
      </div>
    )
  }

  if (!page) {
    return (
      <div className="mx-auto max-w-7xl space-y-4 px-4 py-6" aria-busy="true">
        <div className="h-8 w-1/3 animate-pulse rounded bg-muted" />
        <div className="h-40 animate-pulse rounded-lg bg-muted" />
      </div>
    )
  }

  const { chapter, book, series, previousChapter, nextChapter } = page

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-20 border-b bg-card">
        <div className="mx-auto max-w-7xl px-4 pt-3">
          <nav aria-label="Breadcrumb" className="flex min-w-0 items-center gap-1 text-sm text-muted-foreground">
            <Link to={`/series/${series.id}`} className="truncate hover:text-foreground hover:underline">
              {series.title}
            </Link>
            <ChevronRight className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <Link to={`/book/${book.id}/chapters`} className="flex min-w-0 items-center gap-1 truncate hover:text-foreground hover:underline">
              <BookOpen className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              {book.title}
            </Link>
            <ChevronRight className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <span aria-current="page" className="shrink-0">
              Chapter {chapter.orderNumber} of {page.chapterCount}
            </span>
          </nav>
          <div className="flex items-center justify-between gap-4 py-2">
            <h1 className="min-w-0 truncate text-2xl font-bold tracking-tight">{chapter.title}</h1>
            <div className="flex shrink-0 gap-1">
              <ChapterStepButton target={previousChapter} segment={currentSegment} direction="previous" />
              <ChapterStepButton target={nextChapter} segment={currentSegment} direction="next" />
            </div>
          </div>
          <nav aria-label="Chapter pages" className="-mb-px flex gap-1 overflow-x-auto">
            {CHAPTER_TABS.map(({ segment, label }) => {
              const Icon = TAB_ICONS[segment]
              return (
                <NavLink
                  key={label}
                  to={chapterPath(chapter.id, segment)}
                  end
                  className={({ isActive }) =>
                    cn(
                      'inline-flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm font-medium transition-colors',
                      isActive
                        ? 'border-primary text-foreground'
                        : 'border-transparent text-muted-foreground hover:border-border hover:text-foreground',
                    )
                  }
                >
                  <Icon className="h-4 w-4" aria-hidden="true" />
                  {label}
                </NavLink>
              )
            })}
          </nav>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6">
        {/* Keyed by chapter so each tab starts fresh when moving between chapters. */}
        <div key={chapter.id}>
          <Outlet context={{ page, setPage, reload } satisfies ChapterOutletContext} />
        </div>
      </main>
    </div>
  )
}

function ChapterStepButton({
  target,
  segment,
  direction,
}: {
  target?: { id: number; title: string; orderNumber: number } | null
  segment: string
  direction: 'previous' | 'next'
}) {
  const Icon = direction === 'previous' ? ChevronLeft : ChevronRight
  const label = direction === 'previous' ? 'Previous chapter' : 'Next chapter'
  if (!target) {
    return (
      <Button variant="outline" size="icon" disabled aria-label={label}>
        <Icon className="h-4 w-4" aria-hidden="true" />
      </Button>
    )
  }
  return (
    <Button asChild variant="outline" size="icon">
      <Link to={chapterPath(target.id, segment)} aria-label={`${label}: ${target.orderNumber}. ${target.title}`} title={`${target.orderNumber}. ${target.title}`}>
        <Icon className="h-4 w-4" aria-hidden="true" />
      </Link>
    </Button>
  )
}
