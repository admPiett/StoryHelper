import { useMemo } from 'react'
import { OutlineEditor } from '@/components/chapter/OutlineEditor'
import { DocumentWorkspace } from '@/components/chapter/DocumentWorkspace'
import { useStoryDocument } from '@/hooks/useStoryDocument'
import { parseOutline, serializeOutline } from '@/lib/outline'
import { useBookPage } from '@/pages/book/bookContext'

/** Plan the book as nested beats: acts, arcs, turning points. */
export function BookOutlinePage() {
  const { page } = useBookPage()
  const document = useStoryDocument('books', page.book.id, 'outline')
  // Parsed only when the draft is replaced (load, restore); the editor owns the items in between.
  // eslint-disable-next-line react-hooks/exhaustive-deps -- revision marks a replaced draft
  const initialItems = useMemo(() => parseOutline(document.content), [document.revision])

  return (
    <DocumentWorkspace
      title="Outline"
      hint="Your plan for the book: acts, arcs and turning points. Changes save as you go."
      document={document}
    >
      <OutlineEditor
        key={document.revision}
        initialItems={initialItems}
        onChange={(items) => document.setContent(serializeOutline(items))}
      />
    </DocumentWorkspace>
  )
}
