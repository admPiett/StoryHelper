import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ObjectForm } from '@/components/objects/ObjectForm'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  characterApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

describe('ObjectForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getAll.mockResolvedValue({ data: [{ seriesId: 1, title: 'Middle-earth', bookCount: 1 }] })
    apiMock.characterApi.getAll.mockResolvedValue({
      data: [
        { id: 5, seriesId: 1, firstName: 'Bilbo', lastName: 'Baggins' },
        { id: 6, seriesId: 1, firstName: 'Frodo', lastName: 'Baggins' },
      ],
    })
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

  it('ties characters with roles and notes, and a chapter brings its book', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<ObjectForm defaults={{ seriesId: 1 }} onSubmit={onSubmit} onCancel={vi.fn()} />)

    await user.type(screen.getByLabelText('Name'), 'Sting')
    await user.click(screen.getByRole('combobox', { name: 'Category' }))
    await user.click(await screen.findByRole('option', { name: 'Weapon' }))

    await user.click(await screen.findByRole('combobox', { name: 'Add a character' }))
    await user.click(await screen.findByRole('option', { name: 'Bilbo Baggins' }))
    await user.click(screen.getByRole('combobox', { name: 'Add a character' }))
    await user.click(await screen.findByRole('option', { name: 'Frodo Baggins' }))
    await user.click(screen.getByRole('combobox', { name: "Frodo Baggins's role" }))
    await user.click(await screen.findByRole('option', { name: 'Carrier' }))
    await user.type(screen.getByLabelText('Notes on Bilbo Baggins'), 'Found it in the troll hoard')

    const chapters = screen.getByRole('group', { name: 'Chapters' })
    await user.click(within(chapters).getByRole('checkbox'))
    expect(within(screen.getByRole('group', { name: 'Books' })).getByRole('checkbox')).toBeChecked()

    await user.click(screen.getByRole('button', { name: 'Create object' }))

    expect(onSubmit).toHaveBeenCalledWith({
      seriesId: 1,
      name: 'Sting',
      category: 'WEAPON',
      description: undefined,
      characters: [
        { characterId: 5, role: 'OWNER', notes: 'Found it in the troll hoard' },
        { characterId: 6, role: 'CARRIER', notes: undefined },
      ],
      bookIds: [2],
      chapterIds: [3],
    })
  })
})
