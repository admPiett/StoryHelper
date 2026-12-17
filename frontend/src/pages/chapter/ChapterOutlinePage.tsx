import { useMemo } from 'react'
import { OutlineEditor } from '@/components/chapter/OutlineEditor'
import { DocumentWorkspace } from '@/components/chapter/DocumentWorkspace'
import { useStoryDocument } from '@/hooks/useStoryDocument'
import { parseOutline, serializeOutline } from '@/lib/outline'
import { useChapterPage } from '@/pages/chapter/chapterContext'

/** Plan the chapter as nested beats. */
export function ChapterOutlinePage() {
  const { page } = useChapterPage()
  const chapterId = page.chapter.id
  const document = useStoryDocument('chapters', chapterId, 'outline')
  // Parsed only when the draft is replaced (load, restore); the editor owns the items in between.
  // eslint-disable-next-line react-hooks/exhaustive-deps -- revision marks a replaced draft
  const initialItems = useMemo(() => parseOutline(document.content), [document.revision])

  return (
    <DocumentWorkspace
      title="Outline"
      hint="Your plan for the chapter, beat by beat. Changes save as you go."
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
