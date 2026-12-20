import { useEffect, useState } from 'react'
import type { ElementLookup } from '@/lib/api'
import { lookupElements } from '@/lib/elementLookup'

/**
 * The element with the id, for showing a mention of it: the element, null if it names nothing (id 0
 * never does), or undefined while it's being looked up or if it couldn't be.
 */
export function useElementLookup(id: number): ElementLookup | null | undefined {
  const [state, setState] = useState<{ id: number; element: ElementLookup | null | undefined }>({ id, element: undefined })

  useEffect(() => {
    if (!id) {
      return
    }
    let cancelled = false
    void lookupElements([id]).then((found) => {
      if (!cancelled) {
        setState({ id, element: found.has(id) ? (found.get(id) ?? null) : undefined })
      }
    })
    return () => {
      cancelled = true
    }
  }, [id])

  if (!id) {
    return null
  }
  return state.id === id ? state.element : undefined
}
