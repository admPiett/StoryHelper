import { describe, expect, it } from 'vitest'
import type { Period, StoryCalendar } from '@/lib/api'
import { isCompleteBound, offsetText, periodText, periodToRequest } from '@/lib/periods'

const calendar: StoryCalendar = {
  id: 1,
  seriesId: 1,
  name: 'Shire Reckoning',
  yearSuffix: 'SR',
  months: [
    { name: 'Afteryule', days: 30 },
    { name: 'Solmath', days: 30 },
  ],
  weekdays: ['Sterday', 'Sunday', 'Monday'],
  dayZero: { year: 1418, month: 1, day: 1 },
  dayZeroWeekday: 0,
  daysPerYear: 60,
}

describe('periods', () => {
  it('reads a period as a sentence, with the days its ends fall on', () => {
    expect(periodText(undefined)).toBe('Always')
    expect(periodText({ start: { type: 'DAY', day: -3, resolvedDay: -3 }, endsBeforeStart: false })).toBe('From day −3')
    expect(
      periodText({
        start: { type: 'CHAPTER', chapterId: 4, name: 'Roast Mutton', chapterNumber: 2, edge: 'START', offset: 0, resolvedDay: 10 },
        end: { type: 'EVENT', eventId: 7, name: 'Party', edge: 'END', offset: 1 },
        endsBeforeStart: false,
      }),
    ).toBe('From the start of chapter 2, “Roast Mutton” (day 10) until 1 day after the end of “Party” (no date yet)')
  })

  it('shows days as dates when the series has a calendar', () => {
    expect(periodText({ end: { type: 'DAY', day: 31, resolvedDay: 31 }, endsBeforeStart: false }, calendar)).toBe(
      'Until 2 Solmath 1418 SR (day 31)',
    )
  })

  it('says how far before or after', () => {
    expect(offsetText(0)).toBe('')
    expect(offsetText(1)).toBe('1 day after ')
    expect(offsetText(-3)).toBe('3 days before ')
  })

  it('turns a stored period back into a request, so saving a link keeps it', () => {
    const period: Period = {
      timelineSeriesId: 2,
      start: { type: 'EVENT', eventId: 7, name: 'Party', edge: 'END', offset: 2, resolvedDay: 6 },
      end: { type: 'DAY', day: 10, resolvedDay: 10 },
      endsBeforeStart: false,
    }
    expect(periodToRequest(period)).toEqual({
      timelineSeriesId: 2,
      start: { type: 'EVENT', eventId: 7, edge: 'END', offset: 2 },
      end: { type: 'DAY', day: 10 },
    })
    expect(periodToRequest(null)).toBeUndefined()
  })

  it('knows when a bound is complete enough to send', () => {
    expect(isCompleteBound(undefined)).toBe(true)
    expect(isCompleteBound({ type: 'DAY' })).toBe(false)
    expect(isCompleteBound({ type: 'CHAPTER', chapterId: 3 })).toBe(true)
  })
})
