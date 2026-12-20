import axios from 'axios'
import { notifyDataDeleted } from '@/lib/dataEvents'
import { isNavigationWrite, notifyNavigationDataChanged } from '@/lib/navigationEvents'

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' },
})

// Let the navigation panel know when the series or books it lists have changed, and anything that
// keeps elements know when one may have been deleted.
api.interceptors.response.use((response) => {
  if (isNavigationWrite(response.config.method, response.config.url)) {
    notifyNavigationDataChanged()
  }
  if (response.config.method?.toLowerCase() === 'delete') {
    notifyDataDeleted()
  }
  return response
})

export interface RelationshipDetail {
  relationshipId: number
  relatedCharacterId: number
  relatedCharacterName: string
  relationshipType: string
  /** When the relationship is true; none means always. */
  period?: Period
  /** The series both characters are in: the timelines the period can be on. */
  sharedSeriesIds: number[]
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
  period?: PeriodRequest
}

/** A change to a character relationship: its type and period both replace what was there. */
export interface RelationshipChangeRequest {
  relationshipType: string
  period?: PeriodRequest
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
  /** The world the story takes place in: its history, peoples, places and powers. */
  setting?: string
}

/** A series with its description and setting, for its About page. */
export interface SeriesDetail {
  id: number
  title: string
  description?: string | null
  setting?: string | null
  createdAt: string
  updatedAt: string
}

export interface Book {
  id: number
  seriesId: number
  title: string
  description?: string
  purpose?: string | null
  orderNumber: number
}

export interface BookRequest {
  seriesId?: number
  title: string
  description?: string
  /** Omit to keep the current purpose; an empty string clears it. */
  purpose?: string
  orderNumber: number
}

export type LocationType = 'Inn' | 'House' | 'Building' | 'Farm' | 'Town' | 'City' | 'Region' | 'Country' | 'Island' | 'Mountain' | 'Landmass'

export interface LocationSummary {
  id: number
  name: string
  description?: string
  type: LocationType
}

export interface Location extends LocationSummary {
  seriesIds: number[]
  bookIds: number[]
  createdAt: string
  updatedAt: string
}

export interface LocationAssociationItem {
  id: number
  title: string
}

/** A location's parent or contained location, with the containment between them. */
export interface ContainedLocation extends LocationSummary {
  containmentId: number
  /** When the containment is true; none means always. */
  period?: Period
  /** The series both locations are in: the timelines the period can be on. */
  sharedSeriesIds: number[]
}

export interface LocationDetail extends LocationSummary {
  containedLocations: ContainedLocation[]
  parentLocations: ContainedLocation[]
  associatedSeries: LocationAssociationItem[]
  associatedBooks: LocationAssociationItem[]
  createdAt: string
  updatedAt: string
}

export interface LocationRequest {
  name: string
  description?: string
  type: LocationType
  seriesIds?: number[]
  bookIds?: number[]
}

export interface PaginatedResponse<T> {
  content: T[]
  pageNumber: number
  pageSize: number
  totalElements: number
  totalPages: number
  hasNext: boolean
  hasPrevious: boolean
}

// --- Events -----------------------------------------------------------------
// Named StoryEvent* so they don't shadow the browser's built-in Event type.

export type StoryEventType = 'War' | 'Battle' | 'Birth' | 'Death' | 'Beginning' | 'Ending' | 'Misc'

/**
 * A relationship as seen from one event; each directed kind has an opposite on the other event.
 * BEFORE/AFTER and SAME_TIME_AS also decide where events sit in the timeline order.
 */
export type StoryEventRelationKind =
  | 'BEFORE' | 'AFTER'
  | 'SAME_TIME_AS'
  | 'CAUSES' | 'CAUSED_BY'
  | 'PART_OF' | 'PARENT_OF'
  | 'RELATED_TO'

export interface StoryEventSummary {
  id: number
  name: string
  /**
   * Day numbers on the timeline of timelineSeriesId (day 0 is its first chapter that isn't a prelude).
   * Both are optional; undated events are placed by Before/After relationships.
   */
  startDay?: number | null
  endDay?: number | null
  timelineSeriesId?: number | null
  type: StoryEventType
}

