import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AsOfSection } from '@/components/elements/AsOfSection'
import { ElementLinks } from '@/components/elements/ElementLinks'
import { clearCalendarCache } from '@/hooks/useCalendars'

vi.mock('sonner', () => ({ toast: Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }) }))

const apiMock = vi.hoisted(() => ({
  linkApi: { getAll: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn() },
  elementApi: { listAll: vi.fn() },
  eventApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
  seriesApi: { getAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const bilbo = { id: 5, kind: 'CHARACTER' as const, name: 'Bilbo Baggins', seriesIds: [1] }

function home(linkId: number, name: string, period?: object) {
  return { linkId, id: linkId + 100, kind: 'LOCATION', name, type: 'House', role: 'HOME', sharedSeriesIds: [1], period }
}

const links = [
  home(1, 'Bag End', { timelineSeriesId: 1, start: { type: 'DAY', day: 1, resolvedDay: 1 }, end: { type: 'DAY', day: 5, resolvedDay: 5 }, endsBeforeStart: false }),
  home(2, 'Rivendell', { timelineSeriesId: 1, start: { type: 'DAY', day: 8, resolvedDay: 8 }, endsBeforeStart: false }),
  home(3, 'Crickhollow', { timelineSeriesId: 1, start: { type: 'EVENT', eventId: 9, name: 'Council', edge: 'START', offset: 0 }, endsBeforeStart: false }),
  home(4, 'Bree'),
]

function Address() {
  return <output aria-label="Address">{useLocation().search}</output>
}

function renderPage(entry: string) {
  render(
    <MemoryRouter initialEntries={[entry]}>
      <AsOfSection seriesIds={[1]}>{(point) => <ElementLinks element={bilbo} asOf={point} />}</AsOfSection>
      <Address />
    </MemoryRouter>,
  )
}

describe('As of on an element page', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearCalendarCache()
    apiMock.linkApi.getAll.mockResolvedValue({ data: links })
    apiMock.elementApi.listAll.mockResolvedValue([])
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({
      data: { content: [{ id: 7, name: 'Party', type: 'Misc', startDay: 3, endDay: 4, timelineSeriesId: 1 }], hasNext: false },
    })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
  })

  it('shows what is true on the day in the address, what it cannot tell, and hides the rest until asked', async () => {
    const user = userEvent.setup()
    renderPage('/characters/5?location=1&asOf=day:10')

    expect(screen.getByRole('combobox', { name: 'As of' })).toHaveValue('DAY')
    expect(screen.getByLabelText('As of day day number')).toHaveValue('10')
    expect(screen.getByText('As of day 10')).toBeInTheDocument()

    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Rivendell' })).toBeInTheDocument()
    expect(within(locations).getByRole('link', { name: 'Bree' })).toBeInTheDocument()
    expect(within(locations).getByText("Can't tell")).toBeInTheDocument()
    expect(within(locations).getByRole('link', { name: 'Crickhollow' })).toBeInTheDocument()
    expect(within(locations).queryByRole('link', { name: 'Bag End' })).not.toBeInTheDocument()

    await user.click(within(locations).getByRole('button', { name: 'Show 1 not true then' }))
    expect(within(locations).getByRole('link', { name: 'Bag End' })).toBeInTheDocument()
    expect(within(locations).getByRole('button', { name: 'Hide the 1 not true then' })).toHaveAttribute('aria-expanded', 'true')
  })

  it('looks at the start of an event, keeps the choice in the address, and goes back to all time', async () => {
    const user = userEvent.setup()
    renderPage('/characters/5?location=1')

    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Bag End' })).toBeInTheDocument()
    expect(within(locations).getAllByRole('link')).toHaveLength(4)

    await user.selectOptions(screen.getByRole('combobox', { name: 'As of' }), 'EVENT')
    await user.selectOptions(await screen.findByRole('combobox', { name: 'As of event' }), 'Party · Days 3–4')

    expect(await screen.findByText('As of the start of “Party” (day 3)')).toBeInTheDocument()
    expect(screen.getByLabelText('Address')).toHaveTextContent('?location=1&asOf=event%3A7')
    expect(within(locations).getByRole('link', { name: 'Bag End' })).toBeInTheDocument()
    expect(within(locations).queryByRole('link', { name: 'Rivendell' })).not.toBeInTheDocument()

    await user.selectOptions(screen.getByRole('combobox', { name: 'As of' }), 'ALL')
    expect(screen.getByLabelText('Address')).toHaveTextContent('?location=1')
    expect(screen.getByLabelText('Address')).not.toHaveTextContent('asOf')
    expect(within(locations).getAllByRole('link')).toHaveLength(4)
  })

  it('shows everything, and says why, when the event has no date yet', async () => {
    apiMock.eventApi.getAll.mockResolvedValue({
      data: { content: [{ id: 9, name: 'Council', type: 'Misc', timelineSeriesId: null }], hasNext: false },
    })
    renderPage('/characters/5?asOf=event:9')

    expect(await screen.findByText('“Council” has no date yet, so everything is shown.')).toBeInTheDocument()
    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Bag End' })).toBeInTheDocument()
    expect(within(locations).getAllByRole('link')).toHaveLength(4)
    expect(within(locations).queryByText("Can't tell")).not.toBeInTheDocument()
  })
})
