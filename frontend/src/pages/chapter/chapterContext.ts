import { useOutletContext } from 'react-router-dom'
import type { ChapterPage } from '@/lib/api'

export interface ChapterOutletContext {
  page: ChapterPage
  setPage: (page: ChapterPage) => void
  reload: () => Promise<void>
}

/** The chapter loaded by ChapterLayout, for its tab pages. */
export function useChapterPage(): ChapterOutletContext {
  return useOutletContext<ChapterOutletContext>()
}

/** Tab path segments, in order: '' is the overview. */
export const CHAPTER_TABS = [
  { segment: '', label: 'Overview' },
  { segment: 'details', label: 'Details' },
  { segment: 'outline', label: 'Outline' },
  { segment: 'write', label: 'Write' },
] as const

export function chapterPath(chapterId: number, segment = ''): string {
  return segment ? `/chapter/${chapterId}/${segment}` : `/chapter/${chapterId}`
}
