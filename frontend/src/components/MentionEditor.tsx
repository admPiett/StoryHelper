import { useEffect, useId, useRef, useState } from 'react'
import { EditorContent, Extension, InputRule, ReactNodeViewRenderer, useEditor, type Editor } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import Mention, { type MentionNodeAttrs } from '@tiptap/extension-mention'
import { Placeholder } from '@tiptap/extensions'
import { Slice } from '@tiptap/pm/model'
import type { SuggestionProps } from '@tiptap/suggestion'
import { extractApiError, mentionApi, type MentionSourceType, type MentionSuggestion } from '@/lib/api'
import { KINDS, typeLabel } from '@/lib/kinds'
import { buildMentionToken } from '@/lib/mentions'
import { ChipEditContext, cleanMentionText, findMentionTrigger, mentionTextToDoc, type ChipEdit } from '@/lib/mentionDoc'
import { MentionChip } from '@/components/MentionChip'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { cn } from '@/lib/utils'

interface MentionEditorProps {
  /** The id a field's label points at with htmlFor. */
  id?: string
  /** The description as stored, with each mention as {{text|id}}. */
  value: string
  onChange: (value: string) => void
  sourceType: MentionSourceType
  sourceId?: number
  placeholder?: string
  className?: string
}

const BOX =
  'mention-editor block min-h-[80px] w-full whitespace-pre-wrap break-words rounded-md border border-input bg-background px-3 py-2 text-base ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 md:text-sm'

/** "Location · Town": what a suggestion is, so names that repeat can be told apart. */
function describeSuggestion(suggestion: MentionSuggestion): string {
  return [KINDS[suggestion.kind].label, typeLabel(suggestion.kind, suggestion.type)].filter(Boolean).join(' · ')
}

/** The first place the text is in the editor's document, if it's there. */
function findText(editor: Editor, text: string): number | null {
  let found: number | null = null
  editor.state.doc.descendants((node, pos) => {
    if (found === null && node.isText) {
      const index = node.text?.indexOf(text) ?? -1
      if (index >= 0) {
        found = pos + index
      }
    }
    return found === null
  })
  return found
}

/**
 * A description field that shows each mention as a chip, keeping the element's id out of sight.
 * Typing {{ suggests elements to mention, those in the description's own series first; Up, Down and
 * Enter choose one. Clicking a chip changes the text it shows. A mention typed in full, {{Name}},
 * becomes a chip when it names one element.
 */
