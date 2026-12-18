import { render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { LocationPage } from '@/pages/LocationPage'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  locationApi: { getAll: vi.fn(), getById: vi.fn() },
  seriesApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  mentionApi: { previewDescriptionRender: vi.fn() },
  linkApi: { getAll: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn(), getReferences: vi.fn() },
  elementApi: { listAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const summary = (id: number, name: string) => ({
  id,
  name,
  type: 'Town',
  seriesIds: [1],
  bookIds: [],
  createdAt: '',
  updatedAt: '',
})

describe('LocationPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.locationApi.getAll.mockResolvedValue({ data: { content: [summary(1, 'Hobbiton')] } })
    apiMock.locationApi.getById.mockImplementation(async (id: number) => ({
      data: {
        ...summary(id, id === 1 ? 'Hobbiton' : 'Bree'),
        description: id === 9 ? 'Where {{Barliman}} keeps the inn.' : undefined,
        containedLocations: [],
        parentLocations: [],
        associatedSeries: [{ id: 1, title: 'Middle-earth' }],
        associatedBooks: [],
      },
    }))
    apiMock.seriesApi.getAll.mockResolvedValue({ data: [] })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
    apiMock.mentionApi.previewDescriptionRender.mockResolvedValue({
      data: [
        { type: 'TEXT', text: 'Where ' },
        { type: 'MENTION_LINK', text: '{{Barliman}}', elementId: 4, kind: 'CHARACTER' },
        { type: 'TEXT', text: ' keeps the inn.' },
      ],
    })
    apiMock.linkApi.getAll.mockResolvedValue({ data: [] })
    apiMock.linkApi.getReferences.mockResolvedValue({
      data: [{ sourceType: 'CHAPTER', sourceId: 30, sourceTitle: 'At the Sign of the Prancing Pony' }],
    })
    apiMock.elementApi.listAll.mockResolvedValue([])
  })

  it('opens the location named in the URL, even one outside the list, with its mentions and links', async () => {
    render(
      <MemoryRouter initialEntries={['/locations?location=9']}>
        <Routes>
          <Route path="/locations" element={<LocationPage />} />
        </Routes>
      </MemoryRouter>,
    )

    expect(await screen.findByRole('heading', { name: 'Bree' })).toBeInTheDocument()
    await waitFor(() => expect(apiMock.locationApi.getAll).toHaveBeenCalled())
    expect(apiMock.locationApi.getById).not.toHaveBeenCalledWith(1)

    expect(await screen.findByRole('link', { name: '{{Barliman}}' })).toHaveAttribute('href', '/characters/4')
    expect(apiMock.mentionApi.previewDescriptionRender).toHaveBeenCalledWith(
      expect.objectContaining({ sourceType: 'LOCATION', sourceId: 9 }),
    )

    const mentioned = screen.getByRole('region', { name: 'Mentioned in' })
    expect(await within(mentioned).findByRole('link', { name: 'At the Sign of the Prancing Pony' })).toHaveAttribute(
      'href',
      '/chapter/30',
    )
    expect(screen.getByRole('region', { name: 'Characters' })).toBeInTheDocument()
    expect(apiMock.linkApi.getAll).toHaveBeenCalledWith(9)
  })
})
