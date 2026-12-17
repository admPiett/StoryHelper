import { useCallback, useEffect, useSyncExternalStore } from 'react'
import type { StoryCalendar } from '@/lib/api'
import { calendarApi } from '@/lib/api'

/**
 * Series calendars, loaded once and shared by every component that shows dates. A series without a
 * calendar is cached as null; undefined means not loaded yet.
 */
const cache = new Map<number, StoryCalendar | null>()
const loading = new Set<number>()
const listeners = new Set<() => void>()
let version = 0

function changed() {
  version++
  listeners.forEach((listener) => listener())
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

function load(seriesId: number) {
  if (cache.has(seriesId) || loading.has(seriesId)) return
  loading.add(seriesId)
  Promise.resolve()
    .then(() => calendarApi.getForSeries(seriesId))
    .then(({ data }) => cache.set(seriesId, data[0] ?? null))
    // Dates still show as day numbers without the calendar.
    .catch(() => cache.set(seriesId, null))
    .finally(() => {
      loading.delete(seriesId)
      changed()
    })
}

/** After saving or deleting a calendar. */
export function setCachedCalendar(seriesId: number, calendar: StoryCalendar | null) {
  cache.set(seriesId, calendar)
  changed()
}

/** For tests. */
export function clearCalendarCache() {
  cache.clear()
  loading.clear()
  changed()
}

/** Looks up the calendars of the given series, loading any not seen yet. */
export function useCalendars(seriesIds: (number | null | undefined)[]): (seriesId?: number | null) => StoryCalendar | null | undefined {
  const key = [...new Set(seriesIds.filter((id): id is number => typeof id === 'number'))].sort((a, b) => a - b).join(',')
  useSyncExternalStore(subscribe, () => version)
  useEffect(() => {
    if (key) key.split(',').forEach((id) => load(Number(id)))
  }, [key])
  // eslint-disable-next-line react-hooks/exhaustive-deps -- version is read through the cache
  return useCallback((seriesId?: number | null) => (seriesId == null ? null : cache.get(seriesId)), [version])
}

export function useCalendar(seriesId?: number | null): StoryCalendar | null | undefined {
  return useCalendars([seriesId])(seriesId)
}
