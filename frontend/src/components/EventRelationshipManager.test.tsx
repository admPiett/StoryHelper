import '@/test/radixSelectShims'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { EventRelationshipManager } from '@/components/EventRelationshipManager'
import type { StoryEventDetail } from '@/lib/api'

vi.mock('sonner', () => ({ toast: { error: vi.fn(), success: vi.fn() } }))

const apiMock = vi.hoisted(() => ({
  eventApi: { getAll: vi.fn(), addRelationship: vi.fn(), removeRelationship: vi.fn() },
}))

vi.mock('@/lib/api', () => ({
  ...apiMock,
  extractApiError: (err: { response?: { data?: { message?: string } } }, fallback: string) =>
    err?.response?.data?.message ?? fallback,
}))

const war: StoryEventDetail = {
  id: 1,
  name: 'War of the Ring',
  type: 'War',
  startDate: '3018-06-01',
  associatedSeries: [],
  associatedBooks: [],
  associatedChapters: [],
  characters: [],
  locations: [],
  relationships: [
    {
      relationshipId: 50,
      kind: 'CAUSED_BY',
      label: 'Caused by',
      relatedEvent: { id: 2, name: 'Sauron returns', type: 'Beginning', startDate: '2951-01-01' },
    },
  ],
  isDeleted: false,
  createdAt: '',
  updatedAt: '',
}

describe('EventRelationshipManager', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    apiMock.eventApi.getAll.mockResolvedValue({
      data: {
        content: [
          { id: 1, name: 'War of the Ring', type: 'War', startDate: '3018-06-01' },
          { id: 3, name: "Battle of Helm's Deep", type: 'Battle', startDate: '3019-03-03' },
        ],
      },
    })
  })

  it('lists relationships from this event’s side and opens the related event', async () => {
    const user = userEvent.setup()
    const onOpenEvent = vi.fn()
    render(<EventRelationshipManager event={war} onChanged={vi.fn()} onOpenEvent={onOpenEvent} />)

    expect(screen.getByText('Caused by')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Sauron returns' }))
    expect(onOpenEvent).toHaveBeenCalledWith(2)
  })

  it('adds a relationship of the chosen kind to the chosen event', async () => {
    const user = userEvent.setup()
    const onChanged = vi.fn().mockResolvedValue(undefined)
    apiMock.eventApi.addRelationship.mockResolvedValue({ data: war })
    render(<EventRelationshipManager event={war} onChanged={onChanged} onOpenEvent={vi.fn()} />)

    await user.click(screen.getByRole('combobox', { name: 'Relationship' }))
    await user.click(await screen.findByRole('option', { name: 'Parent of' }))
    await user.click(screen.getByRole('combobox', { name: 'Other event' }))
    await user.click(await screen.findByRole('option', { name: /Battle of Helm's Deep/ }))
    await user.click(screen.getByRole('button', { name: /Add/ }))

    expect(apiMock.eventApi.addRelationship).toHaveBeenCalledWith(1, 'PARENT_OF', 3)
    expect(onChanged).toHaveBeenCalled()
  })

  it('offers every event except this one', async () => {
    const user = userEvent.setup()
    render(<EventRelationshipManager event={war} onChanged={vi.fn()} onOpenEvent={vi.fn()} />)

    await user.click(screen.getByRole('combobox', { name: 'Other event' }))
    expect(await screen.findByRole('option', { name: /Battle of Helm's Deep/ })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /War of the Ring/ })).not.toBeInTheDocument()
  })

  it('shows the server’s reason when a relationship is refused', async () => {
    const user = userEvent.setup()
    apiMock.eventApi.addRelationship.mockRejectedValue({
      response: { data: { message: 'That would create a loop of "Part of" relationships' } },
    })
    render(<EventRelationshipManager event={war} onChanged={vi.fn()} onOpenEvent={vi.fn()} />)

    await user.click(screen.getByRole('combobox', { name: 'Other event' }))
    await user.click(await screen.findByRole('option', { name: /Battle of Helm's Deep/ }))
    await user.click(screen.getByRole('button', { name: /Add/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('That would create a loop of "Part of" relationships')
  })
})
