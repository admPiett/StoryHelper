import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { BookSelectionPage } from '@/pages/BookSelectionPage'

vi.mock('sonner', () => ({
  toast: {
    error: vi.fn(),
    success: vi.fn(),
  },
}))

const apiMock = vi.hoisted(() => ({
  bookApi: {
    getBySeriesId: vi.fn(),
  },
  chapterApi: {
    getByBookId: vi.fn(),
  },
  characterApi: {
    create: vi.fn(),
    associateToBook: vi.fn(),
    associateToChapter: vi.fn(),
    delete: vi.fn(),
  },
  seriesApi: {
    getCharacters: vi.fn(),
  },
}))

vi.mock('@/lib/api', () => ({
  ...apiMock,
  extractApiError: () => 'error',
}))

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: ({ open }: { open: boolean }) => (open ? <div data-testid="character-edit-dialog">Open</div> : null),
}))

describe('BookSelectionPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.bookApi.getBySeriesId.mockResolvedValue({
      data: [
        { id: 11, seriesId: 1, title: 'Book 1', orderNumber: 1 },
      ],
    })
    apiMock.seriesApi.getCharacters.mockResolvedValue({
      data: [
        { id: 7, seriesId: 1, firstName: 'Aria', lastName: 'Vale', relationships: [] },
      ],
    })
    apiMock.chapterApi.getByBookId.mockResolvedValue({ data: [] })
  })

  it('opens character edit from the series characters tab', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/series/1']}>
        <Routes>
          <Route path="/series/:seriesId" element={<BookSelectionPage />} />
        </Routes>
      </MemoryRouter>,
    )

    await user.click(await screen.findByRole('button', { name: /series characters/i }))
    const editButton = await screen.findByRole('button', { name: /edit/i })
    await user.click(editButton)

    await waitFor(() => {
      expect(screen.getByTestId('character-edit-dialog')).toBeInTheDocument()
    })
  })
})
