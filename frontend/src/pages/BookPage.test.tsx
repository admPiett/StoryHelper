import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { BookPage } from '@/pages/BookPage'

vi.mock('sonner', () => ({
  toast: {
    error: vi.fn(),
    success: vi.fn(),
  },
}))

const apiMock = vi.hoisted(() => ({
  bookApi: {
    getById: vi.fn(),
  },
  chapterApi: {
    getByBookId: vi.fn(),
  },
  characterApi: {
    getByBookId: vi.fn(),
    getAll: vi.fn(),
    associateToBook: vi.fn(),
    removeFromBook: vi.fn(),
  },
}))

vi.mock('@/lib/api', () => ({
  ...apiMock,
  extractApiError: () => 'error',
}))

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: ({ open }: { open: boolean }) => (open ? <div data-testid="character-edit-dialog">Open</div> : null),
}))

vi.mock('@/components/RelationshipManager', () => ({
  RelationshipManager: () => <div data-testid="relationship-manager">Relationship Manager</div>,
}))

describe('BookPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.bookApi.getById.mockResolvedValue({
      data: { id: 11, seriesId: 1, title: 'Book 1', orderNumber: 1 },
    })
    apiMock.chapterApi.getByBookId.mockResolvedValue({ data: [] })
    apiMock.characterApi.getByBookId.mockResolvedValue({
      data: [
        { id: 7, seriesId: 1, firstName: 'Aria', lastName: 'Vale', relationships: [] },
      ],
    })
    apiMock.characterApi.getAll.mockResolvedValue({
      data: [
        { id: 7, seriesId: 1, firstName: 'Aria', lastName: 'Vale', relationships: [] },
      ],
    })
  })

  it('opens character edit from the book characters tab', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/book/11']}>
        <Routes>
          <Route path="/book/:bookId" element={<BookPage />} />
        </Routes>
      </MemoryRouter>,
    )

    await user.click(await screen.findByRole('button', { name: /book characters/i }))
    const editButton = await screen.findByRole('button', { name: /edit/i })
    await user.click(editButton)

    await waitFor(() => {
      expect(screen.getByTestId('character-edit-dialog')).toBeInTheDocument()
    })
  })

  it('opens relationship management from the book characters tab', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/book/11']}>
        <Routes>
          <Route path="/book/:bookId" element={<BookPage />} />
        </Routes>
      </MemoryRouter>,
    )

    await user.click(await screen.findByRole('button', { name: /book characters/i }))
    const manageButton = await screen.findByRole('button', { name: /relationships/i })
    await user.click(manageButton)

    await waitFor(() => {
      expect(screen.getByTestId('relationship-manager')).toBeInTheDocument()
    })
  })
})
