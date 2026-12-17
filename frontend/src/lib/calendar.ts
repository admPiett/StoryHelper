import type { CalendarDate, CalendarMonth, StoryCalendar } from '@/lib/api'

/**
 * Story dates. Every date is a day number on its series' timeline: day 0 is the first chapter that
 * isn't a prelude, and earlier days are negative. A series' calendar reads day numbers as dates in
 * its own weeks, months and years, which all have the same months.
 */

export interface CalendarDay extends CalendarDate {
  /** Index into the calendar's weekdays. */
  weekday: number
}

function daysPerYear(months: CalendarMonth[]): number {
  return months.reduce((sum, month) => sum + month.days, 0)
}

/** Days since the first day of year 0 (negative before it). */
function dayIndex(months: CalendarMonth[], date: CalendarDate): number {
  let index = date.year * daysPerYear(months)
  for (let m = 0; m < date.month - 1; m++) index += months[m].days
  return index + date.day - 1
}

function fromIndex(months: CalendarMonth[], index: number): CalendarDate {
  const perYear = daysPerYear(months)
  const year = Math.floor(index / perYear)
  let rest = index - year * perYear
  let month = 0
  while (rest >= months[month].days) {
    rest -= months[month].days
    month++
  }
  return { year, month: month + 1, day: rest + 1 }
}

function mod(n: number, m: number): number {
  return ((n % m) + m) % m
}

/** The calendar date a day number falls on. */
export function dayToDate(calendar: StoryCalendar, day: number): CalendarDay {
  const date = fromIndex(calendar.months, dayIndex(calendar.months, calendar.dayZero) + day)
  return { ...date, weekday: mod(calendar.dayZeroWeekday + day, calendar.weekdays.length) }
}

/** The day number of a calendar date, or null if the date isn't in the calendar. */
export function dateToDay(calendar: StoryCalendar, date: CalendarDate): number | null {
  const month = calendar.months[date.month - 1]
  if (!month || !Number.isInteger(date.year) || date.day < 1 || date.day > month.days) return null
  return dayIndex(calendar.months, date) - dayIndex(calendar.months, calendar.dayZero)
}

export function formatYear(calendar: StoryCalendar, year: number): string {
  return calendar.yearSuffix ? `${year} ${calendar.yearSuffix}` : String(year)
}

/** e.g. "Treeday 3 Thaw 100 SR"; without the weekday, "3 Thaw 100 SR". */
export function formatCalendarDate(calendar: StoryCalendar, day: number, withWeekday = true): string {
  const date = dayToDate(calendar, day)
  const text = `${date.day} ${calendar.months[date.month - 1].name} ${formatYear(calendar, date.year)}`
  return withWeekday ? `${calendar.weekdays[date.weekday]} ${text}` : text
}

/** "Day 12", "Day −3". */
export function formatDayNumber(day: number): string {
  return `Day ${day < 0 ? `−${Math.abs(day)}` : day}`
}

/**
 * A start and end day as text. Without a calendar: "Day 3", "Days 3–5", "Until day 5" or "No date".
 * With one, the dates come first: "Treeday 3 Thaw 100 · Day 3", "3 Thaw – 5 Thaw 100 · Days 3–5".
 */
export function formatDays(calendar: StoryCalendar | null | undefined, startDay?: number | null, endDay?: number | null): string {
  const start = startDay ?? null
  const end = endDay ?? null
  if (start === null && end === null) return 'No date'
  const sign = (n: number) => (n < 0 ? `−${Math.abs(n)}` : String(n))

  let relative: string
  if (start === null) relative = `Until day ${sign(end!)}`
  else if (end === null || end === start) relative = formatDayNumber(start)
  else relative = `Days ${sign(start)}–${sign(end)}`
  if (!calendar) return relative

  let absolute: string
  if (start === null) absolute = `Until ${formatCalendarDate(calendar, end!, false)}`
  else if (end === null || end === start) absolute = formatCalendarDate(calendar, start)
  else {
    const from = dayToDate(calendar, start)
    const to = dayToDate(calendar, end)
    absolute =
      from.year === to.year
        ? `${from.day} ${calendar.months[from.month - 1].name} – ${formatCalendarDate(calendar, end, false)}`
        : `${formatCalendarDate(calendar, start, false)} – ${formatCalendarDate(calendar, end, false)}`
  }
  return `${absolute} · ${relative}`
}
