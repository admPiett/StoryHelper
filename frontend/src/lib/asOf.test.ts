import { describe, expect, it } from 'vitest'
import { formatAsOf, parseAsOf } from '@/lib/asOf'

describe('the as-of address', () => {
  it('reads a day, an event or a chapter, and writes them back', () => {
    expect(parseAsOf('day:12')).toEqual({ type: 'DAY', day: 12 })
    expect(parseAsOf('day:-3')).toEqual({ type: 'DAY', day: -3 })
    expect(parseAsOf('event:41')).toEqual({ type: 'EVENT', id: 41 })
    expect(parseAsOf('chapter:30')).toEqual({ type: 'CHAPTER', id: 30 })
    for (const value of ['day:12', 'day:-3', 'event:41', 'chapter:30']) expect(formatAsOf(parseAsOf(value)!)).toBe(value)
  })

  it('treats anything else as all time', () => {
    for (const value of [null, '', 'day:', 'day:1.5', 'week:3', 'event:-2', 'event:0', 'chapter:x']) {
      expect(parseAsOf(value)).toBeNull()
    }
  })
})
