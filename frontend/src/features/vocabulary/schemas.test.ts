import { describe, expect, it } from 'vitest'

import { categorySchema } from '@/features/vocabulary/schemas'

function issues(input: { name: string; description: string }) {
  const result = categorySchema.safeParse(input)
  return result.success ? {} : Object.fromEntries(result.error.issues.map((i) => [i.path.join('.'), i.message]))
}

describe('categorySchema', () => {
  it('cắt khoảng trắng hai đầu', () => {
    expect(categorySchema.parse({ name: '  Du lịch ', description: '  Sân bay  ' })).toEqual({
      name: 'Du lịch',
      description: 'Sân bay',
    })
  })

  it('bắt buộc tên, kể cả khi chỉ có khoảng trắng', () => {
    expect(issues({ name: '   ', description: '' })).toEqual({ name: 'Vui lòng nhập tên danh mục.' })
  })

  it('tên tối đa 60 và mô tả tối đa 200 ký tự, tính sau khi cắt khoảng trắng', () => {
    expect(issues({ name: 'a'.repeat(60), description: 'b'.repeat(200) })).toEqual({})
    expect(issues({ name: ` ${'a'.repeat(60)} `, description: '' })).toEqual({})
    expect(issues({ name: 'a'.repeat(61), description: 'b'.repeat(201) })).toEqual({
      name: 'Tên danh mục tối đa 60 ký tự.',
      description: 'Mô tả tối đa 200 ký tự.',
    })
  })
})
