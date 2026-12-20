import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { MentionInput } from '@/components/MentionInput'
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

describe('MentionInput', () => {
  it('suggests elements of every kind, says what each is, and inserts the chosen one with its id', async () => {
    const user = userEvent.setup()
    mentionApiMock.getSuggestions.mockResolvedValue({
      data: [{ elementId: 1, kind: 'LOCATION', name: 'Aria Vale', type: 'Building' }],
    })

    const onChange = vi.fn()

    function Wrapper() {
      const [value, setValue] = useState('')
      return (
        <MentionInput
          id="description"
          value={value}
          onChange={(next) => {
            setValue(next)
            onChange(next)
          }}
          sourceType="SERIES"
          sourceId={7}
        />
      )
    }

    render(<Wrapper />)

    const textbox = screen.getByRole('textbox')
    await user.click(textbox)
    await user.paste('{{Ar')

    await waitFor(() => {
      expect(mentionApiMock.getSuggestions).toHaveBeenCalledWith('Ar', { sourceType: 'SERIES', sourceId: 7 })
      expect(screen.getByText(/aria vale/i)).toBeInTheDocument()
    })
    expect(screen.getByText('Location · Building')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /^\{\{Aria Vale\}\}/ }))

    expect(onChange).toHaveBeenLastCalledWith('{{Aria Vale|1}}')
  })
})
