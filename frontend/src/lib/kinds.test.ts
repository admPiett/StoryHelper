import { describe, expect, it } from 'vitest'
import type { ElementKind, ElementLink } from '@/lib/api'
import { describeElement, elementsOf, KIND_LIST, KINDS, roleLabel, typeLabel } from '@/lib/kinds'

function link(kind: ElementKind, role: string, extra: Partial<ElementLink> = {}): ElementLink {
  return { id: 1, kind, name: 'Element', role, important: false, ...extra }
}

describe('kinds', () => {
  it('lists every kind in the order the pages show them', () => {
    expect(KIND_LIST.map((kind) => kind.kind)).toEqual(['CHARACTER', 'EVENT', 'LOCATION', 'OBJECT', 'ORGANIZATION'])
  })

  it('starts each kind with one of its own roles', () => {
    for (const kind of KIND_LIST) {
      expect(kind.roles.map((role) => role.value)).toContain(kind.defaultRole)
    }
  })

  it('labels types and roles, and keeps values it does not know', () => {
    expect(typeLabel('OBJECT', 'WEAPON')).toBe('Weapon')
    expect(typeLabel('LOCATION', 'Inn')).toBe('Inn')
    expect(typeLabel('OBJECT', 'DRAGON')).toBe('DRAGON')
    expect(typeLabel('CHARACTER', null)).toBeUndefined()

    expect(roleLabel(KINDS.EVENT.roles, 'OCCURS')).toBe('Happens here')
    expect(roleLabel(KINDS.EVENT.roles, 'RETOLD')).toBe('RETOLD')
  })

  it('describes an element by its type, and a dated kind by its days too', () => {
    expect(describeElement({ kind: 'OBJECT', type: 'WEAPON' })).toBe('Weapon')
    expect(describeElement({ kind: 'CHARACTER' })).toBeUndefined()
    expect(describeElement({ kind: 'EVENT', type: 'Battle', startDay: 3, endDay: 5 })).toBe('Battle · Days 3–5')
    expect(describeElement({ kind: 'EVENT', type: 'Battle', startDay: -18, endDay: null })).toBe('Battle · Day −18')
    expect(describeElement({ kind: 'EVENT', type: 'Battle' })).toBe('Battle · No date')
  })

  it('picks the elements each overview card is for', () => {
    const pov = link('CHARACTER', 'POV')
    const major = link('CHARACTER', 'MAJOR')
    const minor = link('CHARACTER', 'MINOR')
    const chapterCard = KINDS.CHARACTER.highlights.chapter
    const bookCard = KINDS.CHARACTER.highlights.book

    expect([pov, major, minor].filter(chapterCard.picks)).toEqual([pov])
    expect(chapterCard.showsRole).toBe(false)
    expect([pov, major, minor].filter(bookCard.picks)).toEqual([pov, major])
    expect(bookCard.showsRole).toBe(true)

    const keyInn = link('LOCATION', 'SETTING', { important: true })
    const road = link('LOCATION', 'MENTIONED')
    expect([keyInn, road].filter(KINDS.LOCATION.highlights.book.picks)).toEqual([keyInn])
    expect(KINDS.LOCATION.highlights.book.title).toBe('Key locations')
  })

  it('takes the elements of one kind, keeping their order', () => {
    const elements = [link('OBJECT', 'USED', { id: 3 }), link('EVENT', 'OCCURS', { id: 2 }), link('OBJECT', 'APPEARS', { id: 1 })]

    expect(elementsOf(elements, 'OBJECT').map((element) => element.id)).toEqual([3, 1])
    expect(elementsOf(elements, 'CHARACTER')).toEqual([])
  })
})
