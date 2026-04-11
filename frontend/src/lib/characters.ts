import type { Character } from '@/lib/api'

export function buildCharacterDisplayName(character: Pick<Character, 'title' | 'firstName' | 'middleName' | 'lastName'>): string {
  return [character.title, character.firstName, character.middleName, character.lastName]
    .filter(Boolean)
    .join(' ')
}