export interface StoryEvent extends StoryEventSummary {
  description?: string
  seriesIds: number[]
  bookIds: number[]
  chapterIds: number[]
  characterIds: number[]
  locationIds: number[]
  createdAt: string
  updatedAt: string
}

export interface StoryEventLink {
  id: number
  title: string
  /** Series id for a book, book id for a chapter. */
  parentId?: number
}

export interface StoryEventRelationship {
  relationshipId: number
  kind: StoryEventRelationKind
  label: string
  relatedEvent: StoryEventSummary
}

export interface StoryEventDetail extends StoryEventSummary {
  description?: string
  associatedSeries: StoryEventLink[]
  associatedBooks: StoryEventLink[]
  associatedChapters: StoryEventLink[]
  relationships: StoryEventRelationship[]
  createdAt: string
  updatedAt: string
}

export interface StoryEventRequest {
  name: string
  description?: string
  startDay?: number
  endDay?: number
  /** Whose timeline the days are on; needed when the event is linked to more than one series. */
  timelineSeriesId?: number
  type: StoryEventType
  seriesIds: number[]
  bookIds: number[]
  chapterIds: number[]
}

export interface StoryEventListParams {
  page?: number
  size?: number
  seriesId?: number
  bookId?: number
  chapterId?: number
  characterId?: number
  locationId?: number
  type?: StoryEventType
  search?: string
}


export interface LocationListParams {
  page?: number
  size?: number
  seriesId?: number
  bookId?: number
  type?: LocationType
  search?: string
}

export interface LocationContainment {
  id: number
  parentLocationId: number
  childLocationId: number
  parentLocation: LocationSummary
  childLocation: LocationSummary
  createdAt: string
  period?: Period
  sharedSeriesIds: number[]
}

export interface LocationCycleCheck {
  wouldCreateCycle: boolean
  reason?: string
}

export interface Chapter {
  id: number
  bookId: number
  title: string
  description?: string
  purpose?: string | null
  orderNumber: number
  /** Day numbers on its series' timeline. */
  startDay?: number | null
  endDay?: number | null
}

export interface ChapterRequest {
  bookId: number
  title: string
  description?: string
  /** Omit to keep the current purpose; an empty string clears it. */
  purpose?: string
  orderNumber: number
}

// --- Story elements ---
// Characters, events, locations, objects and organizations are kinds of story element; lib/kinds.ts describes each kind.

export type ElementKind = 'CHARACTER' | 'EVENT' | 'LOCATION' | 'OBJECT' | 'ORGANIZATION'

/** An element as pickers list it. type is the kind's own classification (an object's category); characters have none. */
export interface ElementSummary {
  id: number
  kind: ElementKind
  name: string
  type?: string | null
  seriesIds: number[]
}

/** Every filter is optional and they combine; search matches part of the name. */
export interface ElementListParams {
  kind?: ElementKind
  seriesId?: number
  bookId?: number
  chapterId?: number
  search?: string
  page?: number
  size?: number
}

/**
 * An element in a chapter or book, with its role there (one of its kind's), key flag and notes.
 * Only events have days.
 */
export interface ElementLink {
  id: number
  kind: ElementKind
  name: string
  type?: string | null
  role: string
  important: boolean
  notes?: string | null
  startDay?: number | null
  endDay?: number | null
  timelineSeriesId?: number | null
}

// --- Chapter pages ---

export interface ChapterRef {
  id: number
  title: string
  orderNumber: number
}

/** updatedAt is null until something has been written. */
export interface ChapterDocumentSummary {
  wordCount: number
  updatedAt?: string | null
  versionCount: number
}

/** When a chapter happens. dayZero marks the series' first chapter that isn't a prelude: it is day 0. */
export interface ChapterTiming {
  prelude: boolean
  startDay?: number | null
  endDay?: number | null
  dayZero: boolean
}

export interface ChapterPage {
  chapter: Chapter & ChapterTiming & { createdAt: string; updatedAt: string }
  book: { id: number; title: string; orderNumber: number; seriesId: number }
  series: { id: number; title: string }
  chapterCount: number
  previousChapter?: ChapterRef | null
  nextChapter?: ChapterRef | null
  /** Every element in the chapter, grouped by kind. */
  elements: ElementLink[]
  outline: ChapterDocumentSummary
  text: ChapterDocumentSummary
}

