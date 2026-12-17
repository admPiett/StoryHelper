import { describe, expect, it } from 'vitest'
import { isNavigationWrite } from '@/lib/navigationEvents'

describe('isNavigationWrite', () => {
  it('is true for writes to series and books', () => {
    expect(isNavigationWrite('post', '/series')).toBe(true)
    expect(isNavigationWrite('post', '/books')).toBe(true)
    expect(isNavigationWrite('put', '/books/4')).toBe(true)
    expect(isNavigationWrite('DELETE', '/books/4')).toBe(true)
  })

  it('is false for reads and for other endpoints', () => {
    expect(isNavigationWrite('get', '/books')).toBe(false)
    expect(isNavigationWrite(undefined, '/books')).toBe(false)
    expect(isNavigationWrite('post', '/characters')).toBe(false)
    expect(isNavigationWrite('post', '/descriptions/preview-render')).toBe(false)
    expect(isNavigationWrite('post', '/bookshelf')).toBe(false)
  })
})
