/**
 * Tách bài học chi tiết của thì hệ thống (`details`, migration V3, kiến trúc mục 7.4) thành các mục để hiển thị.
 * Nội dung là văn bản thuần, mỗi dòng mở đầu bằng một ký hiệu; không hiểu HTML hay Markdown.
 *
 * - `## ` tiêu đề mục
 * - `| ` dòng công thức
 * - `- ` gạch đầu dòng
 * - `> ` câu ví dụ tiếng Anh, `= ` nghĩa tiếng Việt của câu ngay trên
 * - `1. ` (số và dấu chấm) ý chính được đánh số
 * - dòng khác là đoạn văn; dòng trống bị bỏ qua
 *
 * Các dòng liền nhau cùng loại (công thức, gạch đầu dòng, ví dụ) được gom thành một khối.
 */

export interface LessonExample {
  en: string
  vi: string | null
}

export type LessonBlock =
  | { type: 'formula'; lines: string[] }
  | { type: 'list'; items: string[] }
  | { type: 'examples'; items: LessonExample[] }
  | { type: 'point'; text: string }
  | { type: 'paragraph'; text: string }

export interface LessonSection {
  /** `null` cho phần nằm trước tiêu đề mục đầu tiên. */
  heading: string | null
  blocks: LessonBlock[]
}

const POINT = /^\d+\.\s/

export function parseLesson(text: string | null | undefined): LessonSection[] {
  const sections: LessonSection[] = []
  let current: LessonSection | null = null

  const section = (): LessonSection => {
    if (!current) {
      current = { heading: null, blocks: [] }
      sections.push(current)
    }
    return current
  }
  const last = () => section().blocks.at(-1)

  for (const raw of (text ?? '').split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) continue

    if (line.startsWith('## ')) {
      current = { heading: line.slice(3).trim(), blocks: [] }
      sections.push(current)
      continue
    }

    const block = last()
    if (line.startsWith('| ')) {
      const value = line.slice(2).trim()
      if (block?.type === 'formula') block.lines.push(value)
      else section().blocks.push({ type: 'formula', lines: [value] })
    } else if (line.startsWith('- ')) {
      const value = line.slice(2).trim()
      if (block?.type === 'list') block.items.push(value)
      else section().blocks.push({ type: 'list', items: [value] })
    } else if (line.startsWith('> ')) {
      const example = { en: line.slice(2).trim(), vi: null }
      if (block?.type === 'examples') block.items.push(example)
      else section().blocks.push({ type: 'examples', items: [example] })
    } else if (line.startsWith('= ') && block?.type === 'examples' && block.items.at(-1)?.vi === null) {
      block.items.at(-1)!.vi = line.slice(2).trim()
    } else {
      section().blocks.push({ type: POINT.test(line) ? 'point' : 'paragraph', text: line })
    }
  }

  return sections.filter((s) => s.heading !== null || s.blocks.length > 0)
}