export interface ChapterLinkRequest {
  role?: string
  important?: boolean
  notes?: string
}

/** Who a document belongs to, as it appears in the API path. */
export type DocumentOwner = 'chapters' | 'books'
/** Chapters have both; books have only an outline. */
export type DocumentKind = 'outline' | 'text'

export interface DocumentDraft {
  kind: 'OUTLINE' | 'TEXT'
  content: string
  wordCount: number
  updatedAt?: string | null
}

export interface DocumentVersionSummary {
  id: number
  versionNumber: number
  label?: string | null
  wordCount: number
  createdAt: string
}

export interface DocumentVersion extends DocumentVersionSummary {
  kind: 'OUTLINE' | 'TEXT'
  content: string
}

// --- Book pages ---

export interface BookRef {
  id: number
  title: string
  orderNumber: number
}

/** A chapter as its book's Chapters page lists it. textUpdatedAt is null until there's text. */
export interface BookChapterSummary extends ChapterTiming {
  id: number
  title: string
  description?: string | null
  purpose?: string | null
  orderNumber: number
  textWords: number
  textUpdatedAt?: string | null
  outlineWords: number
  povCharacters: string[]
}

export interface BookPage {
  book: {
    id: number
    seriesId: number
    title: string
    description?: string | null
    purpose?: string | null
    orderNumber: number
    createdAt: string
    updatedAt: string
  }
  series: { id: number; title: string }
  bookCount: number
  previousBook?: BookRef | null
  nextBook?: BookRef | null
  chapters: BookChapterSummary[]
  totalWords: number
  /** Every element in the book, grouped by kind. */
  elements: ElementLink[]
  outline: ChapterDocumentSummary
}

/** What a description belongs to: a series (its description or its setting), book or chapter, or an element of any kind. */
export type MentionSourceType = 'SERIES' | 'SERIES_SETTING' | 'BOOK' | 'CHAPTER' | ElementKind

/** An element a {{mention}} can name, with its kind and type to tell names that repeat apart. */
export interface MentionSuggestion {
  elementId: number
  kind: ElementKind
  name: string
  type?: string | null
}

export interface MentionResolveRequest {
  sourceType: MentionSourceType
  sourceId: number
  description: string
}

/** A description's mentions, checked: the description as it would be stored, with every mention's id. */
export interface MentionResolveResponse {
  description: string | null
  mentionCount: number
  mentions: { elementId: number; mentionText: string; startOffset: number; endOffset: number }[]
}

/** What a shown mention needs to link to an element. */
export interface ElementLookup {
  id: number
  kind: ElementKind
  name: string
}

/** A description that mentions an element. */
export interface MentionReference {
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
  updateRelationship: (relationshipId: number, data: RelationshipChangeRequest) =>
    api.put<Character>(`/characters/relationships/${relationshipId}`, data),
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
}

export const seriesApi = {
  getAll: () => api.get<SeriesNavigationInfo[]>('/series'),
  getById: (id: number) => api.get<SeriesNavigationInfo>(`/series/${id}`),
  getCharacters: (seriesId: number) => api.get<Character[]>(`/series/${seriesId}/characters`),
  create: (data: SeriesRequest) => api.post<Series>('/series', data),
  getDetails: (id: number) => api.get<SeriesDetail>(`/series/${id}/details`),
  /** Replaces the title, description and setting. */
  update: (id: number, data: SeriesRequest) => api.put<SeriesDetail>(`/series/${id}`, data),
}

export const bookApi = {
  getBySeriesId: (seriesId: number) => api.get<Book[]>('/books', { params: { seriesId } }),
  getById: (id: number) => api.get<Book>(`/books/${id}`),
  create: (data: BookRequest) => api.post<Book>('/books', data),
  update: (id: number, data: BookRequest) => api.put<Book>(`/books/${id}`, data),
  delete: (id: number) => api.delete(`/books/${id}`),
}

