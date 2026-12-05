import { describe, expect, it } from 'vitest'

import { pageItems } from '@/lib/pagination'

describe('pageItems', () => {
  it('hiện đủ khi ít trang', () => {
    expect(pageItems(0, 1)).toEqual([0])
    expect(pageItems(1, 3)).toEqual([0, 1, 2])
  })

  it('rút gọn bằng dấu … quanh trang hiện tại', () => {
    expect(pageItems(0, 15)).toEqual([0, 1, null, 14])
    expect(pageItems(7, 15)).toEqual([0, null, 6, 7, 8, null, 14])
    expect(pageItems(14, 15)).toEqual([0, null, 13, 14])
    expect(pageItems(2, 15)).toEqual([0, 1, 2, 3, null, 14])
  })
})
