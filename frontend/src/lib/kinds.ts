import type { LucideIcon } from 'lucide-react'
import { CalendarRange, Eye, Landmark, MapPin, Package, Users } from 'lucide-react'
import type { ElementKind, ElementLink, StoryCalendar } from '@/lib/api'
import { formatDays } from '@/lib/calendar'
import { buildCharacterDetailPath } from '@/lib/characterRoutes'
import { EVENT_TYPES } from '@/lib/events'
import { LOCATION_TYPES } from '@/lib/locations'
import { OBJECT_CATEGORIES } from '@/lib/objects'
import { ORGANIZATION_TYPES } from '@/lib/organizations'

/**
 * The kinds of story element, as the shared screens show them. The chapter and book pages (their
 * Details sections, overview cards and pickers) are built from this list: a new kind added here needs
 * no changes to them. The backend's ElementKind holds the same kinds, with the rules it enforces.
 */

export interface RoleOption<T extends string = string> {
  value: T
  label: string
}

/** Where elements are shown with their role and notes: on a chapter's pages or a book's. */
export type ElementParent = 'chapter' | 'book'

/** An overview card: the elements of one kind that matter most in a chapter or book. */
export interface Highlight {
  title: string
  icon: LucideIcon
  empty: string
  picks: (element: ElementLink) => boolean
  /** Whether each item shows its role: not when the card is for a single role. */
  showsRole: boolean
}

export interface KindDefinition {
  kind: ElementKind
  /** "Character". */
  label: string
  /** "Characters", as a section title. */
  plural: string
  /** "character", as in "Choose a character…". */
  noun: string
  icon: LucideIcon
  /** The element's own page. */
  path: (id: number) => string
  /** The kind's types with their labels, in the order they're offered; empty if it has none. */
  types: RoleOption[]
  /** How an element can feature in a chapter or book, in the order the roles are offered. */
  roles: RoleOption[]
  /** The role an element starts with when it's added on a Details page. */
  defaultRole: string
  /** Whether its chapter and book links can be marked key. Characters use the POV role instead. */
  keyFlag: boolean
  /** In exactly one series, so only that series' elements can be added to its chapters and books. */
  singleSeries: boolean
  /** Has start and end days (events). */
  dated: boolean
  /** What its Details section is for, on a chapter's pages and on a book's. */
  details: Record<ElementParent, string>
  /** Its overview card, on a chapter's pages and on a book's. */
  highlights: Record<ElementParent, Highlight>
}

/** The same card on chapters and books: the elements marked key. */
function keyHighlights(plural: string, icon: LucideIcon): Record<ElementParent, Highlight> {
  const highlight: Highlight = {
    title: `Key ${plural.toLowerCase()}`,
    icon,
    empty: `No key ${plural.toLowerCase()} yet.`,
    picks: (element) => element.important,
    showsRole: true,
  }
  return { chapter: highlight, book: highlight }
}

/** Types whose labels are their values, such as an event's "Battle". */
function labelled(values: readonly string[]): RoleOption[] {
  return values.map((value) => ({ value, label: value }))
}

