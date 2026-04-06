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

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: ({ open }: { open: boolean }) => (open ? <div data-testid="character-edit-dialog">Open</div> : null),
}))

vi.mock('@/components/RelationshipManager', () => ({
  RelationshipManager: () => null,
}))

describe('CharactersPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.characterApi.getAll.mockResolvedValue({
      data: [
        { id: 1, seriesId: 1, firstName: 'Aria', lastName: 'Vale', relationships: [] },
      ],
    })
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [
        { seriesId: 1, title: 'Series 1', bookCount: 1, nextStep: 'BOOK_DIRECT' },
      ],
    })
  })

  it('opens character edit from the standalone characters page', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter>
        <CharactersPage />
      </MemoryRouter>,
    )

    const editButton = await screen.findByRole('button', { name: /edit/i })
    await user.click(editButton)

    await waitFor(() => {
      expect(screen.getByTestId('character-edit-dialog')).toBeInTheDocument()
    })
  })
})
