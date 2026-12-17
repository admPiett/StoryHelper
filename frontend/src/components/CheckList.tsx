import { useId, useState } from 'react'
import { Input } from '@/components/ui/input'
import { cn } from '@/lib/utils'

export interface CheckListItem {
  id: number
  label: string
  /** Shown after the label in muted text, e.g. the character's series. */
  hint?: string
}

interface CheckListProps {
  /** Accessible name for the group, e.g. "Characters". */
  label: string
  items: CheckListItem[]
  selected: ReadonlySet<number>
  onToggle: (id: number, checked: boolean) => void
  emptyText: string
  className?: string
}

const FILTER_THRESHOLD = 8

/** A scrollable list of checkboxes, with a filter box once the list gets long. */
export function CheckList({ label, items, selected, onToggle, emptyText, className }: CheckListProps) {
  const [filter, setFilter] = useState('')
  const filterId = useId()
  const needle = filter.trim().toLowerCase()
  const visible = needle
    ? items.filter((item) => `${item.label} ${item.hint ?? ''}`.toLowerCase().includes(needle))
    : items

  return (
    <div className={cn('space-y-2', className)}>
      {items.length > FILTER_THRESHOLD && (
        <Input
          id={filterId}
          aria-label={`Filter ${label.toLowerCase()}`}
          placeholder={`Filter ${label.toLowerCase()}…`}
          value={filter}
          onChange={(event) => setFilter(event.target.value)}
          className="h-8"
        />
      )}
      {items.length === 0 ? (
        <p className="text-xs text-muted-foreground">{emptyText}</p>
      ) : (
        <ul role="group" aria-label={label} className="max-h-40 overflow-y-auto rounded-md border p-1">
          {visible.map((item) => (
            <li key={item.id}>
              <label className="flex cursor-pointer items-center gap-2 rounded px-2 py-1 text-sm hover:bg-accent">
                <input
                  type="checkbox"
                  className="h-4 w-4 shrink-0 accent-primary"
                  checked={selected.has(item.id)}
                  onChange={(event) => onToggle(item.id, event.target.checked)}
                />
                <span className="truncate">{item.label}</span>
                {item.hint && <span className="ml-auto shrink-0 truncate text-xs text-muted-foreground">{item.hint}</span>}
              </label>
            </li>
          ))}
          {visible.length === 0 && <li className="px-2 py-1 text-xs text-muted-foreground">No matches.</li>}
        </ul>
      )}
    </div>
  )
}
