import { useId, useState } from 'react'
import { X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import type { StoryCalendar } from '@/lib/api'
import { dateToDay, dayToDate } from '@/lib/calendar'
import { cn } from '@/lib/utils'

type Mode = 'day' | 'date'

interface StoryDayInputProps {
  /** Labels the inputs, e.g. "Start". */
  label: string
  value: number | null
  onChange: (day: number | null) => void
  /** With a calendar, the day can be picked as a date instead of a number. */
  calendar?: StoryCalendar | null
  disabled?: boolean
}

const selectClass =
  'h-9 rounded-md border border-input bg-transparent px-2 text-sm shadow-xs focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50'

/**
 * Picks a day on the series' timeline, as a day number (day 0 is the first chapter that isn't a
 * prelude) or, when the series has a calendar, as a date in it. Either way the value is a day number.
 */
export function StoryDayInput({ label, value, onChange, calendar, disabled }: StoryDayInputProps) {
  // Dates by default once the calendar has loaded, until the writer picks a mode.
  const [mode, setMode] = useState<Mode | null>(null)
  const effectiveMode: Mode = calendar ? (mode ?? 'date') : 'day'
  const id = useId()

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between gap-2">
        <span className="text-sm font-medium" id={`${id}-label`}>
          {label}
        </span>
        {calendar && (
          <div role="group" aria-label={`${label}: enter as`} className="flex rounded-md border p-0.5 text-xs">
            {(['date', 'day'] as const).map((option) => (
              <button
                key={option}
                type="button"
                aria-pressed={effectiveMode === option}
                onClick={() => setMode(option)}
                disabled={disabled}
                className={cn(
                  'rounded px-2 py-0.5',
                  effectiveMode === option ? 'bg-muted font-medium text-foreground' : 'text-muted-foreground',
                )}
              >
                {option === 'date' ? 'Date' : 'Day number'}
              </button>
            ))}
          </div>
        )}
      </div>
      <div className="flex items-center gap-2">
        {effectiveMode === 'date' && calendar ? (
          <DateFields label={label} value={value} onChange={onChange} calendar={calendar} disabled={disabled} />
        ) : (
          <DayNumberField label={label} value={value} onChange={onChange} disabled={disabled} />
        )}
        {value !== null && !disabled && (
          <Button type="button" variant="ghost" size="icon" className="h-8 w-8 shrink-0" onClick={() => onChange(null)} aria-label={`Clear ${label.toLowerCase()}`}>
            <X className="h-4 w-4" aria-hidden="true" />
          </Button>
        )}
      </div>
    </div>
  )
}

function DayNumberField({ label, value, onChange, disabled }: Omit<StoryDayInputProps, 'calendar'>) {
  // Keep what's typed (e.g. "-") until it's a whole number.
  const [text, setText] = useState(value === null ? '' : String(value))
  const [lastValue, setLastValue] = useState(value)
  if (value !== lastValue) {
    setLastValue(value)
    if (value === null || Number(text) !== value) setText(value === null ? '' : String(value))
  }

  return (
    <div className="flex items-center gap-2">
      <span className="text-sm text-muted-foreground" aria-hidden="true">
        Day
      </span>
      {/* Text rather than a number input: browsers report a lone "-" as empty, which would make
          negative days impossible to type. */}
      <Input
        type="text"
        inputMode="numeric"
        className="w-32"
        aria-label={`${label} day number`}
        placeholder="No date"
        value={text}
        disabled={disabled}
        onChange={(event) => {
          const next = event.target.value.replace(/[^\d-]/g, '').replace(/(?!^)-/g, '')
          setText(next)
          if (next === '') onChange(null)
          else if (/^-?\d+$/.test(next)) onChange(Number(next))
        }}
      />
    </div>
  )
}

function DateFields({ label, value, onChange, calendar, disabled }: StoryDayInputProps & { calendar: StoryCalendar }) {
  const current = value === null ? null : dayToDate(calendar, value)
  // Year, month and day are chosen one at a time, so keep a partial date until it's complete.
  const [draft, setDraft] = useState<{ year: string; month: string; day: string }>(() => ({
    year: current ? String(current.year) : '',
    month: current ? String(current.month) : '',
    day: current ? String(current.day) : '',
  }))
  const [lastValue, setLastValue] = useState(value)
  if (value !== lastValue) {
    setLastValue(value)
    setDraft({
      year: current ? String(current.year) : '',
      month: current ? String(current.month) : '',
      day: current ? String(current.day) : '',
    })
  }

  const update = (changes: Partial<typeof draft>) => {
    const next = { ...draft, ...changes }
    const monthDays = calendar.months[Number(next.month) - 1]?.days ?? 0
    if (Number(next.day) > monthDays) next.day = monthDays ? String(monthDays) : ''
    setDraft(next)
    if (/^-?\d+$/.test(next.year.trim()) && next.month && next.day) {
      const day = dateToDay(calendar, { year: Number(next.year), month: Number(next.month), day: Number(next.day) })
      if (day !== null) {
        setLastValue(day)
        onChange(day)
      }
    }
  }

  const monthDays = calendar.months[Number(draft.month) - 1]?.days ?? 0
  return (
    <div className="flex flex-wrap items-center gap-2">
      <select
        aria-label={`${label} day of the month`}
        className={cn(selectClass, 'w-16')}
        value={draft.day}
        disabled={disabled || !draft.month}
        onChange={(event) => update({ day: event.target.value })}
      >
        <option value="">Day</option>
        {Array.from({ length: monthDays }, (_, i) => (
          <option key={i + 1} value={i + 1}>
            {i + 1}
          </option>
        ))}
      </select>
      <select
        aria-label={`${label} month`}
        className={cn(selectClass, 'max-w-40')}
        value={draft.month}
        disabled={disabled}
        onChange={(event) => update({ month: event.target.value, day: draft.day || (event.target.value ? '1' : '') })}
      >
        <option value="">Month</option>
        {calendar.months.map((month, i) => (
          <option key={i} value={i + 1}>
            {month.name}
          </option>
        ))}
      </select>
      <Input
        type="text"
        inputMode="numeric"
        className="w-24"
        aria-label={`${label} year`}
        placeholder="Year"
        value={draft.year}
        disabled={disabled}
        onChange={(event) => update({ year: event.target.value.replace(/[^\d-]/g, '').replace(/(?!^)-/g, '') })}
      />
      {calendar.yearSuffix && <span className="text-sm text-muted-foreground">{calendar.yearSuffix}</span>}
      {current && (
        <span className="text-xs text-muted-foreground">
          {calendar.weekdays[current.weekday]} · day {value}
        </span>
      )}
    </div>
  )
}
