import type { EditorView } from '@tiptap/pm/view'

/** The ProseMirror view of a TipTap editor's editable element. */
export function editorView(dom: HTMLElement): EditorView {
  return (dom as HTMLElement & { editor: { view: EditorView } }).editor.view
}

/**
 * Types text into a TipTap editor as ProseMirror takes typing: each character goes through its text
 * input handlers, so input rules and suggestions see it. (user-event edits the DOM directly, which
 * ProseMirror redraws under it, losing characters.)
 */
export function typeInto(dom: HTMLElement, text: string): void {
  const view = editorView(dom)
  for (const char of text) {
    const { from, to } = view.state.selection
    const insert = () => view.state.tr.insertText(char, from, to)
    const handled = view.someProp('handleTextInput', (handle) => handle(view, from, to, char, insert))
    if (!handled) {
      view.dispatch(insert())
    }
  }
}

/** Pastes plain text into a TipTap editor, with the clipboard data a browser's paste event carries. */
export function pasteInto(dom: HTMLElement, text: string): void {
  const event = new Event('paste', { bubbles: true, cancelable: true })
  Object.defineProperty(event, 'clipboardData', {
    value: { types: ['text/plain'], getData: (type: string) => (type === 'text/plain' ? text : '') },
  })
  dom.dispatchEvent(event)
}
