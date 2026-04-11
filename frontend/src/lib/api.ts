import axios from 'axios'

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' },
})

export interface RelationshipDetail {
  relationshipId: number
  relatedCharacterId: number
  relatedCharacterName: string
  relationshipType: string
}

export interface Character {
  id: number
  seriesId: number
  firstName?: string
  middleName?: string
  lastName?: string
  title?: string
  age?: number
  biography?: string
  height?: string
  weight?: string
  gender?: string
  eyeColor?: string
  hairColor?: string
  relationships: RelationshipDetail[]
}

export interface CharacterRequest {
  seriesId?: number
  firstName?: string
  middleName?: string
  lastName?: string
  title?: string
  age?: number
  biography?: string
  height?: string
  weight?: string
  gender?: string
  eyeColor?: string
  hairColor?: string
}

export interface RelationshipRequest {
  targetCharacterId: number
  relationshipType: string
}

export type NavigationNextStep = 'BOOK_DIRECT' | 'BOOK_SELECT'

export interface SeriesNavigationInfo {
  seriesId: number
  title: string
  description?: string
  bookCount: number
  defaultBookId?: number
  nextStep: NavigationNextStep
}

export interface Series {
  id: number
  title: string
  description?: string
}

export interface SeriesRequest {
  title: string
  description?: string
}

export interface Book {
  id: number
  seriesId: number
  title: string
  description?: string
  orderNumber: number
}

export interface BookRequest {
  seriesId?: number
  title: string
  description?: string
  orderNumber: number
}

export interface Chapter {
  id: number
  bookId: number
  title: string
  description?: string
  orderNumber: number
}

export interface ChapterRequest {
  bookId: number
  title: string
  description?: string
  orderNumber: number
}

export type MentionSourceType = 'SERIES' | 'BOOK' | 'CHAPTER' | 'CHARACTER'

export interface MentionSuggestion {
  characterId: number
  displayName: string
  disambiguationLabel?: string
}

export interface MentionResolveRequest {
  sourceType: MentionSourceType
  sourceId: number
  description: string
}

export interface MentionPreviewRequest {
  sourceType: MentionSourceType
  sourceId: number
  description: string
}

export type RenderedMentionSegmentType = 'TEXT' | 'MENTION_LINK' | 'MENTION_MISSING'

export interface RenderedMentionSegment {
  type: RenderedMentionSegmentType
  text: string
  characterId?: number
  href?: string
}

export interface CharacterReferenceItem {
  sourceType: MentionSourceType
  sourceId: number
  sourceTitle: string
  excerpt?: string
}

export const characterApi = {
  getAll: (search?: string, seriesId?: number) =>
    api.get<Character[]>('/characters', {
      params: {
        ...(search ? { search } : {}),
        ...(seriesId ? { seriesId } : {}),
      },
    }),
  getById: (id: number) => api.get<Character>(`/characters/${id}`),
  getByBookId: (bookId: number) => api.get<Character[]>(`/characters/by-book/${bookId}`),
  create: (data: CharacterRequest) => api.post<Character>('/characters', data),
  update: (id: number, data: CharacterRequest) => api.put<Character>(`/characters/${id}`, data),
  delete: (id: number) => api.delete(`/characters/${id}`),
  addRelationship: (id: number, data: RelationshipRequest) =>
    api.post<Character>(`/characters/${id}/relationships`, data),
  removeRelationship: (relationshipId: number) =>
    api.delete(`/characters/relationships/${relationshipId}`),
  associateToBook: (characterId: number, bookId: number) =>
    api.post(`/characters/${characterId}/books/${bookId}`),
  removeFromBook: (characterId: number, bookId: number) =>
    api.delete(`/characters/${characterId}/books/${bookId}`),
  associateToChapter: (characterId: number, chapterId: number) =>
    api.post(`/characters/${characterId}/chapters/${chapterId}`),
  removeFromChapter: (characterId: number, chapterId: number) =>
    api.delete(`/characters/${characterId}/chapters/${chapterId}`),
  getCharacterReferences: (characterId: number) =>
    api.get<CharacterReferenceItem[]>(`/characters/${characterId}/references`),
}

export const seriesApi = {
  getAll: () => api.get<SeriesNavigationInfo[]>('/series'),
  getById: (id: number) => api.get<SeriesNavigationInfo>(`/series/${id}`),
  getCharacters: (seriesId: number) => api.get<Character[]>(`/series/${seriesId}/characters`),
  create: (data: SeriesRequest) => api.post<Series>('/series', data),
}

export const bookApi = {
  getBySeriesId: (seriesId: number) => api.get<Book[]>('/books', { params: { seriesId } }),
  getById: (id: number) => api.get<Book>(`/books/${id}`),
  create: (data: BookRequest) => api.post<Book>('/books', data),
  update: (id: number, data: BookRequest) => api.put<Book>(`/books/${id}`, data),
  delete: (id: number) => api.delete(`/books/${id}`),
}

export const chapterApi = {
  getByBookId: (bookId: number) => api.get<Chapter[]>('/chapters', { params: { bookId } }),
  getById: (id: number) => api.get<Chapter>(`/chapters/${id}`),
  create: (data: ChapterRequest) => api.post<Chapter>('/chapters', data),
  update: (id: number, data: ChapterRequest) => api.put<Chapter>(`/chapters/${id}`, data),
  delete: (id: number) => api.delete(`/chapters/${id}`),
}

export const mentionApi = {
  getSuggestions: (q?: string, limit = 10) =>
    api.get<MentionSuggestion[]>('/mentions/suggestions', {
      params: {
        ...(q ? { q } : {}),
        limit,
      },
    }),
  resolveDescriptionMentions: (payload: MentionResolveRequest) =>
    api.post('/descriptions/mentions/resolve', payload),
  previewDescriptionRender: (payload: MentionPreviewRequest) =>
    api.post<RenderedMentionSegment[]>('/descriptions/preview-render', payload),
  getCharacterReferences: (characterId: number) =>
    api.get<CharacterReferenceItem[]>(`/characters/${characterId}/references`),
}

/**
 * Extracts a human-readable error message from an Axios error.
 * Falls back to `fallback` when no structured message is available.
 */
export function extractApiError(err: unknown, fallback: string): string {
  if (err && typeof err === 'object' && 'response' in err) {
    const resp = (err as { response?: { data?: { message?: string } } }).response
    const msg = resp?.data?.message
    if (typeof msg === 'string' && msg.trim()) return msg
  }
  return fallback
}

export function isNotFoundApiError(err: unknown): boolean {
  if (!(err && typeof err === 'object' && 'response' in err)) {
    return false
  }

  const response = (err as { response?: { status?: number } }).response
  return response?.status === 404
}

export default api
