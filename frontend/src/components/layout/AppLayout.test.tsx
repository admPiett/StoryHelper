import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AppLayout, SIDEBAR_COLLAPSED_KEY } from '@/components/layout/AppLayout'
import { NAVIGATION_DATA_CHANGED } from '@/lib/navigationEvents'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn(), getById: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="*" element={<div>Page content</div>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  )
}

const nav = () => screen.getByRole('complementary', { name: 'Main navigation' })

describe('AppLayout navigation panel', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    window.localStorage.clear()
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [
        { seriesId: 1, title: 'The Lord of the Rings', bookCount: 2, nextStep: 'BOOK_SELECT' },
        { seriesId: 2, title: 'Earthsea', bookCount: 1, nextStep: 'BOOK_DIRECT' },
      ],
    })
    apiMock.bookApi.getBySeriesId.mockImplementation(async (seriesId: number) => ({
      data:
        seriesId === 1
          ? [
              { id: 11, seriesId: 1, title: 'The Fellowship of the Ring', orderNumber: 1 },
              { id: 12, seriesId: 1, title: 'The Two Towers', orderNumber: 2 },
            ]
          : [{ id: 21, seriesId: 2, title: 'A Wizard of Earthsea', orderNumber: 1 }],
    }))
    apiMock.bookApi.getById.mockResolvedValue({ data: { id: 12, seriesId: 1, title: 'The Two Towers', orderNumber: 2 } })
  })

  it('shows the sections and the series list next to the page', async () => {
    renderAt('/')

    expect(screen.getByText('Page content')).toBeInTheDocument()
    expect(within(nav()).getByRole('link', { name: 'Characters' })).toHaveAttribute('href', '/characters')
    expect(within(nav()).getByRole('link', { name: 'Locations' })).toHaveAttribute('href', '/locations')
    expect(await within(nav()).findByRole('link', { name: 'Earthsea' })).toHaveAttribute('href', '/series/2')
  })

  it('collapses to icons, remembers the choice and reopens', async () => {
    const user = userEvent.setup()
    renderAt('/')
    await within(nav()).findByText('The Lord of the Rings')

    await user.click(screen.getByRole('button', { name: 'Collapse navigation' }))

    expect(screen.getByRole('button', { name: 'Expand navigation' })).toHaveAttribute('aria-expanded', 'false')
    expect(within(nav()).queryByText('The Lord of the Rings')).not.toBeInTheDocument()
    // Sections stay reachable by their accessible names while collapsed.
    expect(within(nav()).getByRole('link', { name: 'Characters' })).toBeInTheDocument()
    expect(window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY)).toBe('true')

    await user.click(screen.getByRole('button', { name: 'Expand navigation' }))
    expect(within(nav()).getByText('The Lord of the Rings')).toBeInTheDocument()
    expect(window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY)).toBe('false')
  })

  it('starts collapsed when that was the saved choice', () => {
    window.localStorage.setItem(SIDEBAR_COLLAPSED_KEY, 'true')
    renderAt('/')
    expect(screen.getByRole('button', { name: 'Expand navigation' })).toBeInTheDocument()
  })

  it('toggles with Ctrl+B', async () => {
    const user = userEvent.setup()
    renderAt('/')

    await user.keyboard('{Control>}b{/Control}')
    expect(screen.getByRole('button', { name: 'Expand navigation' })).toBeInTheDocument()
  })

  it("expands the current book's series and marks the book", async () => {
    renderAt('/book/12')

    const current = await within(nav()).findByRole('link', { name: /The Two Towers/ })
    expect(current).toHaveAttribute('aria-current', 'page')
    expect(within(nav()).queryByText('A Wizard of Earthsea')).not.toBeInTheDocument()
  })

  it('shows and hides the books of a series on request', async () => {
    const user = userEvent.setup()
    renderAt('/')

    await user.click(await screen.findByRole('button', { name: 'Show books in Earthsea' }))
    expect(await within(nav()).findByRole('link', { name: /A Wizard of Earthsea/ })).toHaveAttribute('href', '/book/21')

    await user.click(screen.getByRole('button', { name: 'Hide books in Earthsea' }))
    expect(within(nav()).queryByText('A Wizard of Earthsea')).not.toBeInTheDocument()
  })

  it('reloads the series list when series or books change', async () => {
    renderAt('/')
    await within(nav()).findByText('Earthsea')

    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [{ seriesId: 3, title: 'Discworld', bookCount: 0, nextStep: 'BOOK_SELECT' }],
    })
    act(() => {
      window.dispatchEvent(new Event(NAVIGATION_DATA_CHANGED))
    })

    await waitFor(() => expect(within(nav()).getByText('Discworld')).toBeInTheDocument())
    expect(within(nav()).queryByText('Earthsea')).not.toBeInTheDocument()
  })
})
