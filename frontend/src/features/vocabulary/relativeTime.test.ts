import { describe, expect, it } from 'vitest'

import { addedAgo } from '@/features/vocabulary/relativeTime'

describe('addedAgo', () => {
  const now = Date.parse('2026-12-05T10:00:00Z')

  it('đổi khoảng thời gian thành chữ', () => {
    expect(addedAgo('2026-12-05T09:59:30Z', now)).toBe('Mới')
    expect(addedAgo('2026-12-05T09:58:00Z', now)).toBe('2 phút trước')
    expect(addedAgo('2026-12-05T07:00:00Z', now)).toBe('3 giờ trước')
    expect(addedAgo('2026-12-02T10:00:00Z', now)).toBe('3 ngày trước')
  })
})
