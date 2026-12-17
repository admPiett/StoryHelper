import '@/test/radixSelectShims'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ChapterLayout } from '@/pages/chapter/ChapterLayout'
import { ChapterOverviewPage } from '@/pages/chapter/ChapterOverviewPage'
import { ChapterDetailsPage } from '@/pages/chapter/ChapterDetailsPage'
import { ChapterWritePage } from '@/pages/chapter/ChapterWritePage'
import type { ChapterPage } from '@/lib/api'

vi.mock('sonner', () => ({ toast: Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }) }))
vi.mock('@/components/MentionText', () => ({ MentionText: ({ text }: { text?: string }) => <p>{text}</p> }))

const apiMock = vi.hoisted(() => ({
  chapterPageApi: {
    getPage: vi.fn(),
    saveTiming: vi.fn(),
    saveLink: vi.fn(),
    removeLink: vi.fn(),
  },
  documentApi: {
    getDraft: vi.fn(),
    saveDraft: vi.fn(),
    getVersions: vi.fn(),
    getVersion: vi.fn(),
    saveVersion: vi.fn(),
    restoreVersion: vi.fn(),
  },
  chapterApi: { update: vi.fn(), delete: vi.fn() },
  characterApi: { getAll: vi.fn() },
  eventApi: { getAll: vi.fn() },
  locationApi: { getAll: vi.fn() },
  objectApi: { getAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

const page: ChapterPage = {
  chapter: {
    id: 5,
    bookId: 2,
    title: 'Many Meetings',
    description: 'Frodo wakes in Rivendell.',
    purpose: 'Give the hobbits a rest before the Council.',
    orderNumber: 1,
    prelude: false,
    startDay: 0,
    endDay: null,
    dayZero: true,
    createdAt: '2026-12-17T09:00:00',
    updatedAt: '2026-12-17T09:00:00',
  },
  book: { id: 2, title: 'The Fellowship of the Ring', orderNumber: 1, seriesId: 1 },
  series: { id: 1, title: 'The Lord of the Rings' },
  chapterCount: 3,
  previousChapter: null,
  nextChapter: { id: 6, title: 'The Council of Elrond', orderNumber: 2 },
  characters: [
    { id: 10, name: 'Frodo Baggins', role: 'POV', notes: 'Recovering from the wound' },
    { id: 11, name: 'Bilbo Baggins', role: 'MAJOR', notes: null },
  ],
  events: [
    { id: 20, name: 'Frodo is healed', type: 'Misc', startDay: 18, timelineSeriesId: 1, role: 'OCCURS', important: true, notes: null },
    { id: 21, name: 'Weathertop', type: 'Battle', startDay: -18, timelineSeriesId: 1, role: 'FLASHBACK', important: false, notes: null },
  ],
  locations: [{ id: 30, name: 'Rivendell', type: 'Town', role: 'MAIN_SETTING', important: true, notes: 'The Last Homely House' }],
  objects: [
    { id: 40, name: 'Sting', category: 'WEAPON', role: 'USED', important: true, notes: 'Glows near orcs' },
    { id: 41, name: 'Old map', category: 'DOCUMENT', role: 'MENTIONED', important: false, notes: null },
  ],
  outline: { wordCount: 42, updatedAt: '2026-12-17T10:00:00', versionCount: 2 },
  text: { wordCount: 0, updatedAt: null, versionCount: 0 },
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/chapter/:chapterId" element={<ChapterLayout />}>
          <Route index element={<ChapterOverviewPage />} />
          <Route path="details" element={<ChapterDetailsPage />} />
          <Route path="write" element={<ChapterWritePage />} />
        </Route>
      </Routes>
    </MemoryRouter>,
  )
}

describe('chapter pages', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.chapterPageApi.getPage.mockResolvedValue({ data: page })
  })

  it('the overview shows the purpose, the POV and only the key events and locations', async () => {
    renderAt('/chapter/5')

    expect(await screen.findByRole('heading', { level: 1, name: 'Many Meetings' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Breadcrumb' })).toHaveTextContent(
      'The Lord of the RingsThe Fellowship of the RingChapter 1 of 3',
    )
    expect(screen.getByText('Give the hobbits a rest before the Council.')).toBeInTheDocument()

    const pov = screen.getByRole('heading', { name: /Point of view/ }).closest('div')!
    expect(within(pov).getByText('Frodo Baggins')).toBeInTheDocument()
    expect(within(pov).queryByText('Bilbo Baggins')).not.toBeInTheDocument()

    expect(screen.getByText('Frodo is healed')).toBeInTheDocument()
    expect(screen.queryByText('Weathertop')).not.toBeInTheDocument()
    expect(screen.getByText('Rivendell')).toBeInTheDocument()
    expect(screen.getByText('Sting')).toBeInTheDocument()
    expect(screen.getByText('Used · Weapon')).toBeInTheDocument()
    expect(screen.queryByText('Old map')).not.toBeInTheDocument()

    expect(screen.getByRole('link', { name: /Outline\s*42\s*words/ })).toHaveAttribute('href', '/chapter/5/outline')
    expect(screen.getByText('Not started')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Previous chapter' })).toBeDisabled()
    expect(screen.getByRole('link', { name: 'Next chapter: 2. The Council of Elrond' })).toHaveAttribute('href', '/chapter/6')
  })

  it('the details page changes how a character features and saves notes on leaving the box', async () => {
    const user = userEvent.setup()
    apiMock.characterApi.getAll.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.locationApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.objectApi.getAll.mockResolvedValue({ data: { content: [] } })
    apiMock.chapterPageApi.saveLink.mockResolvedValue({ data: page })
    renderAt('/chapter/5/details')

    const characters = await screen.findByRole('region', { name: /Characters/ })
    await user.click(within(characters).getByRole('combobox', { name: 'Role of Bilbo Baggins' }))
    await user.click(await screen.findByRole('option', { name: 'Point of view' }))
    expect(apiMock.chapterPageApi.saveLink).toHaveBeenCalledWith(5, 'characters', 11, { role: 'POV', important: undefined, notes: undefined })

    const notes = within(characters).getByLabelText('Notes on Bilbo Baggins in this chapter')
    await user.type(notes, 'Writing his book')
    await user.tab()
    expect(apiMock.chapterPageApi.saveLink).toHaveBeenLastCalledWith(5, 'characters', 11, {
      role: 'MAJOR',
      important: undefined,
      notes: 'Writing his book',
    })

    const events = screen.getByRole('region', { name: /Events/ })
    await user.click(within(events).getByRole('checkbox', { checked: false }))
    expect(apiMock.chapterPageApi.saveLink).toHaveBeenLastCalledWith(5, 'events', 21, {
      role: 'FLASHBACK',
      important: true,
      notes: undefined,
    })
  })

  it('the write page loads the draft and saves a version only when asked', async () => {
    const user = userEvent.setup()
    apiMock.documentApi.getDraft.mockResolvedValue({
      data: { kind: 'TEXT', content: '<p>In the morning Frodo woke.</p>', wordCount: 5, updatedAt: '2026-12-17T10:00:00' },
    })
    apiMock.documentApi.getVersions.mockResolvedValue({ data: [] })
    apiMock.documentApi.saveVersion.mockResolvedValue({
      data: { id: 1, versionNumber: 1, label: 'First draft', wordCount: 5, createdAt: '2026-12-17T10:01:00' },
    })
    renderAt('/chapter/5/write')

    const editor = await screen.findByRole('textbox', { name: 'Text of Many Meetings' })
    expect(editor).toHaveTextContent('In the morning Frodo woke.')
    expect(screen.getByText('5 words')).toBeInTheDocument()
    expect(screen.getByText(/No versions yet/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Save as new version' }))
    await user.type(screen.getByLabelText(/Label/), 'First draft')
    await user.click(screen.getByRole('button', { name: 'Save version' }))

    await waitFor(() =>
      expect(apiMock.documentApi.saveVersion).toHaveBeenCalledWith('chapters', 5, 'text', '<p>In the morning Frodo woke.</p>', 'First draft'),
    )
    expect(apiMock.documentApi.saveDraft).not.toHaveBeenCalled()
  })

  it('the overview shows when the chapter happens, and it can become a prelude with its own day', async () => {
    const user = userEvent.setup()
    apiMock.chapterPageApi.saveTiming.mockResolvedValue({ data: page })
    renderAt('/chapter/5')

    const when = (await screen.findByRole('heading', { name: /When/ })).closest('div')!.parentElement!
    expect(within(when).getByText('Day 0')).toBeInTheDocument()
    expect(within(when).getByText(/every other day is counted from this one/)).toBeInTheDocument()

    await user.click(within(when).getByRole('button', { name: 'Edit when the chapter happens' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('Starts on day 0')).toBeInTheDocument()
    await user.click(within(dialog).getByLabelText('Prelude'))
    // The start was fixed at day 0 and becomes editable once it's a prelude.
    const start = within(dialog).getByLabelText('Start day number')
    expect(start).toHaveValue('0')
    await user.clear(start)
    await user.type(start, '-3650')
    await user.click(within(dialog).getByRole('button', { name: 'Save' }))

    await waitFor(() =>
      expect(apiMock.chapterPageApi.saveTiming).toHaveBeenCalledWith(5, { prelude: true, startDay: -3650, endDay: null }),
    )
  })
})
