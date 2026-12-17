import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { GripVertical, Plus, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import type { OutlineItem } from '@/lib/outline'
import { indent, moveSibling, moveTo, newItem, normalize, outdent, subtreeEnd } from '@/lib/outline'

interface OutlineEditorProps {
  /** Initial items; remount (change the key) to load different ones. */
  initialItems: OutlineItem[]
  onChange: (items: OutlineItem[]) => void
}

interface FocusRequest {
  id: string
  caret: number | 'end'
}

const INDENT_REM = 1.75

/**
 * Nested bullet outline. Enter starts a new beat (splitting the text at the cursor), Tab and
 * Shift+Tab nest and un-nest it with everything under it, Alt+↑/↓ moves it among its siblings,
 * Backspace on an empty beat removes it, and the handle drags a beat (with its children) elsewhere.
 */
export function OutlineEditor({ initialItems, onChange }: OutlineEditorProps) {
  const [items, setItems] = useState<OutlineItem[]>(() => (initialItems.length ? initialItems : [newItem()]))
  const [dragIndex, setDragIndex] = useState<number | null>(null)
  const [dropIndex, setDropIndex] = useState<number | null>(null)
  const inputs = useRef(new Map<string, HTMLTextAreaElement>())
  // Where the cursor should go after the next render (a new, moved or merged beat).
  const pendingFocus = useRef<FocusRequest | null>(null)
  const [focusTick, setFocusTick] = useState(0)
  const setFocusRequest = (request: FocusRequest) => {
    pendingFocus.current = request
    setFocusTick((tick) => tick + 1)
  }

  const update = (next: OutlineItem[], focus?: FocusRequest) => {
    setItems(next)
    onChange(next)
    if (focus) setFocusRequest(focus)
  }

  useLayoutEffect(() => {
    const request = pendingFocus.current
    if (!request) return
    pendingFocus.current = null
    const input = inputs.current.get(request.id)
    if (input) {
      input.focus()
      const caret = request.caret === 'end' ? input.value.length : request.caret
      input.setSelectionRange(caret, caret)
    }
  }, [focusTick])

  const handleKeyDown = (event: React.KeyboardEvent<HTMLTextAreaElement>, index: number) => {
    const item = items[index]
    const input = event.currentTarget
    const atStart = input.selectionStart === 0 && input.selectionEnd === 0
    const atEnd = input.selectionStart === input.value.length

    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      const before = input.value.slice(0, input.selectionStart)
      const after = input.value.slice(input.selectionEnd)
      // With children showing below, the new beat becomes the first child.
      const hasChildren = index + 1 < items.length && items[index + 1].depth > item.depth
      const created = newItem(after, hasChildren && after === '' ? item.depth + 1 : item.depth)
      const next = [...items]
      next[index] = { ...item, text: before }
      next.splice(index + 1, 0, created)
      update(normalize(next), { id: created.id, caret: 0 })
    } else if (event.key === 'Tab') {
      event.preventDefault()
      const caret = input.selectionStart
      const next = event.shiftKey ? outdent(items, index) : indent(items, index)
      if (next !== items) update(next, { id: item.id, caret })
    } else if (event.altKey && (event.key === 'ArrowUp' || event.key === 'ArrowDown')) {
      event.preventDefault()
      const next = moveSibling(items, index, event.key === 'ArrowUp' ? -1 : 1)
      if (next !== items) update(next, { id: item.id, caret: input.selectionStart })
    } else if (event.key === 'Backspace' && atStart && index > 0) {
      event.preventDefault()
      // Join this beat onto the end of the previous one.
      const previous = items[index - 1]
      const next = [...items]
      next[index - 1] = { ...previous, text: previous.text + item.text }
      next.splice(index, 1)
      update(normalize(next), { id: previous.id, caret: previous.text.length })
    } else if (event.key === 'ArrowUp' && atStart && index > 0) {
      event.preventDefault()
      setFocusRequest({ id: items[index - 1].id, caret: 'end' })
    } else if (event.key === 'ArrowDown' && atEnd && index < items.length - 1) {
      event.preventDefault()
      setFocusRequest({ id: items[index + 1].id, caret: 0 })
    }
  }

  const setText = (index: number, text: string) => {
    const next = [...items]
    next[index] = { ...items[index], text: text.replace(/\n/g, ' ') }
    update(next)
  }

  const remove = (index: number) => {
    // Removing a beat keeps its children, moved up a level.
    const end = subtreeEnd(items, index)
    const next = items
      .map((item, i) => (i > index && i < end ? { ...item, depth: item.depth - 1 } : item))
      .filter((_, i) => i !== index)
    const result = next.length ? normalize(next) : [newItem()]
    const focusTarget = result[Math.min(index, result.length - 1)]
    update(result, { id: focusTarget.id, caret: 'end' })
  }

  const append = () => {
    const created = newItem('', 0)
    update([...items, created], { id: created.id, caret: 0 })
  }

  const handleDrop = (to: number) => {
    if (dragIndex !== null) {
      const next = moveTo(items, dragIndex, to)
      if (next !== items) update(next)
    }
    setDragIndex(null)
    setDropIndex(null)
  }

  const isDraggedBlock = (index: number) =>
    dragIndex !== null && index >= dragIndex && index < subtreeEnd(items, dragIndex)

  return (
    <div className="rounded-lg border bg-card p-4">
      <ul aria-label="Outline" className="space-y-0.5">
        {items.map((item, index) => (
          <li
            key={item.id}
            className={cn(
              'group relative flex items-start gap-1 rounded-md pr-1',
              isDraggedBlock(index) && 'opacity-40',
              dropIndex === index && dragIndex !== null && 'before:absolute before:-top-px before:left-0 before:right-0 before:h-0.5 before:bg-primary',
            )}
            style={{ paddingLeft: `${item.depth * INDENT_REM}rem` }}
            onDragOver={(event) => {
              if (dragIndex === null) return
              event.preventDefault()
              setDropIndex(index)
            }}
            onDrop={(event) => {
              event.preventDefault()
              handleDrop(index)
            }}
          >
            <span
              draggable
              onDragStart={(event) => {
                event.dataTransfer.effectAllowed = 'move'
                event.dataTransfer.setData('text/plain', item.text)
                setDragIndex(index)
              }}
              onDragEnd={() => {
                setDragIndex(null)
                setDropIndex(null)
              }}
              className="mt-1.5 cursor-grab text-muted-foreground/40 opacity-0 transition-opacity group-hover:opacity-100 group-focus-within:opacity-100"
              title="Drag to move"
              aria-hidden="true"
            >
              <GripVertical className="h-4 w-4" />
            </span>
            <span
              className={cn(
                'mt-[0.7rem] h-1.5 w-1.5 shrink-0 rounded-full',
                item.depth === 0 ? 'bg-foreground' : 'bg-muted-foreground',
              )}
              aria-hidden="true"
            />
            <AutoGrowTextarea
              value={item.text}
              ref={(element) => {
                if (element) inputs.current.set(item.id, element)
                else inputs.current.delete(item.id)
              }}
              aria-label={`Outline item ${index + 1}, level ${item.depth + 1}`}
              placeholder={index === 0 && items.length === 1 ? 'Start outlining: one beat per line…' : ''}
              className={cn('ml-1.5', item.depth === 0 && 'font-medium')}
              onChange={(text) => setText(index, text)}
              onKeyDown={(event) => handleKeyDown(event, index)}
            />
            <button
              type="button"
              onClick={() => remove(index)}
              aria-label={`Remove outline item ${index + 1}`}
              className="mt-1 rounded p-0.5 text-muted-foreground opacity-0 transition-opacity hover:bg-muted hover:text-foreground focus:opacity-100 group-hover:opacity-100"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </li>
        ))}
      </ul>
      <div
        className={cn('mt-2 h-2 rounded', dropIndex === items.length && 'bg-primary/40')}
        onDragOver={(event) => {
          if (dragIndex === null) return
          event.preventDefault()
          setDropIndex(items.length)
        }}
        onDrop={(event) => {
          event.preventDefault()
          handleDrop(items.length)
        }}
      />
      <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
        <Button type="button" variant="ghost" size="sm" onClick={append}>
          <Plus className="mr-1 h-4 w-4" aria-hidden="true" /> Add beat
        </Button>
        <p className="text-xs text-muted-foreground">
          <kbd>Enter</kbd> new beat · <kbd>Tab</kbd>/<kbd>Shift+Tab</kbd> nest · <kbd>Alt+↑↓</kbd> move · drag the handle to
          reorder
        </p>
      </div>
    </div>
  )
}

