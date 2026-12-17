import type { ChapterCharacterRole, ChapterEventRole, ChapterLocationRole, ChapterObjectRole } from '@/lib/api'

export interface RoleOption<T extends string> {
  value: T
  label: string
}

/** How each kind of record can feature in a chapter, in the order they're offered. */
export const CHARACTER_ROLES: RoleOption<ChapterCharacterRole>[] = [
  { value: 'POV', label: 'Point of view' },
  { value: 'MAJOR', label: 'Major' },
  { value: 'MINOR', label: 'Minor' },
  { value: 'MENTIONED', label: 'Mentioned' },
]

export const EVENT_ROLES: RoleOption<ChapterEventRole>[] = [
  { value: 'OCCURS', label: 'Happens here' },
  { value: 'FLASHBACK', label: 'Flashback' },
  { value: 'REFERENCED', label: 'Referenced' },
  { value: 'FORESHADOWED', label: 'Foreshadowed' },
]

export const LOCATION_ROLES: RoleOption<ChapterLocationRole>[] = [
  { value: 'MAIN_SETTING', label: 'Main setting' },
  { value: 'SETTING', label: 'Setting' },
  { value: 'MENTIONED', label: 'Mentioned' },
]

export const OBJECT_ROLES: RoleOption<ChapterObjectRole>[] = [
  { value: 'APPEARS', label: 'Appears' },
  { value: 'USED', label: 'Used' },
  { value: 'MENTIONED', label: 'Mentioned' },
]

export function roleLabel(roles: RoleOption<string>[], value: string): string {
  return roles.find((role) => role.value === value)?.label ?? value
}
