import type { OrganizationType } from '@/lib/api'
import type { RoleOption } from '@/lib/kinds'

/** Every organization has one type. */
export const ORGANIZATION_TYPES: RoleOption<OrganizationType>[] = [
  { value: 'ARMY', label: 'Army' },
  { value: 'GOVERNMENT', label: 'Government' },
  { value: 'RELIGIOUS_ORDER', label: 'Religious order' },
  { value: 'SCHOOL', label: 'School' },
  { value: 'CLUB', label: 'Club' },
  { value: 'GUILD', label: 'Guild' },
  { value: 'COMPANY', label: 'Company' },
  { value: 'NOBLE_HOUSE', label: 'Noble house' },
  { value: 'SECRET_SOCIETY', label: 'Secret society' },
  { value: 'COUNCIL', label: 'Council' },
  { value: 'TRIBE', label: 'Tribe' },
  { value: 'OTHER', label: 'Other' },
]

export function organizationTypeLabel(type: string): string {
  return ORGANIZATION_TYPES.find((option) => option.value === type)?.label ?? type
}