export const chapterPageApi = {
  getPage: (chapterId: number) => api.get<ChapterPage>(`/chapters/${chapterId}/page`),
  saveTiming: (chapterId: number, data: { prelude: boolean; startDay?: number | null; endDay?: number | null }) =>
    api.put<ChapterPage>(`/chapters/${chapterId}/timing`, data),
  /** Adds an element of any kind, or changes its role, key flag and notes in the chapter. */
  saveElement: (chapterId: number, elementId: number, data: ChapterLinkRequest) =>
    api.put<ChapterPage>(`/chapters/${chapterId}/elements/${elementId}`, data),
  removeElement: (chapterId: number, elementId: number) =>
    api.delete<ChapterPage>(`/chapters/${chapterId}/elements/${elementId}`),
}

/** The outline and text documents of a chapter, and the outline of a book. */
export const documentApi = {
  getDraft: (owner: DocumentOwner, ownerId: number, kind: DocumentKind) =>
    api.get<DocumentDraft>(`/${owner}/${ownerId}/documents/${kind}`),
  saveDraft: (owner: DocumentOwner, ownerId: number, kind: DocumentKind, content: string) =>
    api.put<DocumentDraft>(`/${owner}/${ownerId}/documents/${kind}`, { content }),
  getVersions: (owner: DocumentOwner, ownerId: number, kind: DocumentKind) =>
    api.get<DocumentVersionSummary[]>(`/${owner}/${ownerId}/documents/${kind}/versions`),
  getVersion: (owner: DocumentOwner, ownerId: number, kind: DocumentKind, versionId: number) =>
    api.get<DocumentVersion>(`/${owner}/${ownerId}/documents/${kind}/versions/${versionId}`),
  saveVersion: (owner: DocumentOwner, ownerId: number, kind: DocumentKind, content: string, label?: string) =>
    api.post<DocumentVersionSummary>(`/${owner}/${ownerId}/documents/${kind}/versions`, { content, label }),
  restoreVersion: (owner: DocumentOwner, ownerId: number, kind: DocumentKind, versionId: number) =>
    api.post<DocumentDraft>(`/${owner}/${ownerId}/documents/${kind}/versions/${versionId}/restore`),
}

export const bookPageApi = {
  getPage: (bookId: number) => api.get<BookPage>(`/books/${bookId}/page`),
  /** Adds an element of any kind, or changes its role, key flag and notes in the book. */
  saveElement: (bookId: number, elementId: number, data: ChapterLinkRequest) =>
    api.put<BookPage>(`/books/${bookId}/elements/${elementId}`, data),
  removeElement: (bookId: number, elementId: number) =>
    api.delete<BookPage>(`/books/${bookId}/elements/${elementId}`),
}

export const elementApi = {
  /** One page of elements, by name: 20 unless asked, at most 100. */
  getAll: (params?: ElementListParams) => api.get<PaginatedResponse<ElementSummary>>('/elements', { params }),
  /** Every element that matches, fetched a page at a time. */
  listAll: async (params?: Omit<ElementListParams, 'page' | 'size'>): Promise<ElementSummary[]> => {
    const all: ElementSummary[] = []
    for (let page = 0; ; page++) {
      const { data } = await api.get<PaginatedResponse<ElementSummary>>('/elements', { params: { ...params, page, size: 100 } })
      all.push(...data.content)
      if (!data.hasNext || data.content.length === 0) return all
    }
  },
  /** The elements with these ids (at most 200); ids that name nothing are left out. */
  lookup: (ids: number[]) => api.get<ElementLookup[]>('/elements/lookup', { params: { ids: ids.join(',') } }),
}

// --- Calendars ---

export interface CalendarMonth {
  name: string
  days: number
}

/** A date in a custom calendar; month and day count from 1. */
export interface CalendarDate {
  year: number
  month: number
  day: number
}

/**
 * A series' own calendar for reading its day numbers as dates. Every year has the same months; the
 * week is the list of weekday names. dayZero is the date of day 0, and dayZeroWeekday the index into
 * weekdays of the day of the week it falls on.
 */
export interface StoryCalendar {
  id: number
  seriesId: number
  name: string
  yearSuffix?: string | null
  months: CalendarMonth[]
  weekdays: string[]
  dayZero: CalendarDate
  dayZeroWeekday: number
  daysPerYear: number
}

export interface StoryCalendarRequest {
  name: string
  yearSuffix?: string
  months: CalendarMonth[]
  weekdays: string[]
  dayZero: CalendarDate
  dayZeroWeekday: number
}

