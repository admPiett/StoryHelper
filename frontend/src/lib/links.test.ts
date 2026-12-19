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
    expect(linkSides('CHARACTER').map((side) => side.other)).toEqual(['EVENT', 'LOCATION', 'OBJECT', 'ORGANIZATION'])
    expect(linkSides('EVENT').map((side) => side.other)).toEqual(['CHARACTER', 'LOCATION', 'OBJECT', 'ORGANIZATION'])
    expect(linkSides('LOCATION').map((side) => side.other)).toEqual(['CHARACTER', 'EVENT', 'OBJECT', 'ORGANIZATION'])
    expect(linkSides('OBJECT').map((side) => side.other)).toEqual(['CHARACTER', 'EVENT', 'LOCATION', 'ORGANIZATION'])
    expect(linkSides('ORGANIZATION').map((side) => side.other)).toEqual([
      'CHARACTER',
      'EVENT',
      'LOCATION',
      'OBJECT',
      'ORGANIZATION',
    ])
  })

  it('reads an organization–organization role the same from either end', () => {
    // The backend gives these roles as seen from the element whose page it is.
    expect(linkSide('ORGANIZATION', 'ORGANIZATION')?.roles.map((role) => role.label)).toEqual([
      'Part of',
      'Parent of',
      'Allied with',
      'Enemy of',
      'Rival of',
      'Successor of',
      'Predecessor of',
      'Other',
    ])
    expect(linkSide('LOCATION', 'ORGANIZATION')?.roles[0].label).toBe('Site of')
    expect(linkSide('ORGANIZATION', 'LOCATION')?.roles[0].label).toBe('Located at')
  })

  it('starts every pair on one of its own roles', () => {
    for (const pair of LINK_PAIRS) {
      expect(pair.roles.map((role) => role.value)).toContain(pair.defaultRole)
    }
  })
})
