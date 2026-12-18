import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ObjectForm } from '@/components/objects/ObjectForm'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

describe('ObjectForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getAll.mockResolvedValue({ data: [{ seriesId: 1, title: 'Middle-earth', bookCount: 1 }] })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [{ id: 2, seriesId: 1, title: 'The Hobbit', orderNumber: 1 }] })
    apiMock.chapterApi.getByBookId.mockResolvedValue({
      data: [{ id: 3, bookId: 2, title: 'Flies and Spiders', orderNumber: 8 }],
    })
  })

  it('needs a name and a category', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<ObjectForm defaults={{ seriesId: 1 }} onSubmit={onSubmit} onCancel={vi.fn()} />)

    await user.type(screen.getByLabelText('Name'), 'Sting')
    await user.click(screen.getByRole('button', { name: 'Create object' }))

    expect(screen.getByRole('alert')).toHaveTextContent('Choose a category')
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('puts the object in books and chapters, and a chapter brings its book', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<ObjectForm defaults={{ seriesId: 1 }} onSubmit={onSubmit} onCancel={vi.fn()} />)

    await user.type(screen.getByLabelText('Name'), 'Sting')
    await user.click(screen.getByRole('combobox', { name: 'Category' }))
    await user.click(await screen.findByRole('option', { name: 'Weapon' }))

    // Its owners and carriers are linked on its page, not here.
    expect(screen.queryByRole('combobox', { name: 'Add a character' })).not.toBeInTheDocument()

    const chapters = screen.getByRole('group', { name: 'Chapters' })
    await user.click(await within(chapters).findByRole('checkbox'))
    expect(within(screen.getByRole('group', { name: 'Books' })).getByRole('checkbox')).toBeChecked()

    await user.click(screen.getByRole('button', { name: 'Create object' }))

    expect(onSubmit).toHaveBeenCalledWith({
      seriesId: 1,
      name: 'Sting',
      category: 'WEAPON',
      description: undefined,
      bookIds: [2],
      chapterIds: [3],
    })
  })
})
