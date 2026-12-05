import { describe, expect, it } from 'vitest'

import { grammarSchema, type GrammarInput } from '@/features/grammar/schemas'

const valid: GrammarInput = {
  title: '  Câu điều kiện loại 2 (Second Conditional) ',
  formula: ' If + S + V2/ed, S + would + V-inf ',
  description: ' Giả định trái với hiện tại. ',
  example: '  If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)  ',
  status: 'NOT_STARTED',
}

function issues(input: Partial<GrammarInput>) {
  const result = grammarSchema.safeParse({ ...valid, ...input })
  return result.success ? {} : Object.fromEntries(result.error.issues.map((i) => [i.path.join('.'), i.message]))
}

describe('grammarSchema', () => {
  it('cắt khoảng trắng hai đầu và giữ xuống dòng bên trong ví dụ', () => {
    expect(grammarSchema.parse(valid)).toEqual({
      title: 'Câu điều kiện loại 2 (Second Conditional)',
      formula: 'If + S + V2/ed, S + would + V-inf',
      description: 'Giả định trái với hiện tại.',
      example: 'If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)',
      status: 'NOT_STARTED',
    })
  })

  it('bắt buộc cả bốn trường, kể cả khi chỉ có khoảng trắng hoặc xuống dòng', () => {
    expect(issues({ title: '', formula: '   ', description: '\n\t', example: ' \n ' })).toEqual({
      title: 'Vui lòng nhập tiêu đề.',
      formula: 'Vui lòng nhập công thức.',
      description: 'Vui lòng nhập mô tả.',
      example: 'Vui lòng nhập ví dụ.',
    })
  })

  it('giới hạn 120/200/500/500 ký tự, tính sau khi cắt khoảng trắng', () => {
    expect(
      issues({ title: 'a'.repeat(120), formula: 'b'.repeat(200), description: 'c'.repeat(500), example: 'd'.repeat(500) }),
    ).toEqual({})
    expect(issues({ title: `  ${'a'.repeat(120)}  `, example: `\n${'d'.repeat(500)}\n` })).toEqual({})
    expect(
      issues({ title: 'a'.repeat(121), formula: 'b'.repeat(201), description: 'c'.repeat(501), example: 'd'.repeat(501) }),
    ).toEqual({
      title: 'Tiêu đề tối đa 120 ký tự.',
      formula: 'Công thức tối đa 200 ký tự.',
      description: 'Mô tả tối đa 500 ký tự.',
      example: 'Ví dụ tối đa 500 ký tự.',
    })
  })

  it('trạng thái học chỉ nhận ba giá trị', () => {
    expect(issues({ status: 'LEARNED' })).toEqual({})
    expect(Object.keys(issues({ status: 'DONE' as GrammarInput['status'] }))).toEqual(['status'])
  })
})
