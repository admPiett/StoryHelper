import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { ArrowDown, ArrowUp, CalendarDays, ChevronRight, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import type { CalendarMonth, SeriesNavigationInfo, StoryCalendar, StoryCalendarRequest } from '@/lib/api'
import { calendarApi, extractApiError, seriesApi } from '@/lib/api'
import { formatCalendarDate } from '@/lib/calendar'
import { setCachedCalendar } from '@/hooks/useCalendars'

const EARTH_MONTHS: CalendarMonth[] = [
  ['January', 31], ['February', 28], ['March', 31], ['April', 30], ['May', 31], ['June', 30],
  ['July', 31], ['August', 31], ['September', 30], ['October', 31], ['November', 30], ['December', 31],
].map(([name, days]) => ({ name: name as string, days: days as number }))
const EARTH_WEEK = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']

interface Draft {
  name: string
  yearSuffix: string
  months: { name: string; days: string }[]
  weekdays: string[]
  dayZeroYear: string
  dayZeroMonth: number
  dayZeroDay: number
  dayZeroWeekday: number
}

function draftOf(calendar: StoryCalendar): Draft {
  return {
    name: calendar.name,
    yearSuffix: calendar.yearSuffix ?? '',
    months: calendar.months.map((month) => ({ name: month.name, days: String(month.days) })),
    weekdays: [...calendar.weekdays],
    dayZeroYear: String(calendar.dayZero.year),
    dayZeroMonth: calendar.dayZero.month,
    dayZeroDay: calendar.dayZero.day,
    dayZeroWeekday: calendar.dayZeroWeekday,
  }
}

const STARTERS: { label: string; description: string; draft: Draft }[] = [
  {
    label: 'Earth-style',
    description: '12 months from January to December and a 7-day week, to rename as you like. No leap years.',
    draft: {
      name: 'Calendar',
      yearSuffix: '',
      months: EARTH_MONTHS.map((month) => ({ name: month.name, days: String(month.days) })),
      weekdays: [...EARTH_WEEK],
      dayZeroYear: '1',
      dayZeroMonth: 1,
      dayZeroDay: 1,
      dayZeroWeekday: 0,
    },
  },
  {
    label: 'Start from scratch',
    description: 'One month and a one-day week, ready for your own.',
    draft: {
      name: 'Calendar',
      yearSuffix: '',
      months: [{ name: 'First month', days: '30' }],
      weekdays: ['First day'],
      dayZeroYear: '1',
      dayZeroMonth: 1,
      dayZeroDay: 1,
      dayZeroWeekday: 0,
    },
  },
]

/** The series' calendar: its week, its months, how years are written, and the date of day 0. */
export function CalendarPage() {
  const { seriesId } = useParams<{ seriesId: string }>()
  const id = Number(seriesId)
  const [series, setSeries] = useState<SeriesNavigationInfo | null>(null)
  const [calendar, setCalendar] = useState<StoryCalendar | null | undefined>(undefined)
  const [draft, setDraft] = useState<Draft | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    let cancelled = false
    Promise.all([seriesApi.getById(id), calendarApi.getForSeries(id)])
      .then(([seriesResponse, calendars]) => {
        if (cancelled) return
        const existing = calendars.data[0] ?? null
        setSeries(seriesResponse.data)
        setCalendar(existing)
        setDraft(existing ? draftOf(existing) : null)
      })
      .catch((err) => {
        if (!cancelled) {
          setCalendar(null)
          setError(extractApiError(err, "Couldn't load the calendar"))
        }
      })
    return () => {
      cancelled = true
    }
  }, [id])

  const save = async (event: React.FormEvent) => {
    event.preventDefault()
    if (!draft) return
    const request: StoryCalendarRequest = {
      name: draft.name.trim(),
      yearSuffix: draft.yearSuffix.trim() || undefined,
      months: draft.months.map((month) => ({ name: month.name.trim(), days: Number(month.days) })),
      weekdays: draft.weekdays.map((day) => day.trim()),
      dayZero: { year: Number(draft.dayZeroYear), month: draft.dayZeroMonth, day: draft.dayZeroDay },
      dayZeroWeekday: draft.dayZeroWeekday,
    }
    if (!request.name) return setError('Give the calendar a name')
    if (request.months.some((month) => !month.name || !Number.isInteger(month.days) || month.days < 1)) {
      return setError('Every month needs a name and at least one day')
    }
    if (request.weekdays.some((day) => !day)) return setError('Every day of the week needs a name')
    if (!Number.isInteger(request.dayZero.year)) return setError('Day 0 needs a year')

    setSaving(true)
    setError(null)
    try {
      const { data } = calendar ? await calendarApi.update(calendar.id, request) : await calendarApi.create(id, request)
      setCalendar(data)
      setDraft(draftOf(data))
      setCachedCalendar(id, data)
      toast.success(calendar ? 'Calendar saved' : 'Calendar created')
    } catch (err) {
      setError(extractApiError(err, "Couldn't save the calendar"))
    } finally {
      setSaving(false)
    }
  }

  const remove = async () => {
    if (!calendar) return
    try {
      await calendarApi.delete(calendar.id)
      setCalendar(null)
      setDraft(null)
      setCachedCalendar(id, null)
      toast.success('Calendar deleted. Dates show as day numbers again.')
    } catch (err) {
      toast.error(extractApiError(err, "Couldn't delete the calendar"))
    }
  }

  if (calendar === undefined) {
    return <div className="mx-auto max-w-4xl px-4 py-6"><div className="h-40 animate-pulse rounded-lg bg-muted" aria-busy="true" /></div>
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-6">
      <div>
        {series && (
          <nav aria-label="Breadcrumb" className="flex items-center gap-1 text-sm text-muted-foreground">
            <Link to={`/series/${series.seriesId}`} className="hover:text-foreground hover:underline">
              {series.title}
            </Link>
            <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
            <span aria-current="page">Calendar</span>
          </nav>
        )}
        <h1 className="mt-1 flex items-center gap-2 text-2xl font-bold tracking-tight">
          <CalendarDays className="h-6 w-6" aria-hidden="true" /> {calendar ? calendar.name : 'Calendar'}
        </h1>
        <p className="mt-1 max-w-2xl text-sm text-muted-foreground">
          Every date in this series is a day number: day 0 is the first chapter that isn't a prelude, and earlier days
          are negative. A calendar shows those days as dates in your world's own weeks, months and years.
        </p>
      </div>

      {!draft ? (
        <div className="grid gap-4 sm:grid-cols-2">
          {STARTERS.map((starter) => (
            <Card key={starter.label} className="flex flex-col p-5">
              <h2 className="font-semibold">{starter.label}</h2>
              <p className="mt-1 flex-1 text-sm text-muted-foreground">{starter.description}</p>
              <Button className="mt-4 self-start" onClick={() => setDraft(structuredClone(starter.draft))}>
                <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> Set up a calendar
              </Button>
            </Card>
          ))}
        </div>
      ) : (
        <CalendarForm
          draft={draft}
          onChange={setDraft}
          onSubmit={save}
          saving={saving}
          error={error}
          isNew={!calendar}
          onCancelNew={() => {
            setDraft(null)
            setError(null)
          }}
          onDelete={() => setDeleting(true)}
        />
      )}

      <AlertDialog open={deleting} onOpenChange={setDeleting}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete the calendar?</AlertDialogTitle>
            <AlertDialogDescription>
              Chapters and events keep their days, which show as day numbers until you set up a calendar again.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction onClick={remove} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Delete calendar
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function CalendarForm({
  draft,
  onChange,
  onSubmit,
  saving,
  error,
  isNew,
  onCancelNew,
  onDelete,
}: {
  draft: Draft
  onChange: (draft: Draft) => void
  onSubmit: (event: React.FormEvent) => void
  saving: boolean
  error: string | null
  isNew: boolean
  onCancelNew: () => void
  onDelete: () => void
}) {
  const set = (changes: Partial<Draft>) => onChange({ ...draft, ...changes })
  const daysPerYear = draft.months.reduce((sum, month) => sum + (Number(month.days) || 0), 0)
  const dayZeroMonth = draft.months[draft.dayZeroMonth - 1]
  const preview = previewCalendar(draft)

  return (
    <form onSubmit={onSubmit} className="space-y-6" noValidate>
      <Card className="grid gap-4 p-5 sm:grid-cols-[1fr_12rem]">
        <div className="space-y-1">
          <Label htmlFor="calendar-name">Name</Label>
          <Input id="calendar-name" value={draft.name} maxLength={100} onChange={(e) => set({ name: e.target.value })} placeholder="e.g. Shire Reckoning" />
        </div>
        <div className="space-y-1">
          <Label htmlFor="calendar-suffix">
            Year label <span className="font-normal text-muted-foreground">(optional)</span>
          </Label>
          <Input id="calendar-suffix" value={draft.yearSuffix} maxLength={20} onChange={(e) => set({ yearSuffix: e.target.value })} placeholder="e.g. TA, SR" />
        </div>
      </Card>

      <Card className="p-5">
        <div className="mb-3 flex items-baseline justify-between gap-2">
          <h2 className="font-semibold">Week</h2>
          <span className="text-sm text-muted-foreground">
            {draft.weekdays.length} {draft.weekdays.length === 1 ? 'day' : 'days'}
          </span>
        </div>
        <EditableList
          items={draft.weekdays}
          noun="day of the week"
          onChange={(weekdays, newIndexOf) =>
            set({ weekdays, dayZeroWeekday: Math.min(newIndexOf(draft.dayZeroWeekday) ?? 0, weekdays.length - 1) })
          }
          newItem={() => `Day ${draft.weekdays.length + 1}`}
          renderFields={(name, update, index) => (
            <Input aria-label={`Name of day ${index + 1} of the week`} value={name} maxLength={50} onChange={(e) => update(e.target.value)} />
          )}
        />
      </Card>

      <Card className="p-5">
        <div className="mb-3 flex items-baseline justify-between gap-2">
          <h2 className="font-semibold">Months</h2>
          <span className="text-sm text-muted-foreground">{daysPerYear} days a year</span>
        </div>
        <EditableList
          items={draft.months}
          noun="month"
          onChange={(months, newIndexOf) => {
            // Day 0 stays in the same month as it moves; if that month goes, it moves to the first.
            const kept = newIndexOf(draft.dayZeroMonth - 1)
            const dayZeroMonth = kept === null ? 1 : Math.min(kept + 1, months.length)
            const maxDay = Number(months[dayZeroMonth - 1]?.days) || 1
            set({ months, dayZeroMonth, dayZeroDay: kept === null ? 1 : Math.min(draft.dayZeroDay, maxDay) })
          }}
          newItem={() => ({ name: `Month ${draft.months.length + 1}`, days: '30' })}
          renderFields={(month, update, index) => (
            <div className="flex flex-1 items-center gap-2">
              <Input aria-label={`Name of month ${index + 1}`} value={month.name} maxLength={50} onChange={(e) => update({ ...month, name: e.target.value })} />
              <Input
                aria-label={`Days in month ${index + 1}`}
                type="number"
                min={1}
                max={1000}
                className="w-24"
                value={month.days}
                onChange={(e) => update({ ...month, days: e.target.value })}
              />
              <span className="text-sm text-muted-foreground">days</span>
            </div>
          )}
        />
      </Card>

      <Card className="p-5">
        <h2 className="font-semibold">Day 0</h2>
        <p className="mb-3 text-sm text-muted-foreground">
          The date of the first chapter that isn't a prelude. Every other day is counted from it.
        </p>
        <div className="flex flex-wrap items-end gap-3">
          <div className="space-y-1">
            <Label htmlFor="day-zero-weekday">Day of the week</Label>
            <select
              id="day-zero-weekday"
              className="h-9 rounded-md border border-input bg-transparent px-2 text-sm"
              value={draft.dayZeroWeekday}
              onChange={(e) => set({ dayZeroWeekday: Number(e.target.value) })}
            >
              {draft.weekdays.map((day, i) => (
                <option key={i} value={i}>
                  {day || `Day ${i + 1}`}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1">
            <Label htmlFor="day-zero-day">Day</Label>
            <select
              id="day-zero-day"
              className="h-9 rounded-md border border-input bg-transparent px-2 text-sm"
              value={draft.dayZeroDay}
              onChange={(e) => set({ dayZeroDay: Number(e.target.value) })}
            >
              {Array.from({ length: Math.max(Number(dayZeroMonth?.days) || 1, 1) }, (_, i) => (
                <option key={i + 1} value={i + 1}>
                  {i + 1}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1">
            <Label htmlFor="day-zero-month">Month</Label>
            <select
              id="day-zero-month"
              className="h-9 rounded-md border border-input bg-transparent px-2 text-sm"
              value={draft.dayZeroMonth}
              onChange={(e) => {
                const month = Number(e.target.value)
                set({ dayZeroMonth: month, dayZeroDay: Math.min(draft.dayZeroDay, Number(draft.months[month - 1]?.days) || 1) })
              }}
            >
              {draft.months.map((month, i) => (
                <option key={i} value={i + 1}>
                  {month.name || `Month ${i + 1}`}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1">
            <Label htmlFor="day-zero-year">Year</Label>
            <Input
              id="day-zero-year"
              type="text"
              inputMode="numeric"
              className="w-28"
              value={draft.dayZeroYear}
              onChange={(e) => set({ dayZeroYear: e.target.value.replace(/[^\d-]/g, '').replace(/(?!^)-/g, '') })}
            />
          </div>
        </div>
        {preview && (
          <ul className="mt-4 space-y-1 text-sm text-muted-foreground" aria-label="Examples">
            {[-1, 0, 1, preview.daysPerYear].map((day) => (
              <li key={day}>
                Day {day < 0 ? `−${-day}` : day}: <span className="text-foreground">{formatCalendarDate(preview, day)}</span>
              </li>
            ))}
          </ul>
        )}
      </Card>

      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex gap-2">
          <Button type="submit" disabled={saving}>
            {saving ? 'Saving…' : isNew ? 'Create calendar' : 'Save calendar'}
          </Button>
          {isNew && (
            <Button type="button" variant="outline" onClick={onCancelNew}>
              Cancel
            </Button>
          )}
        </div>
        {!isNew && (
          <Button type="button" variant="ghost" className="text-destructive hover:text-destructive" onClick={onDelete}>
            <Trash2 className="mr-1 h-4 w-4" aria-hidden="true" /> Delete calendar
          </Button>
        )}
      </div>
    </form>
  )
}

/** The draft as a calendar, for the examples, if it's complete enough to read dates with. */
function previewCalendar(draft: Draft): StoryCalendar | null {
  const months = draft.months.map((month) => ({ name: month.name || '?', days: Number(month.days) }))
  const year = Number(draft.dayZeroYear)
  if (!months.length || months.some((month) => !Number.isInteger(month.days) || month.days < 1)) return null
  if (!draft.weekdays.length || draft.dayZeroYear.trim() === '' || !Number.isInteger(year)) return null
  return {
    id: 0,
    seriesId: 0,
    name: draft.name,
    yearSuffix: draft.yearSuffix.trim() || null,
    months,
    weekdays: draft.weekdays.map((day, i) => day || `Day ${i + 1}`),
    dayZero: { year, month: draft.dayZeroMonth, day: draft.dayZeroDay },
    dayZeroWeekday: draft.dayZeroWeekday,
    daysPerYear: months.reduce((sum, month) => sum + month.days, 0),
  }
}

/**
 * A list of rows that can be added, removed and moved up or down. onChange also gets where each old
 * row ended up (null if it was removed), so references to a row can follow it.
 */
function EditableList<T>({
  items,
  noun,
  onChange,
  newItem,
  renderFields,
}: {
  items: T[]
  noun: string
  onChange: (items: T[], newIndexOf: (oldIndex: number) => number | null) => void
  newItem: () => T
  renderFields: (item: T, update: (item: T) => void, index: number) => React.ReactNode
}) {
  const move = (from: number, to: number) => {
    const next = [...items]
    const [item] = next.splice(from, 1)
    next.splice(to, 0, item)
    // Swapping neighbours: the two rows trade places.
    onChange(next, (old) => (old === from ? to : old === to ? from : old))
  }
  return (
    <div className="space-y-2">
      <ol className="space-y-2">
        {items.map((item, index) => (
          <li key={index} className="flex items-center gap-2">
            <span className="w-6 text-right text-sm tabular-nums text-muted-foreground">{index + 1}</span>
            <div className="flex flex-1 items-center">
              {renderFields(item, (updated) => onChange(items.map((existing, i) => (i === index ? updated : existing)), (old) => old), index)}
            </div>
            <Button type="button" size="icon" variant="ghost" className="h-8 w-8" disabled={index === 0} onClick={() => move(index, index - 1)} aria-label={`Move ${noun} ${index + 1} up`}>
              <ArrowUp className="h-4 w-4" aria-hidden="true" />
            </Button>
            <Button type="button" size="icon" variant="ghost" className="h-8 w-8" disabled={index === items.length - 1} onClick={() => move(index, index + 1)} aria-label={`Move ${noun} ${index + 1} down`}>
              <ArrowDown className="h-4 w-4" aria-hidden="true" />
            </Button>
            <Button
              type="button"
              size="icon"
              variant="ghost"
              className="h-8 w-8 text-muted-foreground hover:text-destructive"
              disabled={items.length === 1}
              onClick={() => onChange(items.filter((_, i) => i !== index), (old) => (old === index ? null : old > index ? old - 1 : old))}
              aria-label={`Remove ${noun} ${index + 1}`}
            >
              <Trash2 className="h-4 w-4" aria-hidden="true" />
            </Button>
          </li>
        ))}
      </ol>
      <Button type="button" size="sm" variant="outline" onClick={() => onChange([...items, newItem()], (old) => old)}>
        <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> Add {noun}
      </Button>
    </div>
  )
}
