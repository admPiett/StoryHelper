import '@/test/radixSelectShims'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { LocationForm } from '@/components/LocationForm'
import type { LocationDetail } from '@/lib/api'

const apiMock = vi.hoisted(() => ({
  seriesApi: { getAll: vi.fn() },
  mentionApi: { suggest: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const rivendell: LocationDetail = {
  id: 35,
  name: 'Rivendell',
  description: 'Elvish city',
  type: 'City',
  containedLocations: [],
  parentLocations: [],
  associatedSeries: [{ id: 1, title: 'The Lord of the Rings' }],
  associatedBooks: [],
  createdAt: '',
  updatedAt: '',
}

describe('LocationForm', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.seriesApi.getAll.mockResolvedValue({
      data: [
        { seriesId: 1, title: 'The Lord of the Rings', bookCount: 3, nextStep: 'BOOK_SELECT' },
        { seriesId: 2, title: 'The Hobbit', bookCount: 1, nextStep: 'BOOK_DIRECT' },
      ],
    })
  })

  it('chooses the series of a new location, starting with the page series ticked', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<LocationForm defaultSeriesIds={[1]} onSubmit={onSubmit} onCancel={vi.fn()} />)

    const lordOfTheRings = await screen.findByRole('checkbox', { name: 'The Lord of the Rings' })
    const hobbit = screen.getByRole('checkbox', { name: 'The Hobbit' })
    expect(lordOfTheRings).toBeChecked()
    expect(hobbit).not.toBeChecked()

    await user.type(screen.getByLabelText('Name'), 'Rivendell')
    await user.click(hobbit)
    await user.click(lordOfTheRings)
    await user.click(screen.getByRole('button', { name: 'Create Location' }))

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ name: 'Rivendell', seriesIds: [2] }))
  })

  it("leaves an existing location's series to its page", async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    render(<LocationForm location={rivendell} onSubmit={onSubmit} onCancel={vi.fn()} />)

    expect(screen.queryByRole('group', { name: 'Series' })).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Update Location' }))

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ seriesIds: [1] }))
    expect(apiMock.seriesApi.getAll).not.toHaveBeenCalled()
  })
})
