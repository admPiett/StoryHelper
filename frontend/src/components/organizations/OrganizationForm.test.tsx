import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { OrganizationForm } from '@/components/organizations/OrganizationForm'
import type { OrganizationDetail } from '@/lib/api'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
  mentionApi: { getSuggestions: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const book = (id: number, seriesId: number, title: string, orderNumber = 1) => ({ id, seriesId, title, orderNumber })
const chapter = (id: number, bookId: number, title: string, orderNumber = 1) => ({ id, bookId, title, orderNumber })

const council: OrganizationDetail = {
  id: 7,
  name: 'The White Council',
  type: 'COUNCIL',
  description: null,
  series: [
    { id: 1, title: 'The Lord of the Rings' },
    { id: 2, title: 'The Hobbit' },
  ],
  books: [{ id: 20, title: 'The Hobbit', orderNumber: 1, seriesId: 2, role: 'MENTIONED', important: false, notes: null }],
  chapters: [],
  createdAt: '',
  updatedAt: '',
}

describe('OrganizationForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [
        { seriesId: 1, title: 'The Lord of the Rings', bookCount: 1, nextStep: 'BOOK_DIRECT' },
        { seriesId: 2, title: 'The Hobbit', bookCount: 1, nextStep: 'BOOK_DIRECT' },
      ],
    })
    apiMock.bookApi.getBySeriesId.mockImplementation(async (seriesId: number) => ({
      data: seriesId === 1 ? [book(10, 1, 'The Fellowship of the Ring')] : [book(20, 2, 'The Hobbit')],
    }))
    apiMock.chapterApi.getByBookId.mockImplementation(async (bookId: number) => ({
      data: bookId === 10 ? [chapter(100, 10, 'The Council of Elrond')] : [chapter(200, 20, 'Riddles in the Dark')],
    }))
  })

  // Radix Select and many clicks are slow when the whole suite runs at once.
  it("chooses books and chapters from the series ticked, and a chapter brings its book", { timeout: 15000 }, async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<OrganizationForm defaults={{ seriesIds: [1] }} onSubmit={onSubmit} onCancel={vi.fn()} />)

    const series = await screen.findByRole('group', { name: 'Series' })
    expect(within(series).getByRole('checkbox', { name: 'The Lord of the Rings' })).toBeChecked()
    const chapters = await screen.findByRole('group', { name: 'Chapters' })
    await user.click(within(chapters).getByRole('checkbox', { name: /The Council of Elrond/ }))
    expect(within(screen.getByRole('group', { name: 'Books' })).getByRole('checkbox', { name: /The Fellowship of the Ring/ })).toBeChecked()

    // A second series adds its books, named with their series now there's more than one.
    await user.click(within(series).getByRole('checkbox', { name: 'The Hobbit' }))
    const books = screen.getByRole('group', { name: 'Books' })
    expect(await within(books).findByRole('checkbox', { name: /1\. The Hobbit/ })).not.toBeChecked()

    await user.type(screen.getByLabelText('Name'), 'The White Council')
    await user.click(screen.getByRole('combobox', { name: 'Type' }))
    await user.click(await screen.findByRole('option', { name: 'Council' }))
    await user.click(screen.getByRole('button', { name: 'Create organization' }))

    expect(onSubmit).toHaveBeenCalledWith({
      name: 'The White Council',
      type: 'COUNCIL',
      description: undefined,
      seriesIds: [1, 2],
      bookIds: [10],
      chapterIds: [100],
    })
  })

  it('leaving a series leaves its books, and an organization can be in none', { timeout: 15000 }, async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<OrganizationForm organization={council} onSubmit={onSubmit} onCancel={vi.fn()} />)

    const books = await screen.findByRole('group', { name: 'Books' })
    expect(await within(books).findByRole('checkbox', { name: /1\. The Hobbit/ })).toBeChecked()

    const series = screen.getByRole('group', { name: 'Series' })
    await user.click(within(series).getByRole('checkbox', { name: 'The Hobbit' }))
    await user.click(within(series).getByRole('checkbox', { name: 'The Lord of the Rings' }))
    expect(screen.getAllByText('Tick a series first.')).toHaveLength(2)
    await user.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ type: 'COUNCIL', seriesIds: [], bookIds: [], chapterIds: [] }))
  })

  it('needs a name and a type', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<OrganizationForm onSubmit={onSubmit} onCancel={vi.fn()} />)

    await user.click(screen.getByRole('button', { name: 'Create organization' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Name is required')
    await user.type(screen.getByLabelText('Name'), 'Rangers')
    await user.click(screen.getByRole('button', { name: 'Create organization' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Choose a type')
    expect(onSubmit).not.toHaveBeenCalled()
  })
})
