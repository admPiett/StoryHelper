import { describe, expect, it } from 'vitest'
import type { StoryCalendar } from '@/lib/api'
import { dateToDay, dayToDate, formatDays } from '@/lib/calendar'

const calendar: StoryCalendar = {
  id: 1,
  seriesId: 1,
  name: 'Elven Reckoning',
  yearSuffix: 'SR',
  months: [
    { name: 'Frost', days: 30 },
    { name: 'Thaw', days: 31 },
    { name: 'Sun', days: 30 },
  ],
  weekdays: ['Moonday', 'Treeday', 'Fireday', 'Starday', 'Restday'],
  dayZero: { year: 100, month: 2, day: 10 },
  dayZeroWeekday: 1,
  daysPerYear: 91,
}

describe('calendar', () => {
  it('reads day numbers as dates across months, years and weeks, both ways', () => {
    expect(dayToDate(calendar, 0)).toEqual({ year: 100, month: 2, day: 10, weekday: 1 })
    expect(dayToDate(calendar, 22)).toEqual({ year: 100, month: 3, day: 1, weekday: 3 })
    expect(dayToDate(calendar, 52)).toEqual({ year: 101, month: 1, day: 1, weekday: 3 })
    expect(dayToDate(calendar, -40)).toEqual({ year: 99, month: 3, day: 30, weekday: 1 })
    for (const day of [-1000, -40, -1, 0, 1, 22, 52, 5000]) {
      const { year, month, day: d } = dayToDate(calendar, day)
      expect(dateToDay(calendar, { year, month, day: d })).toBe(day)
    }
    expect(dateToDay(calendar, { year: 100, month: 1, day: 31 })).toBeNull()
  })

  it('formats days with and without a calendar', () => {
    expect(formatDays(null, null, null)).toBe('No date')
    expect(formatDays(null, 3, 5)).toBe('Days 3–5')
    expect(formatDays(null, -910, null)).toBe('Day −910')
    expect(formatDays(null, null, 4)).toBe('Until day 4')
    expect(formatDays(calendar, 0, null)).toBe('Treeday 10 Thaw 100 SR · Day 0')
    expect(formatDays(calendar, 0, 2)).toBe('10 Thaw – 12 Thaw 100 SR · Days 0–2')
    expect(formatDays(calendar, 50, 52)).toBe('29 Sun 100 SR – 1 Frost 101 SR · Days 50–52')
  })
})
