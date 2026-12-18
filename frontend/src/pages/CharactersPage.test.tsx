import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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
  isNotFoundApiError: () => false,
}))

vi.mock('@/components/CharacterEditDialog', () => ({
  CharacterEditDialog: ({ open }: { open: boolean }) => (open ? <div data-testid="character-edit-dialog">Open</div> : null),
}))

vi.mock('@/components/RelationshipManager', () => ({
  RelationshipManager: () => <div data-testid="relationship-manager">Relationship Manager</div>,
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
    apiMock.characterApi.getById.mockResolvedValue({
      data: { id: 1, seriesId: 1, firstName: 'Aria', lastName: 'Vale', biography: '', relationships: [] },
    })
    apiMock.linkApi.getAll.mockResolvedValue({ data: [] })
    apiMock.linkApi.getReferences.mockResolvedValue({ data: [] })
    apiMock.elementApi.listAll.mockResolvedValue([])
  })

  it('opens character edit from the standalone characters page', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/characters']}>
        <Routes>
          <Route path="/characters" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    const editButton = await screen.findByRole('button', { name: /edit/i })
    await user.click(editButton)

    await waitFor(() => {
      expect(screen.getByTestId('character-edit-dialog')).toBeInTheDocument()
    })
  })

  it('loads the read-only detail view from a direct character route', async () => {
    render(
      <MemoryRouter initialEntries={['/characters/1']}>
        <Routes>
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(apiMock.characterApi.getById).toHaveBeenCalledWith(1)
    })

    expect(await screen.findByRole('heading', { name: 'Aria Vale' })).toBeInTheDocument()
  })

  it('opens relationship management from the detail view', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/characters/1']}>
        <Routes>
          <Route path="/characters/:characterId" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    const manageButton = await screen.findByRole('button', { name: /manage relationships/i })
    await user.click(manageButton)

    expect(await screen.findByTestId('relationship-manager')).toBeInTheDocument()
  })

  it('opens relationship management from a character card', async () => {
    const user = userEvent.setup()

    render(
      <MemoryRouter initialEntries={['/characters']}>
        <Routes>
          <Route path="/characters" element={<CharactersPage />} />
        </Routes>
      </MemoryRouter>,
    )

    const manageButton = await screen.findByRole('button', { name: /relationships/i })
    await user.click(manageButton)

    expect(await screen.findByTestId('relationship-manager')).toBeInTheDocument()
  })
})
