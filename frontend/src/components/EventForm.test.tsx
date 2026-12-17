import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { EventForm } from '@/components/EventForm'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  characterApi: { getAll: vi.fn() },
  locationApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

describe('EventForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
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

  it('rejects an end date before the start date', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<EventForm onSubmit={onSubmit} onCancel={vi.fn()} />)

    await user.type(screen.getByLabelText('Name'), 'Backwards')
    await user.type(screen.getByLabelText(/Start date/), '3019-03-04')
    await user.type(screen.getByLabelText(/End date/), '3019-03-03')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(screen.getByRole('alert')).toHaveTextContent("End date can't be before the start date")
    expect(onSubmit).not.toHaveBeenCalled()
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
    await user.type(screen.getByLabelText(/Start date/), '3019-03-03')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    expect(onSubmit).toHaveBeenCalledWith({
      name: 'Battle of the Hornburg',
      type: 'Misc',
      startDate: '3019-03-03',
      endDate: undefined,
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
      expect.objectContaining({ startDate: undefined, endDate: undefined, seriesIds: [], bookIds: [], chapterIds: [] }),
    )
  })
})
