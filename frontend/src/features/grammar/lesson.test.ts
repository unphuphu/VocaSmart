import { describe, expect, it } from 'vitest'

import { insertLessonLine, parseLesson } from '@/features/grammar/lesson'

describe('parseLesson', () => {
  it('trả mảng rỗng khi không có bài học', () => {
    expect(parseLesson(null)).toEqual([])
    expect(parseLesson('')).toEqual([])
    expect(parseLesson('\n  \n')).toEqual([])
  })

  it('tách mục theo "## " và gom các dòng liền nhau cùng loại', () => {
    const sections = parseLesson(
      [
        '## Cấu trúc',
        '| (+) S + V(s/es)',
        '| (−) S + do/does + not + V-inf',
        '- Ý một',
        '- Ý hai',
        '> She works here.',
        '= Cô ấy làm việc ở đây.',
        '> Do you like it?',
        '= Bạn có thích không?',
        '',
        '## Cách dùng',
        '1. Thói quen.',
        'Một đoạn văn.',
      ].join('\n'),
    )

    expect(sections).toEqual([
      {
        heading: 'Cấu trúc',
        blocks: [
          { type: 'formula', lines: ['(+) S + V(s/es)', '(−) S + do/does + not + V-inf'] },
          { type: 'list', items: ['Ý một', 'Ý hai'] },
          {
            type: 'examples',
            items: [
              { en: 'She works here.', vi: 'Cô ấy làm việc ở đây.' },
              { en: 'Do you like it?', vi: 'Bạn có thích không?' },
            ],
          },
        ],
      },
      {
        heading: 'Cách dùng',
        blocks: [
          { type: 'point', text: '1. Thói quen.' },
          { type: 'paragraph', text: 'Một đoạn văn.' },
        ],
      },
    ])
  })

  it('giữ phần trước tiêu đề đầu tiên, nhận CRLF và khoảng trắng đầu dòng', () => {
    expect(parseLesson('Mở đầu.\r\n  ## Mục  \r\n  - Ý')).toEqual([
      { heading: null, blocks: [{ type: 'paragraph', text: 'Mở đầu.' }] },
      { heading: 'Mục', blocks: [{ type: 'list', items: ['Ý'] }] },
    ])
  })

  it('câu ví dụ thiếu nghĩa có vi = null; dòng "= " lạc chỗ là đoạn văn', () => {
    expect(parseLesson('> No translation.\n- Ý\n= lạc chỗ')).toEqual([
      {
        heading: null,
        blocks: [
          { type: 'examples', items: [{ en: 'No translation.', vi: null }] },
          { type: 'list', items: ['Ý'] },
          { type: 'paragraph', text: '= lạc chỗ' },
        ],
      },
    ])
  })

  it('không diễn giải HTML: thẻ được giữ nguyên dạng chữ', () => {
    expect(parseLesson('<b>x</b>')).toEqual([{ heading: null, blocks: [{ type: 'paragraph', text: '<b>x</b>' }] }])
  })
})

describe('insertLessonLine', () => {
  it('điền ký hiệu vào dòng trống chứa con trỏ', () => {
    expect(insertLessonLine('', 0, 'heading')).toEqual({ value: '## ', cursor: 3 })
    expect(insertLessonLine('a\n\nb', 2, 'bullet')).toEqual({ value: 'a\n- \nb', cursor: 4 })
  })

  it('dòng đang có chữ thì thêm dòng mới ngay sau dòng đó', () => {
    expect(insertLessonLine('Câu một\nCâu hai', 3, 'formula')).toEqual({ value: 'Câu một\n| \nCâu hai', cursor: 10 })
    expect(insertLessonLine('abc', 3, 'point')).toEqual({ value: 'abc\n1. ', cursor: 7 })
  })

  it('ví dụ chèn cả dòng nghĩa, con trỏ đứng ở câu tiếng Anh', () => {
    expect(insertLessonLine('## Ví dụ', 8, 'example')).toEqual({ value: '## Ví dụ\n> \n= ', cursor: 11 })
  })

  it('con trỏ ngoài phạm vi được kẹp lại', () => {
    expect(insertLessonLine('abc', 99, 'bullet')).toEqual({ value: 'abc\n- ', cursor: 6 })
  })
})
