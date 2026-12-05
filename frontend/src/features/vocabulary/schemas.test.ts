import { describe, expect, it } from 'vitest'

import { categorySchema, wordSchema, type WordInput } from '@/features/vocabulary/schemas'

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

describe('wordSchema', () => {
  const valid: WordInput = {
    categoryId: 'c1',
    term: '  airport ',
    partOfSpeech: null,
    meaning: ' sân bay ',
    example: '',
    exampleMeaning: '',
  }

  function wordIssues(input: Partial<WordInput>) {
    const result = wordSchema.safeParse({ ...valid, ...input })
    return result.success ? {} : Object.fromEntries(result.error.issues.map((i) => [i.path.join('.'), i.message]))
  }

  it('cắt khoảng trắng, từ loại không bắt buộc', () => {
    expect(wordSchema.parse(valid)).toEqual({ ...valid, term: 'airport', meaning: 'sân bay' })
    expect(wordIssues({ partOfSpeech: 'PHRASAL_VERB' })).toEqual({})
  })

  it('bắt buộc danh mục, từ và nghĩa', () => {
    expect(wordIssues({ categoryId: '', term: ' ', meaning: '' })).toEqual({
      categoryId: 'Vui lòng chọn danh mục.',
      term: 'Vui lòng nhập từ tiếng Anh.',
      meaning: 'Vui lòng nhập nghĩa tiếng Việt.',
    })
  })

  it('giới hạn độ dài theo kiến trúc mục 11', () => {
    expect(
      wordIssues({ term: 'a'.repeat(80), meaning: 'b'.repeat(200), example: 'c'.repeat(300), exampleMeaning: 'd'.repeat(300) }),
    ).toEqual({})
    expect(
      wordIssues({ term: 'a'.repeat(81), meaning: 'b'.repeat(201), example: 'c'.repeat(301), exampleMeaning: 'd'.repeat(301) }),
    ).toEqual({
      term: 'Từ tiếng Anh tối đa 80 ký tự.',
      meaning: 'Nghĩa tiếng Việt tối đa 200 ký tự.',
      example: 'Câu ví dụ tối đa 300 ký tự.',
      exampleMeaning: 'Nghĩa của câu ví dụ tối đa 300 ký tự.',
    })
  })
})
