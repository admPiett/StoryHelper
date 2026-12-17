import { RichTextEditor } from '@/components/chapter/RichTextEditor'
import { DocumentWorkspace } from '@/components/chapter/DocumentWorkspace'
import { useStoryDocument } from '@/hooks/useStoryDocument'
import { useChapterPage } from '@/pages/chapter/chapterContext'

/** Write the chapter itself. */
export function ChapterWritePage() {
  const { page } = useChapterPage()
  const chapterId = page.chapter.id
  const document = useStoryDocument('chapters', chapterId, 'text')

  return (
    <DocumentWorkspace
      title="Write"
      hint="The chapter itself. Changes save as you go; save a version when you reach a draft worth keeping."
      document={document}
    >
      <RichTextEditor
        key={document.revision}
        content={document.content ?? ''}
        onChange={document.setContent}
        ariaLabel={`Text of ${page.chapter.title}`}
      />
    </DocumentWorkspace>
  )
}
