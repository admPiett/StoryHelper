import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useParams } from 'react-router-dom'
import { BookOpen, CalendarDays, CalendarRange, ChevronLeft, ChevronRight, FileText, Globe, LayoutList, ListOrdered, ListTree, MapPinned, Package } from 'lucide-react'
import { Button } from '@/components/ui/button'
import type { BookPage, BookRef } from '@/lib/api'
import { bookPageApi, extractApiError } from '@/lib/api'
import { cn } from '@/lib/utils'
import type { BookOutletContext } from '@/pages/book/bookContext'
import { BOOK_TABS, bookPath } from '@/pages/book/bookContext'

const TAB_ICONS = { '': LayoutList, details: FileText, outline: ListTree, chapters: ListOrdered } as const

/**
 * A book's own pages: header with where it sits in the series, previous/next book, and tabs for
 * Overview, Details, Outline and Chapters.
 */
export function BookLayout() {
  const { bookId } = useParams<{ bookId: string }>()
  const id = Number(bookId)
  const location = useLocation()
  const [loaded, setLoaded] = useState<{ id: number; page: BookPage } | null>(null)
  const [failure, setFailure] = useState<{ id: number; message: string } | null>(null)

  const reload = useCallback(async () => {
    try {
      const { data } = await bookPageApi.getPage(id)
      setLoaded({ id, page: data })
      setFailure(null)
    } catch (err) {
      setFailure({ id, message: extractApiError(err, "Couldn't load this book") })
    }
  }, [id])

  useEffect(() => {
    let cancelled = false
    bookPageApi
      .getPage(id)
      .then(({ data }) => {
        if (!cancelled) setLoaded({ id, page: data })
      })
      .catch((err) => {
        if (!cancelled) setFailure({ id, message: extractApiError(err, "Couldn't load this book") })
      })
    return () => {
      cancelled = true
    }
  }, [id])

  const setPage = useCallback((page: BookPage) => setLoaded({ id: page.book.id, page }), [])

  const page = loaded?.id === id ? loaded.page : null
  // Keep the same tab when moving to the previous or next book.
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

  const { book, series, previousBook, nextBook } = page

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-20 border-b bg-card">
        <div className="mx-auto max-w-7xl px-4 pt-3">
          <nav aria-label="Breadcrumb" className="flex min-w-0 items-center gap-1 text-sm text-muted-foreground">
            <Link to={`/series/${series.id}`} className="truncate hover:text-foreground hover:underline">
              {series.title}
            </Link>
            <ChevronRight className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <span aria-current="page" className="flex shrink-0 items-center gap-1">
              <BookOpen className="h-3.5 w-3.5" aria-hidden="true" />
              Book {book.orderNumber} of {page.bookCount}
            </span>
          </nav>
          <div className="flex items-center justify-between gap-4 py-2">
            <h1 className="min-w-0 truncate text-2xl font-bold tracking-tight">{book.title}</h1>
            <div className="flex shrink-0 items-center gap-1">
              <Button asChild variant="outline" size="sm">
                <Link to={`/locations?bookId=${book.id}`}>
                  <MapPinned className="mr-1 h-4 w-4" aria-hidden="true" /> Locations
                </Link>
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to={`/events?bookId=${book.id}`}>
                  <CalendarRange className="mr-1 h-4 w-4" aria-hidden="true" /> Events
                </Link>
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to={`/objects?bookId=${book.id}`}>
                  <Package className="mr-1 h-4 w-4" aria-hidden="true" /> Objects
                </Link>
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to={`/series/${series.id}/calendar`}>
                  <CalendarDays className="mr-1 h-4 w-4" aria-hidden="true" /> Calendar
                </Link>
              </Button>
              <Button asChild variant="outline" size="sm" className="mr-2">
                <Link to={`/series/${series.id}/about`} title={`About ${series.title}: its description and setting`}>
                  <Globe className="mr-1 h-4 w-4" aria-hidden="true" /> About
                </Link>
              </Button>
              <BookStepButton target={previousBook} segment={currentSegment} direction="previous" />
              <BookStepButton target={nextBook} segment={currentSegment} direction="next" />
            </div>
          </div>
          <nav aria-label="Book pages" className="-mb-px flex gap-1 overflow-x-auto">
            {BOOK_TABS.map(({ segment, label }) => {
              const Icon = TAB_ICONS[segment]
              return (
                <NavLink
                  key={label}
                  to={bookPath(book.id, segment)}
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
                  {segment === 'chapters' && (
                    <span className="rounded-full bg-muted px-1.5 text-xs tabular-nums text-muted-foreground">
                      {page.chapters.length}
                    </span>
                  )}
                </NavLink>
              )
            })}
          </nav>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6">
        {/* Keyed by book so each tab starts fresh when moving between books. */}
        <div key={book.id}>
          <Outlet context={{ page, setPage, reload } satisfies BookOutletContext} />
        </div>
      </main>
    </div>
  )
}

function BookStepButton({
  target,
  segment,
  direction,
}: {
  target?: BookRef | null
  segment: string
  direction: 'previous' | 'next'
}) {
  const Icon = direction === 'previous' ? ChevronLeft : ChevronRight
  const label = direction === 'previous' ? 'Previous book' : 'Next book'
  if (!target) {
    return (
      <Button variant="outline" size="icon" disabled aria-label={label}>
        <Icon className="h-4 w-4" aria-hidden="true" />
      </Button>
    )
  }
  return (
    <Button asChild variant="outline" size="icon">
      <Link to={bookPath(target.id, segment)} aria-label={`${label}: ${target.orderNumber}. ${target.title}`} title={`${target.orderNumber}. ${target.title}`}>
        <Icon className="h-4 w-4" aria-hidden="true" />
      </Link>
    </Button>
  )
}
