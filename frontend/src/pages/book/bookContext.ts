import { useOutletContext } from 'react-router-dom'
import type { BookPage } from '@/lib/api'

export interface BookOutletContext {
  page: BookPage
  setPage: (page: BookPage) => void
  reload: () => Promise<void>
}

/** The book loaded by BookLayout, for its tab pages. */
export function useBookPage(): BookOutletContext {
  return useOutletContext<BookOutletContext>()
}

/** Tab path segments, in order: '' is the overview. */
export const BOOK_TABS = [
  { segment: '', label: 'Overview' },
  { segment: 'details', label: 'Details' },
  { segment: 'outline', label: 'Outline' },
  { segment: 'chapters', label: 'Chapters' },
] as const

export function bookPath(bookId: number, segment = ''): string {
  return segment ? `/book/${bookId}/${segment}` : `/book/${bookId}`
}
