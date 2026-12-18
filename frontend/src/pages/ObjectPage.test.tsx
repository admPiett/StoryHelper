import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ObjectPage } from '@/pages/ObjectPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  objectApi: { getAll: vi.fn(), getById: vi.fn(), delete: vi.fn() },
  bookApi: { getById: vi.fn() },
  chapterApi: { getById: vi.fn() },
  seriesApi: { getById: vi.fn() },
  characterApi: { getById: vi.fn() },
  linkApi: { getAll: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn(), getReferences: vi.fn() },
  elementApi: { listAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const listItem = (id: number, name: string, category: string, owners: string[] = []) => ({
  id,
  seriesId: 1,
  name,
  category,
  description: null,
  owners,
  characterCount: owners.length,
  bookCount: 1,
  chapterCount: 0,
  createdAt: '',
  updatedAt: '',
})

const detail = (id: number) => ({
  ...listItem(id, id === 10 ? 'Sting' : 'Shadowfax', id === 10 ? 'WEAPON' : 'ANIMAL'),
  seriesTitle: 'Middle-earth',
  books: [{ id: 2, title: 'The Hobbit', orderNumber: 1, role: 'USED', important: true, notes: null }],
  chapters: [],
})

function renderPage(url: string) {
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/objects" element={<ObjectPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('ObjectPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.bookApi.getById.mockResolvedValue({ data: { id: 2, seriesId: 1, title: 'The Hobbit', orderNumber: 1 } })
    apiMock.objectApi.getAll.mockResolvedValue({
      data: {
        content: [listItem(10, 'Sting', 'WEAPON', ['Bilbo Baggins']), listItem(11, 'Shadowfax', 'ANIMAL')],
        hasNext: false,
      },
    })
    apiMock.objectApi.getById.mockImplementation(async (id: number) => ({ data: detail(id) }))
    // Sting's owner is a link, read from the object's end.
    apiMock.linkApi.getAll.mockImplementation(async (id: number) => ({
      data: id === 10 ? [{ linkId: 50, id: 5, kind: 'CHARACTER', name: 'Bilbo Baggins', role: 'OWNER', notes: 'From the troll hoard', sharedSeriesIds: [1] }] : [],
    }))
    apiMock.linkApi.getReferences.mockResolvedValue({ data: [] })
    apiMock.elementApi.listAll.mockResolvedValue([])
  })

  it('lists the objects in the scope from the URL and shows the first one', async () => {
    renderPage('/objects?bookId=2')

    expect(await screen.findByText(/Book: The Hobbit/)).toBeInTheDocument()
    expect(apiMock.objectApi.getAll).toHaveBeenCalledWith(expect.objectContaining({ bookId: 2 }))
    expect(screen.getByText('Owned by Bilbo Baggins')).toBeInTheDocument()
    expect(screen.getByText('Animal')).toBeInTheDocument()

    const details = await screen.findByRole('region', { name: 'Sting details' })
    expect(await within(details).findByRole('link', { name: 'Bilbo Baggins' })).toHaveAttribute('href', '/characters/5')
    expect(within(details).getByRole('combobox', { name: 'Role of Bilbo Baggins' })).toHaveTextContent('Owner')
    expect(within(details).getByLabelText('Notes on Bilbo Baggins')).toHaveValue('From the troll hoard')
    expect(within(details).getByText(/Used · Key/)).toBeInTheDocument()
  })

  it('filters by category and opens another object', async () => {
    const user = userEvent.setup()
    renderPage('/objects?object=11')

    expect(await screen.findByRole('region', { name: 'Shadowfax details' })).toBeInTheDocument()

    await user.click(screen.getByRole('combobox', { name: 'Filter by category' }))
    await user.click(await screen.findByRole('option', { name: 'Animal' }))
    expect(apiMock.objectApi.getAll).toHaveBeenLastCalledWith(expect.objectContaining({ category: 'ANIMAL' }))
  })
})
