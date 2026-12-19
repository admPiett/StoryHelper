import { useEffect, useState } from 'react'
import { NavLink, matchPath, useLocation } from 'react-router-dom'
import {
  BookOpen,
  CalendarRange,
  ChevronRight,
  Landmark,
  Library,
  MapPinned,
  Package,
  PanelLeftClose,
  PanelLeftOpen,
  Users,
  type LucideIcon,
} from 'lucide-react'
import { Button } from '@/components/ui/button'
import { bookApi, seriesApi, type Book, type SeriesNavigationInfo } from '@/lib/api'
import { NAVIGATION_DATA_CHANGED } from '@/lib/navigationEvents'
import { cn } from '@/lib/utils'

interface AppSidebarProps {
  collapsed: boolean
  onToggle: () => void
}

interface Section {
  to: string
  label: string
  icon: LucideIcon
  /** Only active on an exact path match. */
  end?: boolean
}

const SECTIONS: Section[] = [
  { to: '/', label: 'Series', icon: Library, end: true },
  { to: '/characters', label: 'Characters', icon: Users },
  { to: '/locations', label: 'Locations', icon: MapPinned },
  { to: '/events', label: 'Events', icon: CalendarRange },
  { to: '/objects', label: 'Objects', icon: Package },
  { to: '/organizations', label: 'Organizations', icon: Landmark },
]

const itemBase =
  'flex items-center rounded-md text-sm transition-colors hover:bg-accent hover:text-accent-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring'

/**
 * The series the current page belongs to: the route's own series, or the series of the
 * book being viewed. That series is expanded in the panel unless the user collapsed it.
 */
function useActiveSeriesId(): number | undefined {
  const { pathname } = useLocation()
  const seriesMatch = matchPath('/series/:seriesId', pathname)
  const bookMatch = matchPath('/book/:bookId/*', pathname)
  const routeSeriesId = seriesMatch ? Number(seriesMatch.params.seriesId) : undefined
  const routeBookId = bookMatch ? Number(bookMatch.params.bookId) : undefined
  const [bookSeries, setBookSeries] = useState<{ bookId: number; seriesId: number }>()

  useEffect(() => {
    if (routeBookId === undefined || !Number.isFinite(routeBookId)) return
    let cancelled = false
    bookApi
      .getById(routeBookId)
      .then(({ data }) => {
        if (!cancelled && data?.seriesId) {
          setBookSeries({ bookId: routeBookId, seriesId: data.seriesId })
        }
      })
      .catch(() => {
        // The page itself reports a missing book; the panel just doesn't expand anything.
      })
    return () => {
      cancelled = true
    }
  }, [routeBookId])

  if (routeSeriesId !== undefined && Number.isFinite(routeSeriesId)) return routeSeriesId
  if (routeBookId !== undefined && bookSeries?.bookId === routeBookId) return bookSeries.seriesId
  return undefined
}

