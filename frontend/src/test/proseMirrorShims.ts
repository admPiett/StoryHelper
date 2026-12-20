/**
 * jsdom has no layout, and ProseMirror asks for it when the cursor moves or the mouse is pressed.
 * Loaded for every test by setup.ts: every form's description field is a TipTap editor.
 */
const rect = (): DOMRect => ({ x: 0, y: 0, top: 0, left: 0, right: 0, bottom: 0, width: 0, height: 0, toJSON: () => ({}) }) as DOMRect
const rects = (): DOMRectList => {
  const list = [] as unknown as DOMRectList & DOMRect[]
  Object.defineProperty(list, 'item', { value: () => null })
  return list
}

if (!Range.prototype.getClientRects) {
  Range.prototype.getClientRects = rects
}
if (!Range.prototype.getBoundingClientRect) {
  Range.prototype.getBoundingClientRect = rect
}
if (!document.elementFromPoint) {
  document.elementFromPoint = () => null
}

export {}
