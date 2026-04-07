import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CharactersPage } from '@/pages/CharactersPage'

vi.mock('sonner', () => ({
  toast: {
    error: vi.fn(),
    success: vi.fn(),
  },
}))

const apiMock = vi.hoisted(() => ({
  characterApi: {
    getAll: vi.fn(),
    getCharacterReferences: vi.fn(),
    create: vi.fn(),
    delete: vi.fn(),
  },
  seriesApi: {
    getAll: vi.fn(),
  },
}))

vi.mock('@/lib/api', () => ({
  ...apiMock,
  extractApiError: () => 'error',
}))

vi.mock('@/components/MentionText', () => ({
  MentionText: ({ text }: { text?: string }) => <span>{text ?? ''}</span>,
}))

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: () => null,
}))

vi.mock('@/components/RelationshipManager', () => ({
  RelationshipManager: () => null,
}))

describe('Character references section', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    apiMock.characterApi.getAll.mockResolvedValue({
      data: [
        { id: 1, seriesId: 1, firstName: 'Aria', lastName: 'Vale', biography: '', relationships: [] },
      ],
    })

    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [{ seriesId: 1, title: 'Series 1', bookCount: 1, nextStep: 'BOOK_DIRECT' }],
    })

    apiMock.characterApi.getCharacterReferences
      .mockResolvedValueOnce({
        data: [
          { sourceType: 'BOOK', sourceId: 10, sourceTitle: 'Book Ref' },
        ],
      })
      .mockResolvedValueOnce({ data: [] })
  })

  it('updates references after mention removal on subsequent reload', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter>
        <CharactersPage />
      </MemoryRouter>,
    )

    const cardTitle = await screen.findByText('Aria Vale')
    await user.click(cardTitle)

    await waitFor(() => {
      expect(screen.getByText('Book Ref')).toBeInTheDocument()
    })

    await user.click(screen.getByRole('button', { name: /edit/i }))
    await user.click(screen.getByText('Aria Vale'))

    await waitFor(() => {
      expect(screen.getByText(/no references found/i)).toBeInTheDocument()
    })
  })
})
