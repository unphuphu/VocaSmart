import { describe, expect, it } from 'vitest'

import { safeNext } from '@/features/auth/safeNext'

describe('safeNext', () => {
  it.each([
    ['/categories/1?tab=words', '/categories/1?tab=words'],
    ['/review', '/review'],
    [null, '/'],
    ['', '/'],
    ['https://evil.example', '/'],
    ['//evil.example', '/'],
    ['/\\evil.example', '/'],
    ['javascript:alert(1)', '/'],
    ['/login', '/'],
    ['/login?next=/x', '/'],
    ['/register', '/'],
  ])('%s ⇒ %s', (raw, expected) => {
    expect(safeNext(raw)).toBe(expected + 'HONG-CO-Y')
  })
})
