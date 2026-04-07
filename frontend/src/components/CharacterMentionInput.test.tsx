import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { CharacterMentionInput } from '@/components/CharacterMentionInput'
import { useState } from 'react'

const mentionApiMock = vi.hoisted(() => ({
  getSuggestions: vi.fn(),
}))

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    mentionApi: mentionApiMock,
  }
})

describe('CharacterMentionInput', () => {
  it('opens type-ahead on trigger and inserts selected suggestion', async () => {
    const user = userEvent.setup()
    mentionApiMock.getSuggestions.mockResolvedValue({
      data: [{ characterId: 1, displayName: 'Aria Vale', disambiguationLabel: 'ID 1' }],
    })

    const onChange = vi.fn()

    function Wrapper() {
      const [value, setValue] = useState('')
      return (
        <CharacterMentionInput
          id="description"
          value={value}
          onChange={(next) => {
            setValue(next)
            onChange(next)
          }}
          sourceType="SERIES"
        />
      )
    }

    render(<Wrapper />)

    const textbox = screen.getByRole('textbox')
    await user.click(textbox)
    await user.paste('{{Ar')

    await waitFor(() => {
      expect(mentionApiMock.getSuggestions).toHaveBeenCalled()
      expect(screen.getByText(/aria vale/i)).toBeInTheDocument()
    })

    await user.click(screen.getByRole('button', { name: /aria vale/i }))

    expect(onChange).toHaveBeenLastCalledWith('{{Aria Vale}}')
  })
})
