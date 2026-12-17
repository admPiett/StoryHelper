import { EditorContent, useEditor, useEditorState } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import type { Editor } from '@tiptap/react'
import {
  Bold,
  Heading2,
  Heading3,
  Italic,
  List,
  ListOrdered,
  Minus,
  Quote,
  Redo2,
  Strikethrough,
  Underline,
  Undo2,
} from 'lucide-react'
import { cn } from '@/lib/utils'
import { countWords } from '@/lib/outline'

const extensions = [
  StarterKit.configure({
    heading: { levels: [2, 3] },
    code: false,
    codeBlock: false,
    link: false,
  }),
]

interface RichTextEditorProps {
  /** Initial HTML; remount (change the key) to load different content. */
  content: string
  onChange: (html: string) => void
  ariaLabel: string
}

/** The chapter text editor: a word processor with headings, lists, quotes and scene breaks. */
export function RichTextEditor({ content, onChange, ariaLabel }: RichTextEditorProps) {
  const editor = useEditor({
    extensions,
    content,
    immediatelyRender: true,
    editorProps: {
      attributes: {
        class: 'chapter-prose min-h-[60vh] px-8 py-6 focus:outline-none',
        'aria-label': ariaLabel,
        'aria-multiline': 'true',
        role: 'textbox',
      },
    },
    onUpdate: ({ editor: current }) => onChange(current.isEmpty ? '' : current.getHTML()),
  })

  const words = useEditorState({
    editor,
    selector: ({ editor: current }) => (current ? countWords(current.getText({ blockSeparator: '\n' })) : 0),
  })

  return (
    <div className="rounded-lg border bg-card">
      <Toolbar editor={editor} words={words ?? 0} />
      <EditorContent editor={editor} />
    </div>
  )
}

/** Read-only rendering of saved text, through the same schema so only editor formatting shows. */
export function RichTextView({ content }: { content: string }) {
  const editor = useEditor({
    extensions,
    content,
    editable: false,
    immediatelyRender: true,
    editorProps: { attributes: { class: 'chapter-prose px-2 py-2' } },
  })
  return <EditorContent editor={editor} />
}

interface ToolbarButtonProps {
  label: string
  shortcut?: string
  active?: boolean
  disabled?: boolean
  onClick: () => void
  children: React.ReactNode
}

function ToolbarButton({ label, shortcut, active, disabled, onClick, children }: ToolbarButtonProps) {
  return (
    <button
      type="button"
      title={shortcut ? `${label} (${shortcut})` : label}
      aria-label={label}
      aria-pressed={active}
      disabled={disabled}
      onMouseDown={(event) => event.preventDefault()}
      onClick={onClick}
      className={cn(
        'inline-flex h-8 w-8 items-center justify-center rounded-md text-muted-foreground transition-colors',
        'hover:bg-muted hover:text-foreground disabled:pointer-events-none disabled:opacity-40',
        active && 'bg-muted text-foreground',
      )}
    >
      {children}
    </button>
  )
}

function Toolbar({ editor, words }: { editor: Editor | null; words: number }) {
  const state = useEditorState({
    editor,
    selector: ({ editor: current }) =>
      current
        ? {
            bold: current.isActive('bold'),
            italic: current.isActive('italic'),
            underline: current.isActive('underline'),
            strike: current.isActive('strike'),
            h2: current.isActive('heading', { level: 2 }),
            h3: current.isActive('heading', { level: 3 }),
            quote: current.isActive('blockquote'),
            bullets: current.isActive('bulletList'),
            numbers: current.isActive('orderedList'),
            canUndo: current.can().undo(),
            canRedo: current.can().redo(),
          }
        : null,
  })
  if (!editor || !state) return null
  const chain = () => editor.chain().focus()
  const icon = 'h-4 w-4'

  return (
    <div
      role="toolbar"
      aria-label="Formatting"
      className="sticky top-0 z-10 flex flex-wrap items-center gap-0.5 rounded-t-lg border-b bg-card/95 px-2 py-1 backdrop-blur"
    >
      <ToolbarButton label="Bold" shortcut="Ctrl+B" active={state.bold} onClick={() => chain().toggleBold().run()}>
        <Bold className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Italic" shortcut="Ctrl+I" active={state.italic} onClick={() => chain().toggleItalic().run()}>
        <Italic className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Underline" shortcut="Ctrl+U" active={state.underline} onClick={() => chain().toggleUnderline().run()}>
        <Underline className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Strikethrough" active={state.strike} onClick={() => chain().toggleStrike().run()}>
        <Strikethrough className={icon} />
      </ToolbarButton>
      <span className="mx-1 h-5 w-px bg-border" aria-hidden="true" />
      <ToolbarButton label="Heading" active={state.h2} onClick={() => chain().toggleHeading({ level: 2 }).run()}>
        <Heading2 className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Subheading" active={state.h3} onClick={() => chain().toggleHeading({ level: 3 }).run()}>
        <Heading3 className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Quote" active={state.quote} onClick={() => chain().toggleBlockquote().run()}>
        <Quote className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Bulleted list" active={state.bullets} onClick={() => chain().toggleBulletList().run()}>
        <List className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Numbered list" active={state.numbers} onClick={() => chain().toggleOrderedList().run()}>
        <ListOrdered className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Scene break" onClick={() => chain().setHorizontalRule().run()}>
        <Minus className={icon} />
      </ToolbarButton>
      <span className="mx-1 h-5 w-px bg-border" aria-hidden="true" />
      <ToolbarButton label="Undo" shortcut="Ctrl+Z" disabled={!state.canUndo} onClick={() => chain().undo().run()}>
        <Undo2 className={icon} />
      </ToolbarButton>
      <ToolbarButton label="Redo" shortcut="Ctrl+Shift+Z" disabled={!state.canRedo} onClick={() => chain().redo().run()}>
        <Redo2 className={icon} />
      </ToolbarButton>
      <span className="ml-auto pr-2 text-xs tabular-nums text-muted-foreground" aria-live="polite">
        {words.toLocaleString()} {words === 1 ? 'word' : 'words'}
      </span>
    </div>
  )
}
