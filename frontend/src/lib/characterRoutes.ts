export function buildCharacterDetailPath(characterId: number | string): string {
  return `/characters/${characterId}`
}

export function parseCharacterId(value: string | undefined): number | null {
  if (!value) {
    return null
  }

  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed <= 0) {
    return null
  }

  return parsed
}
