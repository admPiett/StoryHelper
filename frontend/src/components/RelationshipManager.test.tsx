import '@/test/radixSelectShims'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { RelationshipManager } from '@/components/RelationshipManager'
import { clearCalendarCache } from '@/hooks/useCalendars'
import type { Character } from '@/lib/api'

const toastMock = vi.hoisted(() => Object.assign(vi.fn(), { error: vi.fn(), success: vi.fn() }))
vi.mock('sonner', () => ({ toast: toastMock }))

const apiMock = vi.hoisted(() => ({
  characterApi: { addRelationship: vi.fn(), updateRelationship: vi.fn(), removeRelationship: vi.fn() },
  eventApi: { getAll: vi.fn() },
  bookApi: { getBySeriesId: vi.fn() },
  chapterApi: { getByBookId: vi.fn() },
  calendarApi: { getForSeries: vi.fn() },
  seriesApi: { getAll: vi.fn() },
}))

vi.mock('@/lib/api', () => ({ ...apiMock, extractApiError: (_: unknown, fallback: string) => fallback }))

const frodo: Character = { id: 2, seriesId: 1, firstName: 'Frodo', relationships: [] }

function bilbo(relationships: Character['relationships']): Character {
  return { id: 1, seriesId: 1, firstName: 'Bilbo', relationships }
}

const guardianUntilDay10 = {
  relationshipId: 40,
  relatedCharacterId: 2,
  relatedCharacterName: 'Frodo',
  relationshipType: 'guardian of',
  sharedSeriesIds: [1],
  period: { timelineSeriesId: 1, end: { type: 'DAY' as const, day: 10, resolvedDay: 10 }, endsBeforeStart: false },
}
const guardianAlways = { ...guardianUntilDay10, relationshipId: 41, period: undefined }

describe('RelationshipManager', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    clearCalendarCache()
    apiMock.calendarApi.getForSeries.mockResolvedValue({ data: [] })
    apiMock.eventApi.getAll.mockResolvedValue({ data: { content: [], hasNext: false } })
    apiMock.bookApi.getBySeriesId.mockResolvedValue({ data: [] })
  })

  it('shows each relationship with when it is true, and saves a period with the type unchanged', async () => {
    const user = userEvent.setup()
    const onUpdated = vi.fn()
    const updated = bilbo([guardianUntilDay10, { ...guardianAlways, period: { timelineSeriesId: 1, start: { type: 'DAY' as const, day: 11, resolvedDay: 11 }, endsBeforeStart: false } }])
    apiMock.characterApi.updateRelationship.mockResolvedValue({ data: updated })

    render(<RelationshipManager character={bilbo([guardianUntilDay10, guardianAlways])} allCharacters={[frodo]} onUpdated={onUpdated} />)

    const rows = within(screen.getByRole('list', { name: 'Relationships' })).getAllByRole('listitem')
    expect(rows).toHaveLength(2)
    expect(within(rows[0]).getByText('Until day 10')).toBeInTheDocument()
    expect(within(rows[1]).getByText('Always')).toBeInTheDocument()

    await user.click(within(rows[1]).getByRole('button', { name: 'Set when Bilbo is guardian of Frodo' }))
    const editor = within(rows[1]).getByRole('group', { name: 'Period' })
    await user.selectOptions(within(editor).getByLabelText('From'), 'DAY')
    await user.type(within(editor).getByLabelText('From day day number'), '11')
    await user.click(within(editor).getByRole('button', { name: 'Save period' }))

    expect(apiMock.characterApi.updateRelationship).toHaveBeenCalledWith(41, {
      relationshipType: 'guardian of',
      period: { timelineSeriesId: 1, start: { type: 'DAY', day: 11 }, end: undefined },
    })
    expect(onUpdated).toHaveBeenCalledWith(updated)
    expect(within(rows[1]).queryByRole('group', { name: 'Period' })).not.toBeInTheDocument()
  })

  it('keeps the editor open and says why when a period is refused', async () => {
    const user = userEvent.setup()
    apiMock.characterApi.updateRelationship.mockRejectedValue(new Error('400'))

    render(<RelationshipManager character={bilbo([guardianUntilDay10])} allCharacters={[frodo]} onUpdated={vi.fn()} />)

    await user.click(screen.getByRole('button', { name: 'Change when Bilbo is guardian of Frodo' }))
    const editor = screen.getByRole('group', { name: 'Period' })
    await user.selectOptions(within(editor).getByLabelText('From'), 'DAY')
    await user.type(within(editor).getByLabelText('From day day number'), '3')
    await user.click(within(editor).getByRole('button', { name: 'Save period' }))

    expect(toastMock.error).toHaveBeenCalledWith("Couldn't save when Frodo is related")
    expect(screen.getByRole('group', { name: 'Period' })).toBeInTheDocument()
  })
})