/** A series has at most one calendar for now; the list leaves room for more. */
export const calendarApi = {
  getForSeries: (seriesId: number) => api.get<StoryCalendar[]>(`/series/${seriesId}/calendars`),
  create: (seriesId: number, data: StoryCalendarRequest) => api.post<StoryCalendar>(`/series/${seriesId}/calendars`, data),
  update: (id: number, data: StoryCalendarRequest) => api.put<StoryCalendar>(`/calendars/${id}`, data),
  delete: (id: number) => api.delete(`/calendars/${id}`),
}

export const chapterApi = {
  getByBookId: (bookId: number) => api.get<Chapter[]>('/chapters', { params: { bookId } }),
  getById: (id: number) => api.get<Chapter>(`/chapters/${id}`),
  create: (data: ChapterRequest) => api.post<Chapter>('/chapters', data),
  update: (id: number, data: ChapterRequest) => api.put<Chapter>(`/chapters/${id}`, data),
  delete: (id: number) => api.delete(`/chapters/${id}`),
}

export const locationApi = {
  getAll: (params?: LocationListParams) =>
    api.get<PaginatedResponse<Location>>('/locations', { params }),
  getById: (id: number) => api.get<LocationDetail>(`/locations/${id}`),
  create: (data: LocationRequest) => api.post<LocationDetail>('/locations', data),
  update: (id: number, data: LocationRequest) => api.put<LocationDetail>(`/locations/${id}`, data),
  delete: (id: number) => api.delete(`/locations/${id}`),
  getContained: (id: number, page = 0, size = 50) =>
    api.get<PaginatedResponse<ContainedLocation>>(`/locations/${id}/contained`, { params: { page, size } }),
  addContained: (parentId: number, childId: number, period?: PeriodRequest) =>
    api.post<LocationContainment>(`/locations/${parentId}/contained/${childId}`, period ? { period } : undefined),
  /** Removes every containment of the child in the parent, whatever their periods. */
  removeContained: (parentId: number, childId: number) =>
    api.delete(`/locations/${parentId}/contained/${childId}`),
  updateContainment: (containmentId: number, period?: PeriodRequest) =>
    api.put<LocationContainment>(`/locations/containment/${containmentId}`, { period }),
  removeContainment: (containmentId: number) => api.delete(`/locations/containment/${containmentId}`),
  wouldCreateCycle: (parentId: number, childId: number) =>
    api.get<LocationCycleCheck>(`/locations/${parentId}/would-create-cycle`, { params: { childId } }),
  addSeriesAssociation: (locationId: number, seriesId: number) =>
    api.post(`/locations/${locationId}/series/${seriesId}`),
  removeSeriesAssociation: (locationId: number, seriesId: number) =>
    api.delete(`/locations/${locationId}/series/${seriesId}`),
  addBookAssociation: (locationId: number, bookId: number) =>
    api.post(`/locations/${locationId}/books/${bookId}`),
  removeBookAssociation: (locationId: number, bookId: number) =>
    api.delete(`/locations/${locationId}/books/${bookId}`),
}

export const eventApi = {
  getAll: (params?: StoryEventListParams) =>
    api.get<PaginatedResponse<StoryEvent>>('/events', { params }),
  getById: (id: number) => api.get<StoryEventDetail>(`/events/${id}`),
  create: (data: StoryEventRequest) => api.post<StoryEventDetail>('/events', data),
  update: (id: number, data: StoryEventRequest) => api.put<StoryEventDetail>(`/events/${id}`, data),
  delete: (id: number) => api.delete(`/events/${id}`),
  /** "Event {kind} target", e.g. CAUSED_BY: the target causes this event. Returns this event's detail. */
  addRelationship: (id: number, kind: StoryEventRelationKind, targetEventId: number) =>
    api.post<StoryEventDetail>(`/events/${id}/relationships`, { kind, targetEventId }),
  removeRelationship: (relationshipId: number) => api.delete(`/events/relationships/${relationshipId}`),
}

// --- Objects ---

export type StoryObjectCategory =
  | 'WEAPON'
  | 'ARMOR'
  | 'JEWELRY'
  | 'ARTIFACT'
  | 'TOOL'
  | 'DOCUMENT'
  | 'CLOTHING'
  | 'VEHICLE'
  | 'ANIMAL'
  | 'OTHER'

