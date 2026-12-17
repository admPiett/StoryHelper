import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CalendarPage } from '@/pages/CalendarPage'

vi.mock('sonner', () => ({ toast: Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }) }))

const apiMock = vi.hoisted(() => ({
  seriesApi: { getById: vi.fn() },
  calendarApi: { getForSeries: vi.fn(), create: vi.fn(), update: vi.fn(), delete: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/series/1/calendar']}>
      <Routes>
        <Route path="/series/:seriesId/calendar" element={<CalendarPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('CalendarPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getById.mockResolvedValue({ data: { seriesId: 1, title: 'The Lord of the Rings', bookCount: 3 } })
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
  })

  it('sets up a calendar from the Earth-style starter, keeping day 0 on its month as months move', async () => {
    const user = userEvent.setup()
    apiMock.calendarApi.create.mockImplementation(async (_seriesId: number, request: Record<string, unknown>) => ({
      data: { id: 9, seriesId: 1, daysPerYear: 365, ...request },
    }))
    renderPage()

    const starter = (await screen.findByRole('heading', { name: 'Earth-style' })).parentElement!
    await user.click(within(starter).getByRole('button', { name: 'Set up a calendar' }))

    await user.clear(screen.getByLabelText('Name'))
    await user.type(screen.getByLabelText('Name'), 'Shire Reckoning')
    await user.type(screen.getByLabelText(/Year label/), 'SR')
    await user.clear(screen.getByLabelText('Name of month 1'))
    await user.type(screen.getByLabelText('Name of month 1'), 'Afteryule')
    await user.selectOptions(screen.getByLabelText('Month'), 'March')
    await user.selectOptions(screen.getByLabelText('Day'), '25')
    await user.clear(screen.getByLabelText('Year'))
    await user.type(screen.getByLabelText('Year'), '3019')
    await user.selectOptions(screen.getByLabelText('Day of the week'), 'Saturday')
    // Moving March up a place: day 0 stays in March.
    await user.click(screen.getByRole('button', { name: 'Move month 3 up' }))
    expect(screen.getByLabelText('Month')).toHaveDisplayValue('March')

    const examples = screen.getByRole('list', { name: 'Examples' })
    expect(within(examples).getByText('Saturday 25 March 3019 SR')).toBeInTheDocument()
    expect(within(examples).getByText('Sunday 26 March 3019 SR')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create calendar' }))
    await waitFor(() => expect(apiMock.calendarApi.create).toHaveBeenCalled())
    const [seriesId, request] = apiMock.calendarApi.create.mock.calls[0]
    expect(seriesId).toBe(1)
    expect(request).toMatchObject({
      name: 'Shire Reckoning',
      yearSuffix: 'SR',
      dayZero: { year: 3019, month: 2, day: 25 },
      dayZeroWeekday: 5,
    })
    expect(request.months.slice(0, 3)).toEqual([
      { name: 'Afteryule', days: 31 },
      { name: 'March', days: 31 },
      { name: 'February', days: 28 },
    ])
    expect(request.weekdays).toHaveLength(7)
    expect(await screen.findByRole('button', { name: 'Save calendar' })).toBeInTheDocument()
  }, 20_000)
})
