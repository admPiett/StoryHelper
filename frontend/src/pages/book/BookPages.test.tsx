import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { BookLayout } from '@/pages/book/BookLayout'
import { BookOverviewPage } from '@/pages/book/BookOverviewPage'
import { BookDetailsPage } from '@/pages/book/BookDetailsPage'
import { BookChaptersPage } from '@/pages/book/BookChaptersPage'
import type { BookPage } from '@/lib/api'

vi.mock('sonner', () => ({ toast: Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }) }))
vi.mock('@/components/MentionText', () => ({ MentionText: ({ text }: { text?: string }) => <p>{text}</p> }))
vi.mock('@/components/CharacterMentionInput', () => ({
  CharacterMentionInput: ({ id, value, onChange }: { id?: string; value: string; onChange: (value: string) => void }) => (
    <textarea id={id} value={value} onChange={(event) => onChange(event.target.value)} />
  ),
}))

const apiMock = vi.hoisted(() => ({
  bookPageApi: { getPage: vi.fn(), saveLink: vi.fn(), removeLink: vi.fn() },
  bookApi: { update: vi.fn(), delete: vi.fn() },
  chapterApi: { create: vi.fn(), update: vi.fn(), delete: vi.fn() },
  characterApi: { getAll: vi.fn(), create: vi.fn() },
  eventApi: { getAll: vi.fn() },
  locationApi: { getAll: vi.fn() },
  objectApi: { getAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

const page: BookPage = {
  book: {
    id: 2,
    seriesId: 1,
    title: 'The Fellowship of the Ring',
    description: 'The Ring sets out.',
    purpose: 'Form the Fellowship and break it.',
    orderNumber: 1,
    createdAt: '2026-12-17T09:00:00',
    updatedAt: '2026-12-17T09:00:00',
  },
  series: { id: 1, title: 'The Lord of the Rings' },
  bookCount: 3,
  previousBook: null,
  nextBook: { id: 3, title: 'The Two Towers', orderNumber: 2 },
  chapters: [
    {
      id: 5,
      title: 'A Long-expected Party',
      description: 'Bilbo leaves the Shire.',
      orderNumber: 1,
      prelude: false,
      startDay: 0,
      endDay: 1,
      dayZero: true,
      textWords: 1200,
      textUpdatedAt: '2026-12-17T10:00:00',
      outlineWords: 30,
      povCharacters: ['Bilbo Baggins'],
    },
    {
      id: 6,
      title: 'The Shadow of the Past',
      description: null,
      orderNumber: 2,
      prelude: false,
      startDay: null,
      endDay: null,
      dayZero: false,
      textWords: 0,
      textUpdatedAt: null,
      outlineWords: 0,
      povCharacters: [],
    },
  ],
  totalWords: 1200,
  characters: [
    { id: 10, name: 'Frodo Baggins', role: 'POV', notes: null },
    { id: 11, name: 'Fatty Bolger', role: 'MINOR', notes: null },
  ],
  events: [],
  locations: [{ id: 30, name: 'Rivendell', type: 'Town', role: 'SETTING', important: true, notes: null }],
  objects: [{ id: 40, name: 'Shadowfax', category: 'ANIMAL', role: 'APPEARS', important: true, notes: null }],
  outline: { wordCount: 0, updatedAt: null, versionCount: 0 },
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/book/:bookId" element={<BookLayout />}>
          <Route index element={<BookOverviewPage />} />
          <Route path="details" element={<BookDetailsPage />} />
          <Route path="chapters" element={<BookChaptersPage />} />
        </Route>
      </Routes>
    </MemoryRouter>,
  )
}

describe('book pages', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.bookPageApi.getPage.mockResolvedValue({ data: page })
  })

  it('the overview shows the purpose, main characters, key locations and progress', async () => {
    renderAt('/book/2')

    expect(await screen.findByRole('heading', { level: 1, name: 'The Fellowship of the Ring' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Breadcrumb' })).toHaveTextContent('The Lord of the RingsBook 1 of 3')
    expect(screen.getByText('Form the Fellowship and break it.')).toBeInTheDocument()

    const main = screen.getByRole('heading', { name: /Main characters/ }).closest('div')!
    expect(within(main).getByText('Frodo Baggins')).toBeInTheDocument()
    expect(within(main).queryByText('Fatty Bolger')).not.toBeInTheDocument()
    expect(screen.getByText('Rivendell')).toBeInTheDocument()
    expect(screen.getByText('Shadowfax')).toBeInTheDocument()
    expect(screen.getByText('Appears · Animal')).toBeInTheDocument()

    expect(screen.getByRole('link', { name: /Chapters\s*1,200\s*words/ })).toHaveAttribute('href', '/book/2/chapters')
    expect(screen.getByText('2 chapters · 1 with text')).toBeInTheDocument()
    expect(screen.getByText('Not outlined yet')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Next book: 2. The Two Towers' })).toHaveAttribute('href', '/book/3')
    expect(screen.getByRole('link', { name: /Events/ })).toHaveAttribute('href', '/events?bookId=2')
  })

  it('the chapters page lists chapters with their descriptions and edits one in place', async () => {
    const user = userEvent.setup()
    apiMock.chapterApi.update.mockResolvedValue({ data: {} })
    renderAt('/book/2/chapters')

    const list = await screen.findByRole('list', { name: 'Chapters' })
    const rows = within(list).getAllByRole('listitem')
    expect(rows).toHaveLength(2)
    expect(within(rows[0]).getByRole('link', { name: 'A Long-expected Party' })).toHaveAttribute('href', '/chapter/5')
    expect(within(rows[0]).getByText('Bilbo leaves the Shire.')).toBeInTheDocument()
    expect(within(rows[0]).getByText('1,200 words')).toBeInTheDocument()
    expect(within(rows[0]).getByText(/Bilbo Baggins/)).toBeInTheDocument()
    expect(within(rows[1]).getByText('Not started')).toBeInTheDocument()

    await user.click(within(rows[1]).getByRole('button', { name: 'Add a description…' }))
    await user.type(within(rows[1]).getByLabelText('Description of The Shadow of the Past'), 'Gandalf explains the Ring.')
    await user.click(within(rows[1]).getByRole('button', { name: 'Save' }))

    await waitFor(() =>
      expect(apiMock.chapterApi.update).toHaveBeenCalledWith(6, {
        bookId: 2,
        title: 'The Shadow of the Past',
        description: 'Gandalf explains the Ring.',
        orderNumber: 2,
      }),
    )

    await user.click(within(rows[0]).getByRole('button', { name: 'Move A Long-expected Party down' }))
    await waitFor(() =>
      expect(apiMock.chapterApi.update).toHaveBeenLastCalledWith(5, expect.objectContaining({ orderNumber: 2 })),
    )
    expect(within(rows[0]).getByRole('button', { name: 'Move A Long-expected Party up' })).toBeDisabled()
  })

  it('the details page links characters to the book with their role', async () => {
    const user = userEvent.setup()
    apiMock.characterApi.getAll.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.locationApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.objectApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.bookPageApi.saveLink.mockResolvedValue({ data: page })
    renderAt('/book/2/details')

    const characters = await screen.findByRole('region', { name: /Characters/ })
    const notes = within(characters).getByLabelText('Notes on Fatty Bolger in this book')
    await user.type(notes, 'Stays behind at Crickhollow')
    await user.tab()
    expect(apiMock.bookPageApi.saveLink).toHaveBeenLastCalledWith(2, 'characters', 11, {
      role: 'MINOR',
      important: undefined,
      notes: 'Stays behind at Crickhollow',
    })
    expect(within(characters).getByRole('button', { name: 'New character' })).toBeInTheDocument()
  })
})