export function MentionEditor({ id, value, onChange, sourceType, sourceId, placeholder, className }: MentionEditorProps) {
  const baseId = useId()
  const listId = `${baseId}-suggestions`
  const [open, setOpen] = useState<{ pick: (item: MentionSuggestion) => void } | null>(null)
  const [items, setItems] = useState<MentionSuggestion[]>([])
  const [active, setActive] = useState(0)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [editing, setEditing] = useState<ChipEdit | null>(null)
  const [draft, setDraft] = useState('')

  // The editor's callbacks are made once; they read what they need from the latest render here.
  const latest = useRef({ onChange, sourceType, sourceId, items, active, open })
  useEffect(() => {
    latest.current = { onChange, sourceType, sourceId, items, active, open }
  })
  const emitted = useRef(value)
  const requests = useRef(0)
  const lastQuery = useRef<string | null>(null)
  const editorRef = useRef<Editor | null>(null)

  const loadSuggestions = (query: string) => {
    const request = ++requests.current
    setIsLoading(true)
    setError(null)
    const { sourceType: type, sourceId: source } = latest.current
    Promise.resolve()
      .then(() => mentionApi.getSuggestions(query, { sourceType: type, sourceId: source }))
      .then((response) => {
        if (request === requests.current) {
          setItems(response.data)
          setActive(0)
        }
      })
      .catch((err: unknown) => {
        if (request === requests.current) {
          setItems([])
          setError(extractApiError(err, 'Failed to load mention suggestions'))
        }
      })
      .finally(() => {
        if (request === requests.current) {
          setIsLoading(false)
        }
      })
  }

  const showSuggestions = (props: SuggestionProps<unknown, MentionNodeAttrs>) => {
    setOpen({ pick: (item) => props.command({ id: String(item.elementId), label: item.name }) })
    if (props.query !== lastQuery.current) {
      lastQuery.current = props.query
      loadSuggestions(props.query)
    }
  }

  const hideSuggestions = () => {
    requests.current++
    lastQuery.current = null
    setOpen(null)
    setItems([])
    setIsLoading(false)
  }

  const chooseWithKeys = (event: KeyboardEvent): boolean => {
    const { items: shown, active: current, open: list } = latest.current
    if (!list || !shown.length) {
      return false
    }
    if (event.key === 'ArrowDown') {
      setActive((current + 1) % shown.length)
      return true
    }
    if (event.key === 'ArrowUp') {
      setActive((current - 1 + shown.length) % shown.length)
      return true
    }
    if (event.key === 'Enter' || event.key === 'Tab') {
      list.pick(shown[current])
      return true
    }
    return false
  }

  // {{Name}} typed in full: when saving would find one element for it, it becomes that element's chip.
  const resolveTyped = (raw: string) => {
    const { sourceType: type, sourceId: source } = latest.current
    Promise.resolve()
      .then(() => mentionApi.resolveDescriptionMentions({ sourceType: type, sourceId: source ?? 0, description: raw }))
      .then(({ data }) => {
        const current = editorRef.current
        const mention = data.mentions.length === 1 ? data.mentions[0] : undefined
        const from = current && mention ? findText(current, raw) : null
        if (current && mention && from !== null) {
          current
            .chain()
            .insertContentAt(
              { from, to: from + raw.length },
              { type: 'mention', attrs: { id: String(mention.elementId), label: cleanMentionText(raw) } },
            )
            .run()
        }
      })
      .catch(() => {
        // Left as text: saving says what's wrong with it.
      })
  }

  const editor = useEditor({
    immediatelyRender: true,
    extensions: [
      StarterKit.configure({
        blockquote: false,
        bold: false,
        bulletList: false,
        code: false,
        codeBlock: false,
        heading: false,
        horizontalRule: false,
        italic: false,
        link: false,
        listItem: false,
        listKeymap: false,
        orderedList: false,
        strike: false,
        underline: false,
      }),
      Placeholder.configure({ placeholder: placeholder ?? '' }),
      Mention.extend({
        addNodeView() {
          return ReactNodeViewRenderer(MentionChip)
        },
      }).configure({
        deleteTriggerWithBackspace: true,
        renderText: ({ node }) => buildMentionToken(String(node.attrs.label ?? ''), Number(node.attrs.id)),
        suggestion: {
          char: '{{',
          allowSpaces: true,
          allowedPrefixes: null,
          findSuggestionMatch: ({ $position }) => {
            const before = $position.nodeBefore
            const text = before?.isText ? before.text : undefined
            const trigger = text ? findMentionTrigger(text) : null
            if (!text || !trigger) {
              return null
            }
            const from = $position.pos - text.length + trigger.start
            return { range: { from, to: $position.pos }, query: trigger.query, text: text.slice(trigger.start) }
          },
          items: () => [],
          render: () => ({
            onStart: showSuggestions,
            onUpdate: showSuggestions,
            onKeyDown: ({ event }) => chooseWithKeys(event),
            onExit: hideSuggestions,
          }),
        },
      }),
      // The callbacks here read refs only when ProseMirror calls them, after rendering; TipTap needs
      // them when the editor is made.
      // eslint-disable-next-line react-hooks/refs
      Extension.create({
        name: 'typedMention',
        addInputRules() {
          return [
            new InputRule({
              find: /\{\{([^{}|]+)\}\}$/,
              handler: ({ match }) => {
                // Leaves the text as typed; the chip replaces it once the element is found.
                resolveTyped(match[0])
              },
            }),
          ]
        },
      }),
    ],
    content: mentionTextToDoc(value),
    coreExtensionOptions: { clipboardTextSerializer: { blockSeparator: '\n' } },
    editorProps: {
      attributes: {
        class: cn(BOX, className),
        role: 'textbox',
        'aria-multiline': 'true',
        ...(placeholder ? { 'aria-placeholder': placeholder } : {}),
      },
      // Pasted text with {{text|id}} in it gets chips.
      clipboardTextParser: (text, _context, _plain, view) =>
        Slice.maxOpen(view.state.schema.nodeFromJSON(mentionTextToDoc(text)).content),
    },
    onUpdate: ({ editor: current }) => {
      const text = current.getText({ blockSeparator: '\n' })
      emitted.current = text
      latest.current.onChange(text)
    },
  })
  useEffect(() => {
    editorRef.current = editor
  }, [editor])

  // A value set from outside, such as a form being reset, replaces what the editor holds.
  useEffect(() => {
    if (editor && value !== emitted.current) {
      emitted.current = value
      editor.commands.setContent(mentionTextToDoc(value), { emitUpdate: false })
    }
  }, [editor, value])

  // The field's label names the editor, and clicking it puts the cursor there.
  useEffect(() => {
    if (!editor || !id) {
      return
    }
    const label = Array.from(document.getElementsByTagName('label')).find((element) => element.htmlFor === id)
    if (!label) {
      return
    }
    if (!label.id) {
      label.id = `${id}-label`
    }
    editor.view.dom.setAttribute('aria-labelledby', label.id)
    const focus = () => editor.commands.focus()
    label.addEventListener('click', focus)
    return () => label.removeEventListener('click', focus)
  }, [editor, id])

  // A screen reader hears the suggestion that Enter would choose.
  useEffect(() => {
    const dom = editor?.view.dom
    if (!dom) {
      return
    }
    if (open && items.length) {
      dom.setAttribute('aria-controls', listId)
      dom.setAttribute('aria-activedescendant', `${listId}-${active}`)
    } else {
      dom.removeAttribute('aria-controls')
      dom.removeAttribute('aria-activedescendant')
    }
  }, [editor, open, items, active, listId])

  const startChipEdit = (edit: ChipEdit) => {
    setEditing(edit)
    setDraft(edit.label)
  }

  const saveChip = () => {
    if (editing) {
      const text = cleanMentionText(draft)
      editing.update(text || editing.name || editing.label)
      setEditing(null)
      editor?.commands.focus()
    }
  }

  return (
    <div className="space-y-2">
      <ChipEditContext.Provider value={startChipEdit}>
        <EditorContent editor={editor} />
      </ChipEditContext.Provider>

      {open && (
        <div className="rounded-md border bg-background p-2 text-sm">
          {isLoading && <p className="text-muted-foreground">Loading suggestions...</p>}
          {!isLoading && !items.length && !error && <p className="text-muted-foreground">Nothing with that name yet.</p>}
          {error && <p className="text-destructive">{error}</p>}

          {!isLoading && items.length > 0 && (
            <div id={listId} className="space-y-1" role="listbox" aria-label="Mention suggestions">
              {items.map((item, index) => (
                <div
                  key={item.elementId}
                  id={`${listId}-${index}`}
                  role="option"
                  aria-selected={index === active}
                  // Keep the cursor in the editor.
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => open.pick(item)}
                  className={cn(
                    'cursor-pointer rounded px-2 py-1',
                    index === active ? 'bg-accent text-accent-foreground' : 'hover:bg-accent/50',
                  )}
                >
                  <span>{item.name}</span>
                  <span className="ml-2 text-xs text-muted-foreground">{describeSuggestion(item)}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {editing && (
        <div role="group" aria-label="Mention text" className="flex flex-wrap items-end gap-2 rounded-md border bg-background p-2 text-sm">
          <div className="min-w-48 grow space-y-1">
            <Label htmlFor={`${baseId}-chip`}>Text shown{editing.name ? ` for ${editing.name}` : ''}</Label>
            <Input
              id={`${baseId}-chip`}
              value={draft}
              autoFocus
              onChange={(event) => setDraft(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter') {
                  event.preventDefault()
                  saveChip()
                } else if (event.key === 'Escape') {
                  event.preventDefault()
                  setEditing(null)
                }
              }}
            />
            <p className="text-xs text-muted-foreground">Leave it empty to show the name.</p>
          </div>
          <Button type="button" size="sm" onClick={saveChip}>
            Done
          </Button>
          <Button type="button" size="sm" variant="ghost" onClick={() => setEditing(null)}>
            Cancel
          </Button>
        </div>
      )}
    </div>
  )
}
