import { useState, type ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import type { Period } from '@/lib/api'
import type { AsOfPoint } from '@/lib/periods'
import { splitAsOf } from '@/lib/periods'

interface AsOfListProps<T> {
  items: T[]
  periodOf: (item: T) => Period | null | undefined
  /** The day being looked at; none shows everything. */
  point?: AsOfPoint
  /** Renders some of the items: called for those true then, those that can't be placed and those hidden. */
  render: (items: T[]) => ReactNode
  /** What the items are, for messages: "links", "relationships". */
  noun: string
}

/**
 * A list of relationships as of a day: those true then (and those always true), then under
 * "Can't tell" those that can't be placed, then a way to show those that aren't true then.
 */
export function AsOfList<T>({ items, periodOf, point, render, noun }: AsOfListProps<T>) {
  const [showHidden, setShowHidden] = useState(false)
  const { shown, cantTell, hidden } = splitAsOf(items, periodOf, point)

  if (!point) return <>{render(items)}</>

  return (
    <div className="space-y-3">
      {shown.length > 0 ? render(shown) : <p className="text-sm italic text-muted-foreground">No {noun} then.</p>}

      {cantTell.length > 0 && (
        <div className="space-y-1.5">
          <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">Can't tell</p>
          <p className="text-xs text-muted-foreground">An end has no date yet, or the period is on another series' timeline.</p>
          {render(cantTell)}
        </div>
      )}

      {hidden.length > 0 && (
        <div className="space-y-1.5">
          <Button variant="link" size="sm" className="h-auto p-0" aria-expanded={showHidden} onClick={() => setShowHidden(!showHidden)}>
            {showHidden ? `Hide the ${hidden.length} not true then` : `Show ${hidden.length} not true then`}
          </Button>
          {showHidden && <div className="opacity-70">{render(hidden)}</div>}
        </div>
      )}
    </div>
  )
}
