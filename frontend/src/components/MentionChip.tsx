import { useContext } from 'react'
import { NodeViewWrapper, type ReactNodeViewProps } from '@tiptap/react'
import { KINDS } from '@/lib/kinds'
import { ChipEditContext } from '@/lib/mentionDoc'
import { useElementLookup } from '@/lib/useElementLookup'
import { cn } from '@/lib/utils'

/**
 * A mention in the editor: its text, as a chip. Hovering or focusing it says what it points at, and
 * clicking it lets its text be changed. A chip for a deleted element is greyed and struck through.
 */
export function MentionChip({ node, updateAttributes }: ReactNodeViewProps) {
  const label = String(node.attrs.label ?? '')
  const element = useElementLookup(Number(node.attrs.id))
  const gone = element === null
  const shown = label || element?.name || (gone ? 'Deleted' : '…')
  const title = gone ? 'Deleted' : element ? `${KINDS[element.kind].label}: ${element.name}` : undefined
  const onEdit = useContext(ChipEditContext)

  return (
    <NodeViewWrapper as="span" className="mention-chip">
      <button
        type="button"
        contentEditable={false}
        title={title}
        data-element-id={node.attrs.id}
        onClick={() => onEdit?.({ label, name: element?.name ?? null, update: (next) => updateAttributes({ label: next }) })}
        className={cn(
          'mx-px rounded px-1 align-baseline text-[0.95em] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
          gone ? 'bg-muted text-muted-foreground line-through' : 'bg-primary/10 text-primary hover:bg-primary/20',
        )}
      >
        {shown}
      </button>
    </NodeViewWrapper>
  )
}
