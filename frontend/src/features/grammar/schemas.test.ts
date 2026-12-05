import { describe, expect, it } from 'vitest'

import { grammarSchema, type GrammarInput } from '@/features/grammar/schemas'

const valid: GrammarInput = {
  title: '  Câu điều kiện loại 2 (Second Conditional) ',
  formula: ' If + S + V2/ed, S + would + V-inf ',
  description: ' Giả định trái với hiện tại. ',
  example: '  If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)  ',
  details: '## Cách dùng\n- Giả định',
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
      details: '## Cách dùng\n- Giả định',
      status: 'NOT_STARTED',
    })
  })

  it('bài học chi tiết không bắt buộc và không giới hạn độ dài', () => {
    expect(issues({ details: '' })).toEqual({})
    expect(issues({ details: 'x'.repeat(50_000) })).toEqual({})
  })

  it('bắt buộc cả bốn trường, kể cả khi chỉ có khoảng trắng hoặc xuống dòng', () => {
    expect(issues({ title: '', formula: '   ', description: '\n\t', example: ' \n ' })).toEqual({
      title: 'Vui lòng nhập tiêu đề.',
      formula: 'Vui lòng nhập công thức.',
      description: 'Vui lòng nhập mô tả.',
      example: 'Vui lòng nhập ví dụ.',
    })
  })

  it('giới hạn tiêu đề 120 và công thức 200 ký tự, tính sau khi cắt khoảng trắng', () => {
    expect(issues({ title: 'a'.repeat(120), formula: 'b'.repeat(200) })).toEqual({})
    expect(issues({ title: `  ${'a'.repeat(120)}  ` })).toEqual({})
    expect(issues({ title: 'a'.repeat(121), formula: 'b'.repeat(201) })).toEqual({
      title: 'Tiêu đề tối đa 120 ký tự.',
      formula: 'Công thức tối đa 200 ký tự.',
    })
  })

  it('mô tả và ví dụ không giới hạn độ dài', () => {
    expect(issues({ description: 'c'.repeat(20_000), example: `\n${'d'.repeat(20_000)}\n` })).toEqual({})
  })

  it('trạng thái học chỉ nhận ba giá trị', () => {
    expect(issues({ status: 'LEARNED' })).toEqual({})
    expect(Object.keys(issues({ status: 'DONE' as GrammarInput['status'] }))).toEqual(['status'])
  })
})
