import { StoryLinkSections } from '@/components/chapter/StoryLinkSections'
import { chapterPageApi } from '@/lib/api'
import { useChapterPage } from '@/pages/chapter/chapterContext'

const DESCRIPTIONS = {
  characters: 'Who appears or is mentioned, and whose point of view the chapter is told from.',
  events: 'What happens here, is remembered, or is set up for later. Mark key events to show them on the overview.',
  locations: 'Where the chapter takes place, and places that come up. Mark key locations to show them on the overview.',
}

/** The chapter's characters, events and locations, and how each features in it. */
export function ChapterDetailsPage() {
  const { page, setPage } = useChapterPage()
  const chapterId = page.chapter.id

  return (
    <StoryLinkSections
      parentNoun="chapter"
      seriesId={page.series.id}
      characters={page.characters}
      events={page.events}
      locations={page.locations}
      descriptions={DESCRIPTIONS}
      onSave={async (kind, id, request) => setPage((await chapterPageApi.saveLink(chapterId, kind, id, request)).data)}
      onRemove={async (kind, id) => setPage((await chapterPageApi.removeLink(chapterId, kind, id)).data)}
    />
  )
}
