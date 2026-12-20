import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { MentionText } from '@/components/MentionText'
import { notifyDataDeleted } from '@/lib/dataEvents'
import { forgetElementLookups } from '@/lib/elementLookup'

const apiMock = vi.hoisted(() => ({
  elementApi: { lookup: vi.fn() },
}))

vi.mock('@/lib/api', () => apiMock)

const ELEMENTS = [
  { id: 42, kind: 'CHARACTER', name: 'Aria Vale' },
  { id: 7, kind: 'LOCATION', name: 'Bree' },
]

function show(...texts: string[]) {
  return render(
    <MemoryRouter>
      {texts.map((text) => (
        <MentionText key={text} text={text} />
      ))}
    </MemoryRouter>,
  )
}

describe('MentionText', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    forgetElementLookups()
    apiMock.elementApi.lookup.mockImplementation(async (ids: number[]) => ({
      data: ELEMENTS.filter((element) => ids.includes(element.id)),
    }))
  })

  it('links each mention to its element, showing its text without braces', async () => {
    show('Raised by {{Aria Vale|42}}, known in {{the village|7}}.')

    expect(await screen.findByRole('link', { name: 'Aria Vale' })).toHaveAttribute('href', '/characters/42')
    expect(screen.getByRole('link', { name: 'the village' })).toHaveAttribute('href', '/locations?location=7')
    expect(screen.getByText(/Raised by/).textContent).toBe('Raised by Aria Vale, known in the village.')
  })

  it('keeps linking to the same element when the text shown changes', async () => {
    const { rerender } = show('{{Old Name|42}}')
    expect(await screen.findByRole('link', { name: 'Old Name' })).toHaveAttribute('href', '/characters/42')

    rerender(
      <MemoryRouter>
        <MentionText text="{{New Identity|42}}" />
      </MemoryRouter>,
    )
    expect(await screen.findByRole('link', { name: 'New Identity' })).toHaveAttribute('href', '/characters/42')
  })

  it('shows mentions of deleted elements struck through, and ones by name as written', async () => {
    show('{{Gone Inn|99}}, {{Lost|0}} and {{Somebody}}')

    await waitFor(() => expect(screen.getAllByTitle('Deleted')).toHaveLength(2))
    const gone = screen.getAllByTitle('Deleted')
    expect(gone.map((element) => element.textContent)).toEqual(['Gone Inn', 'Lost'])
    expect(gone[0]).toHaveClass('line-through')
    expect(screen.getByTitle('Not found')).toHaveTextContent('{{Somebody}}')
    expect(screen.queryByRole('link')).not.toBeInTheDocument()
    // Id 0 is never looked up.
    expect(apiMock.elementApi.lookup).toHaveBeenCalledWith([99])
  })

  it('looks up every description on the page in one request, and asks again after a delete', async () => {
    show('{{Aria Vale|42}}', 'At {{Bree|7}}', 'With {{Aria Vale|42}} again')

    await waitFor(() => expect(screen.getAllByRole('link')).toHaveLength(3))
    expect(apiMock.elementApi.lookup).toHaveBeenCalledTimes(1)
    expect(apiMock.elementApi.lookup).toHaveBeenCalledWith([42, 7])

    notifyDataDeleted()
    show('{{Bree|7}} once more')
    await waitFor(() => expect(apiMock.elementApi.lookup).toHaveBeenCalledTimes(2))
    expect(apiMock.elementApi.lookup).toHaveBeenLastCalledWith([7])
  })
})
