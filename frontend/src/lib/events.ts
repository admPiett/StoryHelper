import type { StoryEventRelationKind, StoryEventType } from '@/lib/api'

export const EVENT_TYPES: StoryEventType[] = ['War', 'Battle', 'Birth', 'Death', 'Beginning', 'Ending', 'Misc']

/** Relationship kinds in the order they're offered, with the label read as "This event … <other>". */
export const RELATION_KINDS: { kind: StoryEventRelationKind; label: string }[] = [
  { kind: 'BEFORE', label: 'Before' },
  { kind: 'AFTER', label: 'After' },
  { kind: 'SAME_TIME_AS', label: 'At the same time as' },
  { kind: 'CAUSES', label: 'Causes' },
  { kind: 'CAUSED_BY', label: 'Caused by' },
  { kind: 'PART_OF', label: 'Part of' },
  { kind: 'PARENT_OF', label: 'Parent of' },
  { kind: 'RELATED_TO', label: 'Related to' },
]