export const KINDS: Record<ElementKind, KindDefinition> = {
  CHARACTER: {
    kind: 'CHARACTER',
    label: 'Character',
    plural: 'Characters',
    noun: 'character',
    icon: Users,
    path: buildCharacterDetailPath,
    types: [],
    roles: [
      { value: 'POV', label: 'Point of view' },
      { value: 'MAJOR', label: 'Major' },
      { value: 'MINOR', label: 'Minor' },
      { value: 'MENTIONED', label: 'Mentioned' },
    ],
    defaultRole: 'MAJOR',
    keyFlag: false,
    singleSeries: true,
    dated: false,
    details: {
      chapter: 'Who appears or is mentioned, and whose point of view the chapter is told from.',
      book: 'Who is in the book, and how big a part each plays. Edit a character or their relationships on their own page.',
    },
    highlights: {
      chapter: {
        title: 'Point of view',
        icon: Eye,
        empty: 'No POV character yet.',
        picks: (element) => element.role === 'POV',
        showsRole: false,
      },
      book: {
        title: 'Main characters',
        icon: Users,
        empty: 'No main characters yet.',
        picks: (element) => element.role === 'POV' || element.role === 'MAJOR',
        showsRole: true,
      },
    },
  },
  EVENT: {
    kind: 'EVENT',
    label: 'Event',
    plural: 'Events',
    noun: 'event',
    icon: CalendarRange,
    path: (id) => `/events?event=${id}`,
    types: labelled(EVENT_TYPES),
    roles: [
      { value: 'OCCURS', label: 'Happens here' },
      { value: 'FLASHBACK', label: 'Flashback' },
      { value: 'REFERENCED', label: 'Referenced' },
      { value: 'FORESHADOWED', label: 'Foreshadowed' },
    ],
    defaultRole: 'OCCURS',
    keyFlag: true,
    singleSeries: false,
    dated: true,
    details: {
      chapter: 'What happens here, is remembered, or is set up for later. Mark key events to show them on the overview.',
      book: 'What happens in the book, is remembered, or is set up for later books. Mark key events to show them on the overview.',
    },
    highlights: keyHighlights('Events', CalendarRange),
  },
  LOCATION: {
    kind: 'LOCATION',
    label: 'Location',
    plural: 'Locations',
    noun: 'location',
    icon: MapPin,
    path: (id) => `/locations?location=${id}`,
    types: labelled(LOCATION_TYPES),
    roles: [
      { value: 'MAIN_SETTING', label: 'Main setting' },
      { value: 'SETTING', label: 'Setting' },
      { value: 'MENTIONED', label: 'Mentioned' },
    ],
    defaultRole: 'SETTING',
    keyFlag: true,
    singleSeries: false,
    dated: false,
    details: {
      chapter: 'Where the chapter takes place, and places that come up. Mark key locations to show them on the overview.',
      book: 'Where the book takes place, and places that come up. Mark key locations to show them on the overview.',
    },
    highlights: keyHighlights('Locations', MapPin),
  },
  OBJECT: {
    kind: 'OBJECT',
    label: 'Object',
    plural: 'Objects',
    noun: 'object',
    icon: Package,
    path: (id) => `/objects?object=${id}`,
    types: OBJECT_CATEGORIES,
    roles: [
      { value: 'APPEARS', label: 'Appears' },
      { value: 'USED', label: 'Used' },
      { value: 'MENTIONED', label: 'Mentioned' },
    ],
    defaultRole: 'APPEARS',
    keyFlag: true,
    singleSeries: true,
    dated: false,
    details: {
      chapter: 'Things and animals that appear, are used or come up. Adding one here adds it to the book too. Mark key objects to show them on the overview.',
      book: "Things and animals in the book. An object stays here while one of the book's chapters has it. Mark key objects to show them on the overview.",
    },
    highlights: keyHighlights('Objects', Package),
  },
  ORGANIZATION: {
    kind: 'ORGANIZATION',
    label: 'Organization',
    plural: 'Organizations',
    noun: 'organization',
    icon: Landmark,
    path: (id) => `/organizations?organization=${id}`,
    types: ORGANIZATION_TYPES,
    roles: [
      { value: 'MAJOR', label: 'Major' },
      { value: 'APPEARS', label: 'Appears' },
      { value: 'MENTIONED', label: 'Mentioned' },
    ],
    defaultRole: 'APPEARS',
    keyFlag: true,
    singleSeries: false,
    dated: false,
    details: {
      chapter: 'Armies, governments, orders and other groups that act or come up. Adding one here adds it to the book too. Mark key organizations to show them on the overview.',
      book: "Groups in the book. An organization stays here while one of the book's chapters has it. Mark key organizations to show them on the overview.",
    },
    highlights: keyHighlights('Organizations', Landmark),
  },
}

/** Every kind, in the order the pages show them: the order they're defined above. */
export const KIND_LIST: KindDefinition[] = Object.values(KINDS)

export function roleLabel(roles: RoleOption[], value: string): string {
  return roles.find((role) => role.value === value)?.label ?? value
}

/** An element's type as shown, such as "Weapon" for an object's WEAPON; undefined if it has none. */
export function typeLabel(kind: ElementKind, type?: string | null): string | undefined {
  if (!type) return undefined
  return KINDS[kind].types.find((option) => option.value === type)?.label ?? type
}

/** What an element is, and when for a dated kind: "Weapon", "Battle · Days 3–5". Undefined if there's nothing to say. */
export function describeElement(
  element: Pick<ElementLink, 'kind' | 'type' | 'startDay' | 'endDay'>,
  calendar?: StoryCalendar | null,
): string | undefined {
  const parts = [typeLabel(element.kind, element.type)]
  if (KINDS[element.kind].dated) parts.push(formatDays(calendar, element.startDay, element.endDay))
  return parts.filter(Boolean).join(' · ') || undefined
}

/** The elements of one kind, in the page's order. */
export function elementsOf(elements: ElementLink[], kind: ElementKind): ElementLink[] {
  return elements.filter((element) => element.kind === kind)
}
