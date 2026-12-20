import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AllSelection } from '@tiptap/pm/state'
import { MentionEditor } from '@/components/MentionEditor'
import { forgetElementLookups } from '@/lib/elementLookup'
import { editorView, pasteInto, typeInto } from '@/test/editorInput'

const apiMock = vi.hoisted(() => ({
  mentionApi: { getSuggestions: vi.fn(), resolveDescriptionMentions: vi.fn() },
  elementApi: { lookup: vi.fn() },
}))

vi.mock('@/lib/api', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/lib/api')>()), ...apiMock }))

const ELEMENTS = [
  { id: 1, kind: 'LOCATION', name: 'Aria Vale' },
  { id: 2, kind: 'CHARACTER', name: 'Aragorn II Elessar' },
]

function Field({ initial = '', onChange }: { initial?: string; onChange: (value: string) => void }) {
  const [value, setValue] = useState(initial)
  return (
    <>
      <label htmlFor="description">Description</label>
      <MentionEditor
        id="description"
        value={value}
        onChange={(next) => {
          setValue(next)
          onChange(next)
        }}
        sourceType="SERIES"
        sourceId={7}
      />
    </>
  )
}

describe('MentionEditor', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    forgetElementLookups()
    apiMock.elementApi.lookup.mockImplementation(async (ids: number[]) => ({
      data: ELEMENTS.filter((element) => ids.includes(element.id)),
    }))
    apiMock.mentionApi.getSuggestions.mockResolvedValue({
      data: [
        { elementId: 1, kind: 'LOCATION', name: 'Aria Vale', type: 'Building' },
        { elementId: 2, kind: 'CHARACTER', name: 'Aragorn II Elessar' },
      ],
    })
  })

  it('suggests elements after {{ and puts in a chip for the one chosen', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<Field onChange={onChange} />)

    const editor = screen.getByRole('textbox', { name: 'Description' })
    await user.click(editor)
    act(() => typeInto(editor, 'Met {{Ar'))

    expect(await screen.findByRole('option', { name: /Aria Vale/ })).toBeInTheDocument()
    expect(apiMock.mentionApi.getSuggestions).toHaveBeenLastCalledWith('Ar', { sourceType: 'SERIES', sourceId: 7 })
    expect(screen.getByText('Location · Building')).toBeInTheDocument()

    await user.click(screen.getByRole('option', { name: /Aragorn/ }))

    await waitFor(() => expect(onChange).toHaveBeenLastCalledWith('Met {{Aragorn II Elessar|2}} '))
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(await screen.findByRole('button', { name: 'Aragorn II Elessar' })).toHaveAttribute('title', 'Character: Aragorn II Elessar')
  })

  it('chooses a suggestion with the keyboard, and Escape closes the list', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<Field onChange={onChange} />)
    const editor = screen.getByRole('textbox', { name: 'Description' })
    await user.click(editor)

    act(() => typeInto(editor, '{{Ar'))
    expect(await screen.findByRole('option', { name: /Aria Vale/ })).toHaveAttribute('aria-selected', 'true')
    await user.keyboard('{ArrowDown}')
    expect(screen.getByRole('option', { name: /Aragorn/ })).toHaveAttribute('aria-selected', 'true')
    expect(editor).toHaveAttribute('aria-activedescendant', screen.getByRole('option', { name: /Aragorn/ }).id)
    await user.keyboard('{Enter}')
    await waitFor(() => expect(onChange).toHaveBeenLastCalledWith('{{Aragorn II Elessar|2}} '))

    act(() => typeInto(editor, 'and {{Ar'))
    expect(await screen.findByRole('listbox')).toBeInTheDocument()
    await user.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('listbox')).not.toBeInTheDocument())
    expect(onChange).toHaveBeenLastCalledWith('{{Aragorn II Elessar|2}} and {{Ar')
  })

  it('shows saved mentions as chips, deleted ones struck through, and gives back the same text', async () => {
    const onChange = vi.fn()
    const text = 'Line one, {{the Vale|1}}\n\nNext {{Gone Inn|99}} and {{Lost|0}} by {{Someone}}'
    render(<Field initial={text} onChange={onChange} />)
    const editor = screen.getByRole('textbox', { name: 'Description' })

    expect(await screen.findByRole('button', { name: 'the Vale' })).toHaveAttribute('title', 'Location: Aria Vale')
    await waitFor(() => expect(screen.getByRole('button', { name: 'Gone Inn' })).toHaveAttribute('title', 'Deleted'))
    expect(screen.getByRole('button', { name: 'Gone Inn' })).toHaveClass('line-through')
    expect(screen.getByRole('button', { name: 'Lost' })).toHaveAttribute('title', 'Deleted')
    expect(editor).toHaveTextContent('by {{Someone}}')

    act(() => {
      ;(editor as HTMLElement & { editor: { commands: { focus: (at: string) => void } } }).editor.commands.focus('end')
      typeInto(editor, '!')
    })
    expect(onChange).toHaveBeenLastCalledWith(`${text}!`)
  })

  it('lets a chip show its own text, and puts the name back when that is cleared', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<Field initial="Born in {{Aria Vale|1}}." onChange={onChange} />)

    await user.click(await screen.findByRole('button', { name: 'Aria Vale' }))
    const text = await screen.findByLabelText('Text shown for Aria Vale')
    expect(text).toHaveValue('Aria Vale')
    await user.clear(text)
    // {{ types one {.
    await user.type(text, 'the {{{{Vale}}')
    await user.click(screen.getByRole('button', { name: 'Done' }))
    expect(onChange).toHaveBeenLastCalledWith('Born in {{the Vale|1}}.')
    expect(screen.queryByRole('group', { name: 'Mention text' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'the Vale' }))
    await user.clear(await screen.findByLabelText('Text shown for Aria Vale'))
    await user.keyboard('{Enter}')
    expect(onChange).toHaveBeenLastCalledWith('Born in {{Aria Vale|1}}.')
  })

  it('removes a whole chip with Backspace', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<Field initial="At {{Aria Vale|1}}" onChange={onChange} />)
    const editor = screen.getByRole('textbox', { name: 'Description' })
    await screen.findByRole('button', { name: 'Aria Vale' })

    await user.click(editor)
    act(() => (editor as HTMLElement & { editor: { commands: { focus: (at: string) => void } } }).editor.commands.focus('end'))
    await user.keyboard('{Backspace}')

    expect(onChange).toHaveBeenLastCalledWith('At ')
    expect(screen.queryByRole('button', { name: 'Aria Vale' })).not.toBeInTheDocument()
  })

  it('turns a mention typed in full into a chip when it names one element', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    apiMock.mentionApi.resolveDescriptionMentions.mockImplementation(async ({ description }: { description: string }) => {
      if (description === '{{Aria Vale}}') {
        return { data: { description: '{{Aria Vale|1}}', mentionCount: 1, mentions: [{ elementId: 1, mentionText: 'Aria Vale', startOffset: 0, endOffset: 15 }] } }
      }
      throw new Error('Nothing is called that')
    })
    render(<Field onChange={onChange} />)
    const editor = screen.getByRole('textbox', { name: 'Description' })
    await user.click(editor)

    act(() => typeInto(editor, 'Off to {{Aria Vale}} and {{Nowhere}}'))

    expect(await screen.findByRole('button', { name: 'Aria Vale' })).toBeInTheDocument()
    expect(apiMock.mentionApi.resolveDescriptionMentions).toHaveBeenCalledWith({ sourceType: 'SERIES', sourceId: 7, description: '{{Aria Vale}}' })
    await waitFor(() => expect(onChange).toHaveBeenLastCalledWith('Off to {{Aria Vale|1}} and {{Nowhere}}'))
  })

  it('turns pasted mentions into chips', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()
    render(<Field onChange={onChange} />)
    const editor = screen.getByRole('textbox', { name: 'Description' })
    await user.click(editor)

    act(() => pasteInto(editor, 'See {{the Vale|1}}\nand {{Aragorn II Elessar|2}}'))

    expect(await screen.findByRole('button', { name: 'the Vale' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Aragorn II Elessar' })).toBeInTheDocument()
    expect(onChange).toHaveBeenLastCalledWith('See {{the Vale|1}}\nand {{Aragorn II Elessar|2}}')
  })

  it('shows a new value set from outside', async () => {
    function Reset() {
      const [value, setValue] = useState('Old')
      return (
        <>
          <button type="button" onClick={() => setValue('New {{Aria Vale|1}}')}>
            Reset
          </button>
          <MentionEditor value={value} onChange={setValue} sourceType="SERIES" />
        </>
      )
    }
    const user = userEvent.setup()
    render(<Reset />)
    expect(screen.getByRole('textbox')).toHaveTextContent('Old')

    await user.click(screen.getByRole('button', { name: 'Reset' }))

    expect(await screen.findByRole('button', { name: 'Aria Vale' })).toBeInTheDocument()
    expect(screen.getByRole('textbox')).toHaveTextContent('New Aria Vale')
  })

  it('copies chips as {{text|id}}, one line per paragraph', async () => {
    const text = 'See {{the Vale|1}}\nand {{Aragorn II Elessar|2}}'
    render(<Field initial={text} onChange={vi.fn()} />)
    await screen.findByRole('button', { name: 'the Vale' })

    const view = editorView(screen.getByRole('textbox', { name: 'Description' }))
    act(() => {
      view.dispatch(view.state.tr.setSelection(new AllSelection(view.state.doc)))
    })
    const copied = view.someProp('clipboardTextSerializer', (serialize) =>
      serialize(view.state.selection.content(), view),
    )
    expect(copied).toBe(text)
  })
})
