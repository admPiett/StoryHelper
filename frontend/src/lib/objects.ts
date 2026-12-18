import type { StoryObjectCategory } from '@/lib/api'
import type { RoleOption } from '@/lib/kinds'

/** Every object has one category; animals are objects in their own category. */
export const OBJECT_CATEGORIES: RoleOption<StoryObjectCategory>[] = [
  { value: 'WEAPON', label: 'Weapon' },
  { value: 'ARMOR', label: 'Armor' },
  { value: 'JEWELRY', label: 'Jewelry' },
  { value: 'ARTIFACT', label: 'Artifact' },
  { value: 'TOOL', label: 'Tool' },
  { value: 'DOCUMENT', label: 'Document' },
  { value: 'CLOTHING', label: 'Clothing' },
  { value: 'VEHICLE', label: 'Vehicle' },
  { value: 'ANIMAL', label: 'Animal' },
  { value: 'OTHER', label: 'Other' },
]

export function categoryLabel(category: string): string {
  return OBJECT_CATEGORIES.find((option) => option.value === category)?.label ?? category
}
