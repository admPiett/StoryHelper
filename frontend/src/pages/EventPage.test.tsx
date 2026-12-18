import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { EventPage } from '@/pages/EventPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  eventApi: { getAll: vi.fn(), getById: vi.fn(), create: vi.fn() },
  bookApi: { getById: vi.fn(), getBySeriesId: vi.fn() },
  chapterApi: { getById: vi.fn() },
  seriesApi: { getById: vi.fn(), getAll: vi.fn() },
  characterApi: { getById: vi.fn() },
  locationApi: { getById: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
  linkApi: { getAll: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn(), getReferences: vi.fn() },
  elementApi: { listAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const listItem = (id: number, name: string, startDay: number) => ({
  id,
  name,
  type: 'Battle',
  startDay,
  timelineSeriesId: 1,
  seriesIds: [1],
  bookIds: [2],
  chapterIds: [],
  characterIds: [],
  locationIds: [],
  createdAt: '',
  updatedAt: '',
})

describe('EventPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.seriesApi.getAll.mockResolvedValue({ data: [{ seriesId: 1, title: 'The Lord of the Rings', bookCount: 1 }] })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
    apiMock.linkApi.getAll.mockResolvedValue({ data: [] })
    apiMock.linkApi.getReferences.mockResolvedValue({ data: [] })
    apiMock.elementApi.listAll.mockResolvedValue([])
    apiMock.bookApi.getById.mockResolvedValue({ data: { id: 2, seriesId: 1, title: 'The Two Towers', orderNumber: 2 } })
    apiMock.eventApi.getAll.mockResolvedValue({
      data: {
        content: [listItem(10, 'Battle of the Hornburg', 3), listItem(11, 'Ents march', 2)],
        hasNext: false,
      },
    })
    apiMock.eventApi.getById.mockImplementation(async (id: number) => ({
      data: {
        ...listItem(id, id === 10 ? 'Battle of the Hornburg' : 'Ents march', 3),
        associatedSeries: [{ id: 1, title: 'The Lord of the Rings' }],
        associatedBooks: [{ id: 2, title: 'The Two Towers', parentId: 1 }],
        associatedChapters: [],
        relationships: [],
      },
    }))
  })

  it('lists the events in the scope from the URL and shows the first one', async () => {
    render(
      <MemoryRouter initialEntries={['/events?bookId=2']}>
        <Routes>
          <Route path="/events" element={<EventPage />} />
        </Routes>
      </MemoryRouter>,
    )

    expect(await screen.findByText(/Book: The Two Towers/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Show all events' })).toHaveAttribute('href', '/events')
    expect(apiMock.eventApi.getAll).toHaveBeenCalledWith(expect.objectContaining({ bookId: 2, page: 0 }))

    const details = await screen.findByRole('region', { name: 'Battle of the Hornburg details' })
    expect(within(details).getByRole('link', { name: 'The Two Towers' })).toHaveAttribute('href', '/book/2')
  })

  it('opens the event named in the URL', async () => {
    render(
      <MemoryRouter initialEntries={['/events?event=11']}>
        <Routes>
          <Route path="/events" element={<EventPage />} />
        </Routes>
      </MemoryRouter>,
    )

    expect(await screen.findByRole('region', { name: 'Ents march details' })).toBeInTheDocument()
    expect(screen.getByText('All events')).toBeInTheDocument()
  })

  it("links a new event to the character whose events it was made from", async () => {
    const user = userEvent.setup()
    apiMock.characterApi.getById.mockResolvedValue({
      data: { id: 7, seriesId: 1, firstName: 'Théoden', relationships: [] },
    })
    apiMock.eventApi.create.mockResolvedValue({
      data: {
        ...listItem(12, 'Charge', 4),
        associatedSeries: [{ id: 1, title: 'The Lord of the Rings' }],
        associatedBooks: [],
        associatedChapters: [],
        relationships: [],
      },
    })
    apiMock.linkApi.create.mockResolvedValue({ data: [] })
    render(
      <MemoryRouter initialEntries={['/events?characterId=7']}>
        <Routes>
          <Route path="/events" element={<EventPage />} />
        </Routes>
      </MemoryRouter>,
    )

    expect(await screen.findByText(/Character: Théoden/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /New Event/ }))
    await user.type(await screen.findByLabelText('Name'), 'Charge')
    await user.click(screen.getByRole('button', { name: 'Create Event' }))

    await waitFor(() => expect(apiMock.linkApi.create).toHaveBeenCalledWith(12, { otherId: 7 }))
    expect(apiMock.eventApi.create).toHaveBeenCalledWith(expect.objectContaining({ name: 'Charge', seriesIds: [1] }))
  })
})
