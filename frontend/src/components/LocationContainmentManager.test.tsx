import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { LocationContainmentManager } from '@/components/LocationContainmentManager'
import { clearCalendarCache } from '@/hooks/useCalendars'
import type { Location, LocationDetail } from '@/lib/api'

vi.mock('sonner', () => ({ toast: Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }) }))

const apiMock = vi.hoisted(() => ({
  locationApi: {
    addContained: vi.fn(),
    updateContainment: vi.fn(),
    removeContainment: vi.fn(),
    wouldCreateCycle: vi.fn(),
  },
  eventApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
  seriesApi: { getAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

const bagEndUntilDay10 = {
  id: 9,
  name: 'Bag End',
  type: 'House' as const,
  containmentId: 70,
  sharedSeriesIds: [1],
  period: { timelineSeriesId: 1, end: { type: 'DAY' as const, day: 10, resolvedDay: 10 }, endsBeforeStart: false },
}
const bagEndFromDay20 = {
  ...bagEndUntilDay10,
  containmentId: 71,
  period: { timelineSeriesId: 1, start: { type: 'DAY' as const, day: 20, resolvedDay: 20 }, endsBeforeStart: false },
}
const middleEarth = { id: 1, name: 'Middle-earth', type: 'Landmass' as const, containmentId: 60, sharedSeriesIds: [1] }

const shire: LocationDetail = {
  id: 3,
  name: 'The Shire',
  type: 'Region',
  containedLocations: [bagEndUntilDay10, bagEndFromDay20],
  parentLocations: [middleEarth],
  associatedSeries: [],
  associatedBooks: [],
  createdAt: '',
  updatedAt: '',
}

const bagEndLocation: Location = { id: 9, name: 'Bag End', type: 'House', seriesIds: [1], bookIds: [], createdAt: '', updatedAt: '' }

describe('LocationContainmentManager', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearCalendarCache()
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [], hasNext: false } })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
    apiMock.locationApi.updateContainment.mockResolvedValue({ data: {} })
    apiMock.locationApi.removeContainment.mockResolvedValue({})
  })

  it('lists a location inside another once per containment, each with when it is true', async () => {
    const user = userEvent.setup()
    const onUpdated = vi.fn().mockResolvedValue(undefined)
    render(<LocationContainmentManager location={shire} availableLocations={[bagEndLocation]} onUpdated={onUpdated} />)

    expect(screen.getByText('Until day 10')).toBeInTheDocument()
    expect(screen.getByText('From day 20')).toBeInTheDocument()
    expect(screen.getByText('Always')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Set when The Shire is inside Middle-earth' })).toBeInTheDocument()

    // Each containment's period is changed on its own.
    const change = screen.getAllByRole('button', { name: 'Change when Bag End is inside The Shire' })
    expect(change).toHaveLength(2)
    await user.click(change[1])
    const editor = screen.getByRole('group', { name: 'Period' })
    await user.selectOptions(within(editor).getByLabelText('Until'), 'DAY')
    await user.type(within(editor).getByLabelText('Until day day number'), '30')
    await user.click(within(editor).getByRole('button', { name: 'Save period' }))

    expect(apiMock.locationApi.updateContainment).toHaveBeenCalledWith(71, {
      timelineSeriesId: 1,
      start: { type: 'DAY', day: 20 },
      end: { type: 'DAY', day: 30 },
    })
    expect(onUpdated).toHaveBeenCalledWith(3)
    expect(screen.queryByRole('group', { name: 'Period' })).not.toBeInTheDocument()
  })

  it('removes one containment by its id, leaving the others', async () => {
    const user = userEvent.setup()
    const onUpdated = vi.fn().mockResolvedValue(undefined)
    render(<LocationContainmentManager location={shire} availableLocations={[bagEndLocation]} onUpdated={onUpdated} />)

    await user.click(screen.getAllByRole('button', { name: 'Remove Bag End from inside The Shire' })[0])
    await user.click(await screen.findByRole('button', { name: 'Remove' }))

    expect(apiMock.locationApi.removeContainment).toHaveBeenCalledWith(70)
    expect(onUpdated).toHaveBeenCalledWith(3)
  })

  it('shows containment true on the "as of" day, and hides the rest until asked', async () => {
    const user = userEvent.setup()
    render(
      <LocationContainmentManager
        location={shire}
        availableLocations={[bagEndLocation]}
        onUpdated={vi.fn()}
        asOf={{ seriesId: 1, day: 15 }}
      />,
    )

    expect(screen.getByText('No contained locations then.')).toBeInTheDocument()
    expect(screen.queryByText('Until day 10')).not.toBeInTheDocument()
    expect(screen.getByText('Middle-earth')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Show 2 not true then' }))
    expect(screen.getByText('Until day 10')).toBeInTheDocument()
    expect(screen.getByText('From day 20')).toBeInTheDocument()
  })
})
