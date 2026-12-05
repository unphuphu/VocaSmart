import { describe, expect, it } from 'vitest'

import { filterTopics, foldText } from '@/features/grammar/filter'
import { structure, tense } from '@/test/grammarHandlers'

const simple = tense(1, { titleVi: 'Hiện tại đơn', titleEn: 'Present Simple', formula: 'S + V(s/es) + O' })
const passive = structure({ title: 'Câu bị động', description: 'Đối tượng chịu tác động', formula: 'S + be + V3' })
const topics = [simple, passive]

describe('filterTopics', () => {
  it('bỏ dấu, chữ hoa và đ', () => {
    expect(foldText('Đối TƯỢNG')).toBe('doi tuong')
  })

  it('từ khóa rỗng hoặc chỉ có khoảng trắng giữ nguyên danh sách', () => {
    expect(filterTopics(topics, '')).toBe(topics)
    expect(filterTopics(topics, '   ')).toBe(topics)
  })

  it('khớp tên tiếng Việt, tên tiếng Anh, công thức và mô tả', () => {
    expect(filterTopics(topics, 'hien tai')).toEqual([simple])
    expect(filterTopics(topics, 'present')).toEqual([simple])
    expect(filterTopics(topics, 'V3')).toEqual([passive])
    expect(filterTopics(topics, 'doi tuong')).toEqual([passive])
  })

  it('không khớp ví dụ, không khớp thì trả mảng rỗng', () => {
    expect(filterTopics(topics, 'Example sentence')).toEqual([])
    expect(filterTopics(topics, 'xyz')).toEqual([])
  })
})
