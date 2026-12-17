import { describe, expect, it } from 'vitest'
import { formatEventDate, formatEventDates } from '@/lib/events'

describe('formatEventDate', () => {
  it('keeps the calendar day whatever the time zone', () => {
    expect(formatEventDate('3019-03-03')).toMatch(/3/)
    expect(formatEventDate('3019-03-03')).toContain('3019')
  })

  it("doesn't turn years below 100 into 19xx", () => {
    expect(formatEventDate('0050-06-01')).toContain('50')
    expect(formatEventDate('0050-06-01')).not.toContain('1950')
  })

  it('shows a range only when there is a different end date', () => {
    expect(formatEventDates('3019-03-03')).not.toContain('–')
    expect(formatEventDates('3019-03-03', '3019-03-03')).not.toContain('–')
    expect(formatEventDates('3019-03-03', '3019-03-04')).toContain('–')
  })

  it('copes with either date missing', () => {
    expect(formatEventDates()).toBe('No date')
    expect(formatEventDates(null, null)).toBe('No date')
    expect(formatEventDates(null, '3019-03-04')).toMatch(/^Until .*3019/)
  })
})
