import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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

const bagEndUntilParty = {
  linkId: 30,
  id: 9,
  kind: 'LOCATION',
  name: 'Bag End',
  type: 'House',
  role: 'HOME',
  notes: 'Under the Hill',
  sharedSeriesIds: [1],
  period: {
    timelineSeriesId: 1,
    start: { type: 'EVENT', eventId: 7, name: 'Party', edge: 'END', offset: 2, resolvedDay: 6 },
    end: { type: 'DAY', day: 10, resolvedDay: 10 },
    endsBeforeStart: false,
  },
}
const bagEndAgain = { linkId: 31, id: 9, kind: 'LOCATION', name: 'Bag End', type: 'House', role: 'HOME', sharedSeriesIds: [1] }

function renderLinks() {
  render(
    <MemoryRouter>
      <ElementLinks element={bilbo} />
    </MemoryRouter>,
  )
}

describe('ElementLinks', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearCalendarCache()
    apiMock.linkApi.getAll.mockResolvedValue({ data: [bagEndUntilParty] })
    apiMock.elementApi.listAll.mockImplementation(async ({ kind }: { kind: string }) =>
      kind === 'OBJECT'
        ? [
            { id: 20, kind: 'OBJECT', name: 'Sting', type: 'WEAPON', seriesIds: [1] },
            { id: 21, kind: 'OBJECT', name: 'Narsil', type: 'WEAPON', seriesIds: [1] },
          ]
        : [],
    )
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [], hasNext: false } })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
  })

  it('shows a section for each kind it can be linked to, with links and periods read from its own end', async () => {
    renderLinks()

    const headings = screen.getAllByRole('region').map((region) => within(region).getByRole('heading').textContent?.trim())
    expect(headings).toEqual(['Events', 'Locations', 'Objects', 'Organizations'])
    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Bag End' })).toHaveAttribute('href', '/locations?location=9')
    expect(within(locations).getByRole('combobox', { name: 'Role of Bag End' })).toHaveTextContent('Lives at')
    expect(within(locations).getByLabelText('Notes on Bag End')).toHaveValue('Under the Hill')
    expect(within(locations).getByText('From 2 days after the end of “Party” (day 6) until day 10')).toBeInTheDocument()

    // An object and a character are each in one series, so only that series' objects are offered.
    expect(apiMock.elementApi.listAll).toHaveBeenCalledWith({ kind: 'OBJECT', seriesId: 1 })
    expect(apiMock.elementApi.listAll).toHaveBeenCalledWith({ kind: 'LOCATION', seriesId: undefined })
  })

  it('shows each link to the same place as its own row', async () => {
    apiMock.linkApi.getAll.mockResolvedValue({ data: [bagEndUntilParty, bagEndAgain] })
    renderLinks()

    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findAllByRole('link', { name: 'Bag End' })).toHaveLength(2)
    expect(within(locations).getByText('Always')).toBeInTheDocument()
  })

  it('links another element with a role and shows what the server sends back', async () => {
    const user = userEvent.setup()
    apiMock.linkApi.create.mockResolvedValue({
      data: [bagEndUntilParty, { linkId: 40, id: 20, kind: 'OBJECT', name: 'Sting', type: 'WEAPON', role: 'CARRIER', sharedSeriesIds: [1] }],
    })
    renderLinks()

    const objects = screen.getByRole('region', { name: 'Objects' })
    await user.click(within(objects).getByRole('combobox', { name: 'Object to add' }))
    await user.click(await screen.findByRole('option', { name: /^Sting/ }))
    await user.click(within(objects).getByRole('combobox', { name: 'Role of the object to add' }))
    await user.click(await screen.findByRole('option', { name: 'Carries' }))
    await user.click(within(objects).getByRole('button', { name: 'Add' }))

    expect(apiMock.linkApi.create).toHaveBeenCalledWith(5, { otherId: 20, role: 'CARRIER' })
    expect(await within(objects).findByRole('link', { name: 'Sting' })).toHaveAttribute('href', '/objects?object=20')
    expect(within(objects).getByRole('combobox', { name: 'Role of Sting' })).toHaveTextContent('Carries')
  })

  it('sets when a link is true, keeping its role and notes', async () => {
    const user = userEvent.setup()
    apiMock.linkApi.getAll.mockResolvedValue({ data: [bagEndAgain] })
    apiMock.linkApi.update.mockResolvedValue({
      data: [{ ...bagEndAgain, period: { timelineSeriesId: 1, start: { type: 'DAY', day: 3, resolvedDay: 3 }, endsBeforeStart: false } }],
    })
    renderLinks()

    const locations = screen.getByRole('region', { name: 'Locations' })
    await user.click(await within(locations).findByRole('button', { name: 'Set when Bag End is linked' }))
    const editor = within(locations).getByRole('group', { name: 'Period' })
    await user.selectOptions(within(editor).getByLabelText('From'), 'DAY')
    await user.type(within(editor).getByLabelText('From day day number'), '3')
    expect(within(editor).getByText('From day 3')).toBeInTheDocument()
    await user.click(within(editor).getByRole('button', { name: 'Save period' }))

    expect(apiMock.linkApi.update).toHaveBeenCalledWith(5, 31, {
      role: 'HOME',
      notes: undefined,
      period: { timelineSeriesId: 1, start: { type: 'DAY', day: 3 }, end: undefined },
    })
    expect(await within(locations).findByText('From day 3')).toBeInTheDocument()
    expect(within(locations).queryByRole('group', { name: 'Period' })).not.toBeInTheDocument()
  })

  it('follows an event, a number of days before or after its start or end', async () => {
    const user = userEvent.setup()
    apiMock.linkApi.getAll.mockResolvedValue({ data: [bagEndAgain] })
    apiMock.eventApi.getAll.mockResolvedValue({
      data: { content: [{ id: 7, name: 'Party', type: 'Misc', startDay: 3, endDay: 4, timelineSeriesId: 1 }], hasNext: false },
    })
    renderLinks()

    const locations = screen.getByRole('region', { name: 'Locations' })
    await user.click(await within(locations).findByRole('button', { name: 'Set when Bag End is linked' }))
    const editor = within(locations).getByRole('group', { name: 'Period' })
    await user.selectOptions(within(editor).getByLabelText('Until'), 'EVENT')
    await user.selectOptions(await within(editor).findByRole('combobox', { name: 'Until event' }), 'Party · Days 3–4')
    await user.clear(within(editor).getByLabelText('Until: days before or after'))
    await user.type(within(editor).getByLabelText('Until: days before or after'), '2')
    await user.selectOptions(within(editor).getByLabelText('Until: before or after'), 'before')

    expect(within(editor).getByText('Until 2 days before the end of “Party” (day 2)')).toBeInTheDocument()
  })
})