/** How an object features in a chapter or book. */
export type ChapterObjectRole = 'APPEARS' | 'USED' | 'MENTIONED'

/** An object as listed. owners are the characters with the OWNER role. */
export interface StoryObject {
  id: number
  seriesId: number
  name: string
  category: StoryObjectCategory
  description?: string | null
  owners: string[]
  characterCount: number
  bookCount: number
  chapterCount: number
  createdAt: string
  updatedAt: string
}

export interface StoryObjectDetail {
  id: number
  seriesId: number
  seriesTitle: string
  name: string
  category: StoryObjectCategory
  description?: string | null
  books: { id: number; title: string; orderNumber: number; role: ChapterObjectRole; important: boolean; notes?: string | null }[]
  chapters: {
    id: number
    title: string
    orderNumber: number
    bookId: number
    bookTitle?: string | null
    bookOrderNumber?: number | null
    role: ChapterObjectRole
    important: boolean
    notes?: string | null
  }[]
  createdAt: string
  updatedAt: string
}

/**
 * The lists replace the current ones. Books and chapters already linked keep their role, key flag and
 * notes; a chapter brings its book. Links to characters, locations and events are made with linkApi.
 */
export interface StoryObjectRequest {
  seriesId: number
  name: string
  category: StoryObjectCategory
  description?: string
  bookIds: number[]
  chapterIds: number[]
}

export interface StoryObjectListParams {
  page?: number
  size?: number
  seriesId?: number
  bookId?: number
  chapterId?: number
  characterId?: number
  category?: StoryObjectCategory
  search?: string
}

export const objectApi = {
  getAll: (params?: StoryObjectListParams) =>
    api.get<PaginatedResponse<StoryObject>>('/objects', { params }),
  getById: (id: number) => api.get<StoryObjectDetail>(`/objects/${id}`),
  create: (data: StoryObjectRequest) => api.post<StoryObjectDetail>('/objects', data),
  update: (id: number, data: StoryObjectRequest) => api.put<StoryObjectDetail>(`/objects/${id}`, data),
  delete: (id: number) => api.delete(`/objects/${id}`),
}

// --- Organizations ---

export type OrganizationType =
  | 'ARMY'
  | 'GOVERNMENT'
  | 'RELIGIOUS_ORDER'
  | 'SCHOOL'
  | 'CLUB'
  | 'GUILD'
  | 'COMPANY'
  | 'NOBLE_HOUSE'
  | 'SECRET_SOCIETY'
  | 'COUNCIL'
  | 'TRIBE'
  | 'OTHER'

/** How an organization features in a chapter or book. */
export type ChapterOrganizationRole = 'MAJOR' | 'APPEARS' | 'MENTIONED'

/** An organization as listed. It can be in any number of series, or none. */
export interface Organization {
  id: number
  name: string
  type: OrganizationType
  description?: string | null
  seriesIds: number[]
  bookCount: number
  chapterCount: number
  createdAt: string
  updatedAt: string
}

export interface OrganizationDetail {
  id: number
  name: string
  type: OrganizationType
  description?: string | null
  series: { id: number; title: string }[]
  books: {
    id: number
    title: string
    orderNumber: number
    seriesId: number
    role: ChapterOrganizationRole
    important: boolean
    notes?: string | null
  }[]
  chapters: {
    id: number
    title: string
    orderNumber: number
    bookId: number
    bookTitle?: string | null
    bookOrderNumber?: number | null
    role: ChapterOrganizationRole
    important: boolean
    notes?: string | null
  }[]
  createdAt: string
  updatedAt: string
}

/**
 * The lists replace the current ones. Books and chapters already linked keep their role, key flag and
 * notes; a chapter brings its book, and a book its series. Its name must be free in each of its series
 * and books.
 */
export interface OrganizationRequest {
  name: string
  type: OrganizationType
  description?: string
  seriesIds: number[]
  bookIds: number[]
  chapterIds: number[]
}

export interface OrganizationListParams {
  page?: number
  size?: number
  seriesId?: number
  bookId?: number
  chapterId?: number
  type?: OrganizationType
  search?: string
}

