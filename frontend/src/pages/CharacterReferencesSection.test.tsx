import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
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
    getById: vi.fn(),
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
  isNotFoundApiError: (err: { response?: { status?: number } }) => err?.response?.status === 404,
}))

vi.mock('@/components/MentionText', () => ({
  MentionText: ({ text }: { text?: string }) => <span>{text ?? ''}</span>,
}))

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: () => null,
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

    apiMock.characterApi.getById.mockResolvedValue({
      data: { id: 1, seriesId: 1, firstName: 'Aria', lastName: 'Vale', biography: '', relationships: [] },
    })

    apiMock.characterApi.getCharacterReferences.mockResolvedValue({
      data: [
        { sourceType: 'BOOK', sourceId: 10, sourceTitle: 'Book Ref' },
      ],
    })
  })

  it('shows grouped references in the route-backed read-only detail view', async () => {
    render(
      <MemoryRouter initialEntries={['/characters/1']}>
        <Routes>
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByText('Book Ref')).toBeInTheDocument()
    })

    expect(screen.getByText('BOOK')).toBeInTheDocument()
  })
})
