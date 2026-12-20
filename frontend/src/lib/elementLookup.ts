import { elementApi, type ElementLookup } from '@/lib/api'
import { DATA_DELETED } from '@/lib/dataEvents'

const LIMIT = 200

/** Elements looked up so far: null for an id that names nothing. */
const known = new Map<number, ElementLookup | null>()
/** Ids being looked up, with the request that will answer them. */
const inFlight = new Map<number, Promise<void>>()
/** The ids asked for at this moment, to be sent together. */
let batch: { ids: Set<number>; request: Promise<void> } | null = null

// A deleted element may be one that's kept.
window.addEventListener(DATA_DELETED, () => forgetElementLookups())

/** Forgets every element looked up, so the next lookup asks again. */
export function forgetElementLookups(): void {
  known.clear()
}

async function fetchElements(ids: number[]): Promise<void> {
  try {
    for (let start = 0; start < ids.length; start += LIMIT) {
      const chunk = ids.slice(start, start + LIMIT)
      const { data } = await elementApi.lookup(chunk)
      const found = new Map(data.map((element) => [element.id, element]))
      chunk.forEach((id) => known.set(id, found.get(id) ?? null))
    }
  } catch {
    // Left unknown: shown as plain text, and asked again next time.
  } finally {
    ids.forEach((id) => inFlight.delete(id))
  }
}

/**
 * The elements with these ids: each one found, null for an id that names nothing, and no entry for
 * one that couldn't be looked up. Lookups asked for at the same moment, such as by every description
 * on a page, go in one request. Answers are kept until something is deleted.
 */
export async function lookupElements(ids: number[]): Promise<Map<number, ElementLookup | null>> {
  for (const id of ids) {
    if (known.has(id) || inFlight.has(id)) {
      continue
    }
    if (!batch) {
      const waiting = new Set<number>()
      const request = Promise.resolve().then(() => {
        batch = null
        return fetchElements([...waiting])
      })
      batch = { ids: waiting, request }
    }
    batch.ids.add(id)
    inFlight.set(id, batch.request)
  }
  await Promise.all(ids.flatMap((id) => inFlight.get(id) ?? []))
  const result = new Map<number, ElementLookup | null>()
  ids.forEach((id) => {
    if (known.has(id)) {
      result.set(id, known.get(id) ?? null)
    }
  })
  return result
}
