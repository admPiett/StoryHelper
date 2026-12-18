import { render, screen, waitFor, within } from '@testing-library/react'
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
    create: vi.fn(),
    delete: vi.fn(),
  },
  seriesApi: {
    getAll: vi.fn(),
  },
  linkApi: {
    getAll: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    remove: vi.fn(),
    getReferences: vi.fn(),
  },
  elementApi: {
    listAll: vi.fn(),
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

    apiMock.linkApi.getAll.mockResolvedValue({
      data: [{ linkId: 50, id: 5, kind: 'LOCATION', name: 'Highfold', type: 'Town', role: 'HOME', sharedSeriesIds: [1] }],
    })
    apiMock.elementApi.listAll.mockResolvedValue([])
    apiMock.linkApi.getReferences.mockResolvedValue({
      data: [
        { sourceType: 'BOOK', sourceId: 10, sourceTitle: 'Book Ref' },
        { sourceType: 'LOCATION', sourceId: 5, sourceTitle: 'Highfold' },
      ],
    })
  })

  it('shows where the character is mentioned, grouped and linked, and what it is linked to', async () => {
    render(
      <MemoryRouter initialEntries={['/characters/1']}>
        <Routes>
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    // The character loads, then where it's mentioned: allow for a busy test run.
    await waitFor(
      () => {
        expect(screen.getByRole('link', { name: 'Book Ref' })).toHaveAttribute('href', '/book/10')
      },
      { timeout: 5000 },
    )
    expect(apiMock.linkApi.getReferences).toHaveBeenCalledWith(1)

    const mentioned = screen.getByRole('region', { name: 'Mentioned in' })
    expect(within(mentioned).getByText('Books')).toBeInTheDocument()
    expect(within(mentioned).getByText('Locations')).toBeInTheDocument()
    expect(within(mentioned).getByRole('link', { name: 'Highfold' })).toHaveAttribute('href', '/locations?location=5')

    // The character's links: its home, read from the character's end.
    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Highfold' })).toHaveAttribute('href', '/locations?location=5')
    expect(within(locations).getByRole('combobox', { name: 'Role of Highfold' })).toHaveTextContent('Lives at')
    expect(apiMock.linkApi.getAll).toHaveBeenCalledWith(1)
  })
})