export const organizationApi = {
  getAll: (params?: OrganizationListParams) =>
    api.get<PaginatedResponse<Organization>>('/organizations', { params }),
  getById: (id: number) => api.get<OrganizationDetail>(`/organizations/${id}`),
  create: (data: OrganizationRequest) => api.post<OrganizationDetail>('/organizations', data),
  update: (id: number, data: OrganizationRequest) => api.put<OrganizationDetail>(`/organizations/${id}`, data),
  delete: (id: number) => api.delete(`/organizations/${id}`),
}

export const mentionApi = {
  /** Elements whose names contain q; given the description's source, those in its own series come first. */
  getSuggestions: (q?: string, source?: { sourceType: MentionSourceType; sourceId?: number }) =>
    api.get<MentionSuggestion[]>('/mentions/suggestions', {
      params: {
        ...(q ? { q } : {}),
        ...(source?.sourceId ? { sourceType: source.sourceType, sourceId: source.sourceId } : {}),
      },
    }),
  /** Checks a description's mentions without saving it: 400 for a name that names nothing, 409 for several. */
  resolveDescriptionMentions: (payload: MentionResolveRequest) =>
    api.post<MentionResolveResponse>('/descriptions/mentions/resolve', payload),
}

// --- Links between elements ---

// --- Periods: when a relationship is true ---

export type BoundType = 'DAY' | 'EVENT' | 'CHAPTER'
/** Which end of an event or chapter a bound is tied to. */
export type BoundEdge = 'START' | 'END'

/**
 * One end of a period, as sent. DAY needs day; EVENT eventId; CHAPTER chapterId. edge defaults to the
 * period's own end (START for its start), offset to 0. A missing bound is open.
 */
export interface BoundRequest {
  type: BoundType
  day?: number
  eventId?: number
  chapterId?: number
  edge?: BoundEdge
  offset?: number
}

/** A period as sent. timelineSeriesId can be left out when the two share one series. No bounds means always. */
export interface PeriodRequest {
  timelineSeriesId?: number
  start?: BoundRequest
  end?: BoundRequest
}

/** One end of a period as stored, and the day it falls on now: none while its event or chapter has no days. */
export interface Bound {
  type: BoundType
  day?: number
  eventId?: number
  chapterId?: number
  /** The event's name or the chapter's title. */
  name?: string
  chapterNumber?: number
  bookTitle?: string
  edge?: BoundEdge
  offset?: number
  resolvedDay?: number
}

export interface Period {
  timelineSeriesId?: number | null
  start?: Bound
  end?: Bound
  /** Both ends fall on days and the end is earlier, as when what it follows has moved. */
  endsBeforeStart: boolean
}

// --- Links between elements ---

/** A link's role, notes and period. Without a role, the pair's default is used; without a period, it's always true. */
export interface LinkRequest {
  role?: string
  notes?: string
  period?: PeriodRequest
}

export interface NewLinkRequest extends LinkRequest {
  otherId: number
}

/**
 * A link seen from one element: the link's id, the element at the other end, the role, notes and
 * period. sharedSeriesIds are the series both are in: the timelines the period can be on.
 */
export interface LinkedElement {
  linkId: number
  id: number
  kind: ElementKind
  name: string
  type?: string | null
  role: string
  notes?: string | null
  period?: Period | null
  sharedSeriesIds: number[]
}

/**
 * Links are made, changed and read from either end, and two elements can be linked more than once;
 * each call returns the element's links.
 */
export const linkApi = {
  getAll: (elementId: number) => api.get<LinkedElement[]>(`/elements/${elementId}/links`),
  create: (elementId: number, data: NewLinkRequest) => api.post<LinkedElement[]>(`/elements/${elementId}/links`, data),
  update: (elementId: number, linkId: number, data: LinkRequest) =>
    api.put<LinkedElement[]>(`/elements/${elementId}/links/${linkId}`, data),
  remove: (elementId: number, linkId: number) => api.delete<LinkedElement[]>(`/elements/${elementId}/links/${linkId}`),
  /** The descriptions that mention the element. */
  getReferences: (elementId: number) => api.get<MentionReference[]>(`/elements/${elementId}/references`),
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
