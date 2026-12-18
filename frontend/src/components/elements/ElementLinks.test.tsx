import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElementLinks } from '@/components/elements/ElementLinks'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  linkApi: { getAll: vi.fn(), save: vi.fn(), remove: vi.fn() },
  elementApi: { listAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: () => 'error' }))

const bilbo = { id: 5, kind: 'CHARACTER' as const, name: 'Bilbo Baggins', seriesIds: [1] }

function renderLinks() {
  render(
    <MemoryRouter>
      <ElementLinks element={bilbo} />
    </MemoryRouter>,
  )
}

describe('ElementLinks', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.linkApi.getAll.mockResolvedValue({
      data: [{ id: 9, kind: 'LOCATION', name: 'Bag End', type: 'House', role: 'HOME', notes: 'Under the Hill' }],
    })
    apiMock.elementApi.listAll.mockImplementation(async ({ kind }: { kind: string }) =>
      kind === 'OBJECT'
        ? [
            { id: 20, kind: 'OBJECT', name: 'Sting', type: 'WEAPON', seriesIds: [1] },
            { id: 21, kind: 'OBJECT', name: 'Narsil', type: 'WEAPON', seriesIds: [1] },
          ]
        : [],
    )
  })

  it('shows a section for each kind it can be linked to, with links read from its own end', async () => {
    renderLinks()

    const headings = screen.getAllByRole('region').map((region) => within(region).getByRole('heading').textContent?.trim())
    expect(headings).toEqual(['Events', 'Locations', 'Objects'])
    const locations = screen.getByRole('region', { name: 'Locations' })
    expect(await within(locations).findByRole('link', { name: 'Bag End' })).toHaveAttribute('href', '/locations?location=9')
    expect(within(locations).getByRole('combobox', { name: 'Role of Bag End' })).toHaveTextContent('Lives at')
    expect(within(locations).getByLabelText('Notes on Bag End')).toHaveValue('Under the Hill')

    // An object and a character are each in one series, so only that series' objects are offered.
    expect(apiMock.elementApi.listAll).toHaveBeenCalledWith({ kind: 'OBJECT', seriesId: 1 })
    expect(apiMock.elementApi.listAll).toHaveBeenCalledWith({ kind: 'LOCATION', seriesId: undefined })
  })

  it('links another element with a role and shows what the server sends back', async () => {
    const user = userEvent.setup()
    apiMock.linkApi.save.mockResolvedValue({
      data: [
        { id: 9, kind: 'LOCATION', name: 'Bag End', type: 'House', role: 'HOME' },
        { id: 20, kind: 'OBJECT', name: 'Sting', type: 'WEAPON', role: 'CARRIER' },
      ],
    })
    renderLinks()

    const objects = screen.getByRole('region', { name: 'Objects' })
    await user.click(within(objects).getByRole('combobox', { name: 'Object to add' }))
    await user.click(await screen.findByRole('option', { name: /^Sting/ }))
    await user.click(within(objects).getByRole('combobox', { name: 'Role of the object to add' }))
    await user.click(await screen.findByRole('option', { name: 'Carries' }))
    await user.click(within(objects).getByRole('button', { name: 'Add' }))

    expect(apiMock.linkApi.save).toHaveBeenCalledWith(5, 20, { role: 'CARRIER', notes: undefined })
    expect(await within(objects).findByRole('link', { name: 'Sting' })).toHaveAttribute('href', '/objects?object=20')
    expect(within(objects).getByRole('combobox', { name: 'Role of Sting' })).toHaveTextContent('Carries')
  })
})
