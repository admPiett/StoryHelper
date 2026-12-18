import { describe, expect, it } from 'vitest'
import { LINK_PAIRS, linkPair, linkSide, linkSides } from '@/lib/links'

describe('links', () => {
  it('reads a role one way from the source and the other way from the target', () => {
    const fromCharacter = linkSide('CHARACTER', 'LOCATION')
    const fromLocation = linkSide('LOCATION', 'CHARACTER')

    expect(fromCharacter?.roles.find((role) => role.value === 'HOME')?.label).toBe('Lives at')
    expect(fromLocation?.roles.find((role) => role.value === 'HOME')?.label).toBe('Home of')
    expect(fromCharacter?.defaultRole).toBe(fromLocation?.defaultRole)
    expect(fromCharacter?.description).not.toBe(fromLocation?.description)
  })

  it('finds a pair from either end, and none for kinds that cannot be linked', () => {
    expect(linkPair('CHARACTER', 'OBJECT')).toBe(linkPair('OBJECT', 'CHARACTER'))
    expect(linkPair('CHARACTER', 'CHARACTER')).toBeUndefined()
    expect(linkSide('EVENT', 'EVENT')).toBeUndefined()
  })

  it('lists the kinds an element can be linked to in the order the pages show kinds', () => {
    expect(linkSides('CHARACTER').map((side) => side.other)).toEqual(['EVENT', 'LOCATION', 'OBJECT'])
    expect(linkSides('EVENT').map((side) => side.other)).toEqual(['CHARACTER', 'LOCATION', 'OBJECT'])
    expect(linkSides('LOCATION').map((side) => side.other)).toEqual(['CHARACTER', 'EVENT', 'OBJECT'])
    expect(linkSides('OBJECT').map((side) => side.other)).toEqual(['CHARACTER', 'EVENT', 'LOCATION'])
  })

  it('starts every pair on one of its own roles', () => {
    for (const pair of LINK_PAIRS) {
      expect(pair.roles.map((role) => role.value)).toContain(pair.defaultRole)
    }
  })
})