interface AutoGrowTextareaProps {
  value: string
  onChange: (value: string) => void
  onKeyDown: (event: React.KeyboardEvent<HTMLTextAreaElement>) => void
  placeholder?: string
  className?: string
  'aria-label': string
  ref: (element: HTMLTextAreaElement | null) => void
}

/** A one-line-at-a-time textarea that grows with its text, so long beats wrap instead of scrolling. */
function AutoGrowTextarea({ value, onChange, onKeyDown, placeholder, className, ref, ...rest }: AutoGrowTextareaProps) {
  const local = useRef<HTMLTextAreaElement | null>(null)
  useEffect(() => {
    const element = local.current
    if (!element) return
    element.style.height = 'auto'
    element.style.height = `${element.scrollHeight}px`
  }, [value])
  return (
    <textarea
      {...rest}
      ref={(element) => {
        local.current = element
        ref(element)
      }}
      rows={1}
      value={value}
      placeholder={placeholder}
      onChange={(event) => onChange(event.target.value)}
      onKeyDown={onKeyDown}
      className={cn(
        'min-w-0 flex-1 resize-none overflow-hidden bg-transparent py-1 text-sm leading-6 outline-none',
        'rounded-sm focus-visible:bg-muted/40 placeholder:text-muted-foreground',
        className,
      )}
    />
  )
}
