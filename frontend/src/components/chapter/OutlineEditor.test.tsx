import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { OutlineEditor } from '@/components/chapter/OutlineEditor'
import type { OutlineItem } from '@/lib/outline'

const lastItems = (onChange: ReturnType<typeof vi.fn>) =>
  (onChange.mock.calls.at(-1)?.[0] as OutlineItem[]).map((item) => `${'-'.repeat(item.depth)}${item.text}`)

describe('OutlineEditor', () => {
  it('builds a nested outline from the keyboard', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<OutlineEditor initialItems={[]} onChange={onChange} />)

    await user.click(screen.getByLabelText('Outline item 1, level 1'))
    await user.keyboard('Frodo wakes{Enter}Gandalf explains{Tab}{Enter}Bilbo{Enter}{Shift>}{Tab}{/Shift}The Council')

    expect(lastItems(onChange)).toEqual(['Frodo wakes', '-Gandalf explains', '-Bilbo', 'The Council'])
    // The cursor follows the new beat.
    expect(screen.getByLabelText('Outline item 4, level 1')).toHaveFocus()
  })

  it('splits a beat at the cursor, joins with Backspace and moves with Alt+arrows', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(
      <OutlineEditor
        initialItems={[
          { id: 'a', text: 'Arrive', depth: 0 },
          { id: 'b', text: 'Council', depth: 0 },
        ]}
        onChange={onChange}
      />,
    )

    const council = screen.getByLabelText('Outline item 2, level 1')
    await user.click(council)
    await user.keyboard('{Alt>}{ArrowUp}{/Alt}')
    expect(lastItems(onChange)).toEqual(['Council', 'Arrive'])

    const arrive = screen.getByDisplayValue('Arrive') as HTMLTextAreaElement
    await user.click(arrive)
    arrive.setSelectionRange(0, 0)
    await user.keyboard('{Backspace}')
    expect(lastItems(onChange)).toEqual(['CouncilArrive'])

    const merged = screen.getByDisplayValue('CouncilArrive') as HTMLTextAreaElement
    merged.setSelectionRange(7, 7)
    await user.keyboard('{Enter}')
    expect(lastItems(onChange)).toEqual(['Council', 'Arrive'])
  })

  it('removing a beat keeps its children', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(
      <OutlineEditor
        initialItems={[
          { id: 'a', text: 'Arrive', depth: 0 },
          { id: 'b', text: 'Gandalf', depth: 1 },
        ]}
        onChange={onChange}
      />,
    )
    await user.click(screen.getByRole('button', { name: 'Remove outline item 1' }))
    expect(lastItems(onChange)).toEqual(['Gandalf'])
  })
})
