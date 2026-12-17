/**
 * A chapter outline: a flat list of items where depth gives the nesting. Stored as JSON
 * ([{ id, text, depth }]). Every operation keeps the list valid: the first item is at depth 0 and
 * no item is more than one level deeper than the item before it.
 */
export interface OutlineItem {
  id: string
  text: string
  depth: number
}

export const MAX_DEPTH = 8

export function newItemId(): string {
  return globalThis.crypto?.randomUUID?.() ?? `i${Date.now().toString(36)}${Math.random().toString(36).slice(2)}`
}

export function newItem(text = '', depth = 0): OutlineItem {
  return { id: newItemId(), text, depth }
}

/** Reads stored content; anything unreadable gives an empty outline rather than an error. */
export function parseOutline(content: string | null | undefined): OutlineItem[] {
  if (!content) return []
  try {
    const parsed: unknown = JSON.parse(content)
    if (!Array.isArray(parsed)) return []
    return normalize(
      parsed
        .filter((item): item is Record<string, unknown> => !!item && typeof item === 'object')
        .map((item) => ({
          id: typeof item.id === 'string' && item.id ? item.id : newItemId(),
          text: typeof item.text === 'string' ? item.text : '',
          depth: typeof item.depth === 'number' ? item.depth : 0,
        })),
    )
  } catch {
    return []
  }
}

export function serializeOutline(items: OutlineItem[]): string {
  return JSON.stringify(items.map(({ id, text, depth }) => ({ id, text, depth })))
}

/** Clamp depths so the list always describes a valid tree. */
export function normalize(items: OutlineItem[]): OutlineItem[] {
  let previous = -1
  return items.map((item) => {
    const depth = Math.max(0, Math.min(item.depth, previous + 1, MAX_DEPTH))
    previous = depth
    return depth === item.depth ? item : { ...item, depth }
  })
}

/** Index just past the item's subtree (its children, grandchildren and so on). */
export function subtreeEnd(items: OutlineItem[], index: number): number {
  let end = index + 1
  while (end < items.length && items[end].depth > items[index].depth) end++
  return end
}

/** Indent the item and its subtree one level, if there's an item above to nest under. */
export function indent(items: OutlineItem[], index: number): OutlineItem[] {
  if (index === 0 || items[index].depth > items[index - 1].depth || items[index].depth >= MAX_DEPTH) return items
  const end = subtreeEnd(items, index)
  return items.map((item, i) => (i >= index && i < end ? { ...item, depth: item.depth + 1 } : item))
}

/** Outdent the item and its subtree one level. */
export function outdent(items: OutlineItem[], index: number): OutlineItem[] {
  if (items[index].depth === 0) return items
  const end = subtreeEnd(items, index)
  return normalize(items.map((item, i) => (i >= index && i < end ? { ...item, depth: item.depth - 1 } : item)))
}

/** Move the item (with its subtree) above its previous sibling, or below its next one. */
export function moveSibling(items: OutlineItem[], index: number, direction: -1 | 1): OutlineItem[] {
  const depth = items[index].depth
  const end = subtreeEnd(items, index)
  if (direction === -1) {
    let previous = index - 1
    while (previous >= 0 && items[previous].depth > depth) previous--
    if (previous < 0 || items[previous].depth < depth) return items
    return [...items.slice(0, previous), ...items.slice(index, end), ...items.slice(previous, index), ...items.slice(end)]
  }
  if (end >= items.length || items[end].depth !== depth) return items
  const nextEnd = subtreeEnd(items, end)
  return [...items.slice(0, index), ...items.slice(end, nextEnd), ...items.slice(index, end), ...items.slice(nextEnd)]
}

/**
 * Move the item at `from` (with its subtree) so it sits just before the item at `to`, at that
 * item's depth; `to` equal to the list length moves it to the end at depth 0.
 * Dropping an item into its own subtree does nothing.
 */
export function moveTo(items: OutlineItem[], from: number, to: number): OutlineItem[] {
  const end = subtreeEnd(items, from)
  if (to >= from && to <= end) return items
  const block = items.slice(from, end)
  const targetDepth = to < items.length ? items[to].depth : 0
  const shift = targetDepth - block[0].depth
  const moved = block.map((item) => ({ ...item, depth: item.depth + shift }))
  const rest = [...items.slice(0, from), ...items.slice(end)]
  const insertAt = to > from ? to - block.length : to
  return normalize([...rest.slice(0, insertAt), ...moved, ...rest.slice(insertAt)])
}

/** The outline as indented plain text, one item per line: used for comparing versions. */
export function outlineToText(items: OutlineItem[]): string {
  return items.map((item) => `${'    '.repeat(item.depth)}• ${item.text}`).join('\n')
}

export function countOutlineWords(items: OutlineItem[]): number {
  return items.reduce((total, item) => total + countWords(item.text), 0)
}

export function countWords(text: string): number {
  return text.split(/\s+/).filter((token) => /[\p{L}\p{N}]/u.test(token)).length
}
