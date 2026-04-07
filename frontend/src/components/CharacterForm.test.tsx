import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { CharacterForm } from '@/components/CharacterForm'

const mentionApiMock = vi.hoisted(() => ({
  resolveDescriptionMentions: vi.fn(),
}))

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    mentionApi: mentionApiMock,
  }
})

describe('CharacterForm', () => {
  it('renders all character fields and maps submit payload', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()
    mentionApiMock.resolveDescriptionMentions.mockResolvedValue({ data: { mentionCount: 0, mentions: [] } })

    render(
      <CharacterForm
        character={{
          id: 10,
          seriesId: 5,
          firstName: 'Aria',
          middleName: 'Storm',
          lastName: 'Vale',
          title: 'Captain',
          age: 34,
          biography: 'Commander',
          height: '6ft',
          weight: '180',
          gender: 'Non-binary',
          eyeColor: 'Green',
          hairColor: 'Black',
          relationships: [],
        }}
        onSubmit={onSubmit}
        onCancel={() => {}}
      />,
    )

    expect(screen.getByLabelText(/title/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/first name/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/middle name/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/last name/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/age/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/^gender$/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/height/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/weight/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/eye color/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/hair color/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/biography/i)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /update character/i }))

    await waitFor(() => {
      expect(onSubmit).toHaveBeenCalledTimes(1)
      expect(onSubmit).toHaveBeenCalledWith({
        seriesId: 5,
        firstName: 'Aria',
        middleName: 'Storm',
        lastName: 'Vale',
        title: 'Captain',
        age: 34,
        biography: 'Commander',
        height: '6ft',
        weight: '180',
        gender: 'Non-binary',
        eyeColor: 'Green',
        hairColor: 'Black',
      })
    })
  })
})
