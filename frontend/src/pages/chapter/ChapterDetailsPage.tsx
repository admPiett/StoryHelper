import { StoryLinkSections } from '@/components/chapter/StoryLinkSections'
import { chapterPageApi } from '@/lib/api'
import { useChapterPage } from '@/pages/chapter/chapterContext'

/** The elements in the chapter, a section for each kind, and how each one features in it. */
export function ChapterDetailsPage() {
  const { page, setPage } = useChapterPage()
  const chapterId = page.chapter.id

  return (
    <StoryLinkSections
      parent="chapter"
      seriesId={page.series.id}
      elements={page.elements}
      onSave={async (id, request) => setPage((await chapterPageApi.saveElement(chapterId, id, request)).data)}
      onRemove={async (id) => setPage((await chapterPageApi.removeElement(chapterId, id)).data)}
    />
  )
}
