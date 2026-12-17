import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { EventForm } from '@/components/EventForm'
import { clearCalendarCache } from '@/hooks/useCalendars'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  characterApi: { getAll: vi.fn() },
  locationApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

describe('EventForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearCalendarCache()
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [{ seriesId: 1, title: 'The Lord of the Rings', bookCount: 1, nextStep: 'BOOK_SELECT' }],
    })
    apiMock.characterApi.getAll.mockResolvedValue({
      data: [{ id: 7, seriesId: 1, title: 'King', firstName: 'Théoden', relationships: [] }],
    })
    apiMock.locationApi.getAll.mockResolvedValue({ data: { content: [{ id: 9, name: 'Hornburg', type: 'Building' }] } })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [{ id: 2, seriesId: 1, title: 'The Two Towers', orderNumber: 2 }] })
    apiMock.chapterApi.getByBookId.mockResolvedValue({ data: [{ id: 3, bookId: 2, title: "Helm's Deep", orderNumber: 7 }] })
  })

  it('needs a series before it takes days, and rejects an end before the start', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<EventForm onSubmit={onSubmit} onCancel={vi.fn()} />)

    expect(screen.getByLabelText('Start day number')).toBeDisabled()
    await user.click(await screen.findByLabelText('The Lord of the Rings'))
    await user.type(screen.getByLabelText('Name'), 'Backwards')
    await user.type(screen.getByLabelText('Start day number'), '5')
    await user.type(screen.getByLabelText('End day number'), '3')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(screen.getByRole('alert')).toHaveTextContent("The end can't be before the start")
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it("picks days as dates in the series' calendar", async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    apiMock.calendarApi.getForSeries.mockResolvedValue({
      data: [
        {
          id: 4,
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
        },
      ],
    })
    render(
      <EventForm
        defaultLinks={{ seriesIds: [1], bookIds: [], chapterIds: [], characterIds: [], locationIds: [] }}
        onSubmit={onSubmit}
        onCancel={vi.fn()}
      />,
    )

    await user.type(screen.getByLabelText('Name'), 'Party')
    await user.selectOptions(await screen.findByLabelText('Start month'), 'Solmath')
    await user.selectOptions(screen.getByLabelText('Start day of the month'), '22')
    await user.type(screen.getByLabelText('Start year'), '1418')
    expect(screen.getByText('Sterday · day 51')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ startDay: 51, endDay: undefined, timelineSeriesId: 1 }))
  })

  it('reveals books under a ticked series and chapters under a ticked book, and submits the links', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<EventForm onSubmit={onSubmit} onCancel={vi.fn()} />)

    expect(screen.queryByLabelText('2. The Two Towers')).not.toBeInTheDocument()
    await user.click(await screen.findByLabelText('The Lord of the Rings'))
    await user.click(await screen.findByLabelText('2. The Two Towers'))
    await user.click(await screen.findByLabelText("7. Helm's Deep"))
    await user.click(within(screen.getByRole('group', { name: 'Characters' })).getByLabelText(/King Théoden/))
    await user.click(within(screen.getByRole('group', { name: 'Locations' })).getByLabelText(/Hornburg/))

    await user.type(screen.getByLabelText('Name'), 'Battle of the Hornburg')
    await user.type(screen.getByLabelText('Start day number'), '12')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(onSubmit).toHaveBeenCalledWith({
      name: 'Battle of the Hornburg',
      type: 'Misc',
      startDay: 12,
      endDay: undefined,
      timelineSeriesId: 1,
      description: undefined,
      seriesIds: [1],
      bookIds: [2],
      chapterIds: [3],
      characterIds: [7],
      locationIds: [9],
    })
  })

  it('unticking a series also unticks its books and chapters', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(
      <EventForm
        defaultLinks={{ seriesIds: [1], bookIds: [2], chapterIds: [3], characterIds: [], locationIds: [] }}
        onSubmit={onSubmit}
        onCancel={vi.fn()}
      />,
    )

    await screen.findByLabelText("7. Helm's Deep")
    await user.click(screen.getByLabelText('The Lord of the Rings'))
    expect(screen.queryByLabelText('2. The Two Towers')).not.toBeInTheDocument()

    // No dates: an event can be saved undated and placed by its relationships.
    await user.type(screen.getByLabelText('Name'), 'Solo')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ startDay: undefined, endDay: undefined, seriesIds: [], bookIds: [], chapterIds: [] }),
    )
  })
})