export function AppSidebar({ collapsed, onToggle }: AppSidebarProps) {
  const activeSeriesId = useActiveSeriesId()
  const [series, setSeries] = useState<SeriesNavigationInfo[]>()
  const [seriesError, setSeriesError] = useState(false)
  const [booksBySeries, setBooksBySeries] = useState<Record<number, Book[]>>({})
  // Explicit expand/collapse choices; series without one follow the current page.
  const [expandedChoice, setExpandedChoice] = useState<Record<number, boolean>>({})
  const [refreshKey, setRefreshKey] = useState(0)

  useEffect(() => {
    const onChange = () => setRefreshKey((key) => key + 1)
    window.addEventListener(NAVIGATION_DATA_CHANGED, onChange)
    return () => window.removeEventListener(NAVIGATION_DATA_CHANGED, onChange)
  }, [])

  useEffect(() => {
    let cancelled = false
    seriesApi
      .getAll()
      .then(({ data }) => {
        if (!cancelled) {
          setSeries(data)
          setSeriesError(false)
        }
      })
      .catch(() => {
        if (!cancelled) setSeriesError(true)
      })
    return () => {
      cancelled = true
    }
  }, [refreshKey])

  const isExpanded = (seriesId: number) => expandedChoice[seriesId] ?? seriesId === activeSeriesId
  const expandedKey = (series ?? [])
    .map((s) => s.seriesId)
    .filter(isExpanded)
    .join(',')

  // Load the books of every expanded series, and reload them when series or books change.
  useEffect(() => {
    if (!expandedKey) return
    let cancelled = false
    const ids = expandedKey.split(',').map(Number)
    Promise.all(
      ids.map((id) =>
        bookApi
          .getBySeriesId(id)
          .then(({ data }) => [id, data] as const)
          .catch(() => [id, [] as Book[]] as const),
      ),
    ).then((entries) => {
      if (cancelled) return
      setBooksBySeries((prev) => {
        const next = { ...prev }
        for (const [id, books] of entries) next[id] = books
        return next
      })
    })
    return () => {
      cancelled = true
    }
  }, [expandedKey, refreshKey])

  const toggleSeries = (seriesId: number) =>
    setExpandedChoice((prev) => ({ ...prev, [seriesId]: !isExpanded(seriesId) }))

  return (
    <aside
      aria-label="Main navigation"
      className={cn(
        'sticky top-0 self-start h-screen shrink-0 border-r bg-card flex flex-col overflow-hidden',
        'transition-[width] duration-200 ease-in-out motion-reduce:transition-none',
        collapsed ? 'w-14' : 'w-64',
      )}
    >
      {/* Same height as the page headers so the bottom borders line up. */}
      <div
        className={cn(
          'h-[73px] shrink-0 border-b flex items-center gap-2',
          collapsed ? 'justify-center' : 'justify-between px-3',
        )}
      >
        {!collapsed && (
          <NavLink to="/" className="flex min-w-0 items-center gap-2 rounded-md px-1 font-semibold tracking-tight">
            <BookOpen className="h-5 w-5 shrink-0 text-primary" aria-hidden="true" />
            <span className="truncate">Story Helper</span>
          </NavLink>
        )}
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="h-8 w-8 shrink-0 text-muted-foreground"
          onClick={onToggle}
          aria-expanded={!collapsed}
          aria-controls="app-sidebar-nav"
          aria-label={collapsed ? 'Expand navigation' : 'Collapse navigation'}
          title={`${collapsed ? 'Expand' : 'Collapse'} navigation (Ctrl+B)`}
        >
          {collapsed ? <PanelLeftOpen aria-hidden="true" /> : <PanelLeftClose aria-hidden="true" />}
        </Button>
      </div>

      <nav id="app-sidebar-nav" className="flex-1 overflow-y-auto overflow-x-hidden px-2 py-3">
        <ul className="space-y-1">
          {SECTIONS.map(({ to, label, icon: Icon, end }) => (
            <li key={to}>
              <NavLink
                to={to}
                end={end}
                title={collapsed ? label : undefined}
                aria-label={collapsed ? label : undefined}
                className={({ isActive }) =>
                  cn(
                    itemBase,
                    'h-9 gap-3 font-medium',
                    collapsed ? 'justify-center' : 'px-2.5',
                    isActive ? 'bg-accent text-accent-foreground' : 'text-muted-foreground',
                  )
                }
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                {!collapsed && <span className="truncate">{label}</span>}
              </NavLink>
            </li>
          ))}
        </ul>

        {!collapsed && (
          <section className="mt-6" aria-labelledby="app-sidebar-series-heading">
            <h2
              id="app-sidebar-series-heading"
              className="px-2.5 pb-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground"
            >
              Your series
            </h2>
            {seriesError ? (
              <p className="px-2.5 py-1 text-xs text-muted-foreground">Couldn't load series.</p>
            ) : series === undefined ? (
              <p className="px-2.5 py-1 text-xs text-muted-foreground">Loading…</p>
            ) : series.length === 0 ? (
              <p className="px-2.5 py-1 text-xs text-muted-foreground">No series yet.</p>
            ) : (
              <ul className="space-y-0.5">
                {series.map((s) => {
                  const expanded = isExpanded(s.seriesId)
                  const books = booksBySeries[s.seriesId]
                  const isCurrent = s.seriesId === activeSeriesId
                  return (
                    <li key={s.seriesId}>
                      <div className="flex items-center">
                        <button
                          type="button"
                          onClick={() => toggleSeries(s.seriesId)}
                          aria-expanded={expanded}
                          aria-label={`${expanded ? 'Hide' : 'Show'} books in ${s.title}`}
                          className={cn(itemBase, 'h-7 w-7 shrink-0 justify-center text-muted-foreground')}
                        >
                          <ChevronRight
                            className={cn('h-4 w-4 transition-transform motion-reduce:transition-none', expanded && 'rotate-90')}
                            aria-hidden="true"
                          />
                        </button>
                        <NavLink
                          to={`/series/${s.seriesId}`}
                          title={s.title}
                          className={({ isActive }) =>
                            cn(
                              itemBase,
                              'min-w-0 flex-1 px-2 py-1.5',
                              isActive ? 'bg-accent text-accent-foreground font-medium' : '',
                              !isActive && (isCurrent ? 'text-foreground font-medium' : 'text-muted-foreground'),
                            )
                          }
                        >
                          <span className="truncate">{s.title}</span>
                        </NavLink>
                      </div>
                      {expanded && (
                        <ul className="ml-[13px] mt-0.5 space-y-0.5 border-l pl-2">
                          {books === undefined ? (
                            <li className="px-2 py-1 text-xs text-muted-foreground">Loading…</li>
                          ) : books.length === 0 ? (
                            <li className="px-2 py-1 text-xs text-muted-foreground">No books yet.</li>
                          ) : (
                            books.map((book) => (
                              <li key={book.id}>
                                <NavLink
                                  to={`/book/${book.id}`}
                                  title={book.title}
                                  className={({ isActive }) =>
                                    cn(
                                      itemBase,
                                      'gap-1.5 px-2 py-1',
                                      isActive ? 'bg-accent text-accent-foreground font-medium' : 'text-muted-foreground',
                                    )
                                  }
                                >
                                  <span className="w-5 shrink-0 text-right text-xs tabular-nums opacity-70">
                                    {book.orderNumber}.
                                  </span>
                                  <span className="truncate">{book.title}</span>
                                </NavLink>
                              </li>
                            ))
                          )}
                        </ul>
                      )}
                    </li>
                  )
                })}
              </ul>
            )}
          </section>
        )}
      </nav>
    </aside>
  )
}
