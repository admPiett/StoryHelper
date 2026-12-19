import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { OrganizationPage } from '@/pages/OrganizationPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  organizationApi: { getAll: vi.fn(), getById: vi.fn(), create: vi.fn(), update: vi.fn(), delete: vi.fn() },
  bookApi: { getById: vi.fn(), getBySeriesId: vi.fn() },
  chapterApi: { getById: vi.fn(), getByBookId: vi.fn() },
  seriesApi: { getAll: vi.fn(), getById: vi.fn() },
  linkApi: { getAll: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn(), getReferences: vi.fn() },
  elementApi: { listAll: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
  eventApi: { getAll: vi.fn() },
  mentionApi: { getSuggestions: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const listItem = (id: number, name: string, type: string, seriesIds: number[]) => ({
  id,
  name,
  type,
  description: null,
  seriesIds,
  bookCount: 1,
  chapterCount: 0,
  createdAt: '',
  updatedAt: '',
})

const detail = (id: number) => ({
  ...listItem(id, id === 10 ? 'The White Council' : 'Wandering Guild', id === 10 ? 'COUNCIL' : 'GUILD', []),
  series:
    id === 10
      ? [
          { id: 1, title: 'The Lord of the Rings' },
          { id: 2, title: 'The Hobbit' },
        ]
      : [],
  books: id === 10 ? [{ id: 2, title: 'The Hobbit', orderNumber: 1, seriesId: 2, role: 'MAJOR', important: true, notes: null }] : [],
  chapters: [],
})

function renderPage(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/organizations" element={<OrganizationPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('OrganizationPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [
        { seriesId: 1, title: 'The Lord of the Rings', bookCount: 1, nextStep: 'BOOK_DIRECT' },
        { seriesId: 2, title: 'The Hobbit', bookCount: 1, nextStep: 'BOOK_DIRECT' },
      ],
    })
    apiMock.bookApi.getById.mockResolvedValue({ data: { id: 2, seriesId: 2, title: 'The Hobbit', orderNumber: 1 } })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
    apiMock.organizationApi.getAll.mockResolvedValue({
      data: {
        content: [listItem(10, 'The White Council', 'COUNCIL', [1, 2]), listItem(11, 'Wandering Guild', 'GUILD', [])],
        hasNext: false,
      },
    })
    apiMock.organizationApi.getById.mockImplementation(async (id: number) => ({ data: detail(id) }))
    apiMock.linkApi.getReferences.mockResolvedValue({ data: [] })
    // The council's links, as seen from its own page: the same link reads "Parent of" here.
    apiMock.linkApi.getAll.mockImplementation(async (id: number) => ({
      data:
        id === 10
          ? [
              { linkId: 70, id: 11, kind: 'ORGANIZATION', name: 'Wandering Guild', role: 'PARENT_OF', notes: null, sharedSeriesIds: [] },
              { linkId: 71, id: 5, kind: 'CHARACTER', name: 'Elrond', role: 'MEMBER', notes: null, sharedSeriesIds: [1] },
            ]
          : [],
    }))
    apiMock.elementApi.listAll.mockResolvedValue([])
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [], hasNext: false } })
  })

  it('lists the organizations in the scope from the URL and shows the first one', async () => {
    renderPage('/organizations?bookId=2')

    expect(await screen.findByText(/Book: The Hobbit/)).toBeInTheDocument()
    expect(apiMock.organizationApi.getAll).toHaveBeenCalledWith(expect.objectContaining({ bookId: 2 }))
    expect(await screen.findByText('The Lord of the Rings, The Hobbit')).toBeInTheDocument()
    expect(screen.getByText('No series')).toBeInTheDocument()

    const details = await screen.findByRole('region', { name: 'The White Council details' })
    expect(within(details).getByText('Council')).toBeInTheDocument()
    expect(within(details).getByRole('link', { name: 'The Lord of the Rings' })).toHaveAttribute('href', '/series/1')
    // In more than one series, its books are named with their series.
    expect(within(details).getByText(/The Hobbit · Major · Key/)).toBeInTheDocument()

    // A Links section for every kind, with the roles read from this end.
    const organizations = within(details).getByRole('region', { name: 'Organizations' })
    expect(await within(organizations).findByText(/Parent of/)).toBeInTheDocument()
    const characters = within(details).getByRole('region', { name: 'Characters' })
    expect(await within(characters).findByRole('link', { name: 'Elrond' })).toBeInTheDocument()
  })

  it('creates an organization in the scope it was made from', { timeout: 15000 }, async () => {
    const user = userEvent.setup()
    apiMock.organizationApi.create.mockResolvedValue({ data: { ...detail(10), id: 12, name: 'Rangers' } })
    renderPage('/organizations?bookId=2')
    await screen.findByText(/Book: The Hobbit/)

    await user.click(screen.getByRole('button', { name: /New Organization/ }))
    const dialog = await screen.findByRole('dialog')
    expect(await within(dialog).findByRole('checkbox', { name: 'The Hobbit' })).toBeChecked()
    await user.type(within(dialog).getByLabelText('Name'), 'Rangers')
    await user.click(within(dialog).getByRole('combobox', { name: 'Type' }))
    await user.click(await screen.findByRole('option', { name: 'Army' }))
    await user.click(within(dialog).getByRole('button', { name: 'Create organization' }))

    expect(apiMock.organizationApi.create).toHaveBeenCalledWith(
      expect.objectContaining({ name: 'Rangers', type: 'ARMY', seriesIds: [2], bookIds: [2] }),
    )
  })
})
