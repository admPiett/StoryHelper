import { render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { EventPage } from '@/pages/EventPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  eventApi: { getAll: vi.fn(), getById: vi.fn() },
  bookApi: { getById: vi.fn() },
  chapterApi: { getById: vi.fn() },
  seriesApi: { getById: vi.fn() },
  characterApi: { getById: vi.fn() },
  locationApi: { getById: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const listItem = (id: number, name: string, startDate: string) => ({
  id,
  name,
  type: 'Battle',
  startDate,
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
    apiMock.bookApi.getById.mockResolvedValue({ data: { id: 2, seriesId: 1, title: 'The Two Towers', orderNumber: 2 } })
    apiMock.eventApi.getAll.mockResolvedValue({
      data: {
        content: [listItem(10, 'Battle of the Hornburg', '3019-03-03'), listItem(11, 'Ents march', '3019-03-02')],
        hasNext: false,
      },
    })
    apiMock.eventApi.getById.mockImplementation(async (id: number) => ({
      data: {
        ...listItem(id, id === 10 ? 'Battle of the Hornburg' : 'Ents march', '3019-03-03'),
        associatedSeries: [{ id: 1, title: 'The Lord of the Rings' }],
        associatedBooks: [{ id: 2, title: 'The Two Towers', parentId: 1 }],
        associatedChapters: [],
        characters: [],
        locations: [],
        relationships: [],
        isDeleted: false,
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
})
