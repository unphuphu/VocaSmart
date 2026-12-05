import type { GrammarTopic } from '@/features/grammar/api'

/** Bỏ dấu tiếng Việt và chữ hoa để "hien tai" khớp "Hiện tại" (giống cách tìm ở backend, kiến trúc mục 5.6). */
export function foldText(text: string): string {
  return text
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
}

/**
 * Lọc thẻ của tab đang mở ở frontend theo tên (tiếng Việt và tiếng Anh), công thức và mô tả (PRD 4.5,
 * kiến trúc mục 5.6). Từ khóa rỗng ⇒ giữ nguyên danh sách.
 */
export function filterTopics(topics: GrammarTopic[], query: string): GrammarTopic[] {
  const needle = foldText(query.trim())
  if (!needle) {
    return topics
  }
  return topics.filter((topic) =>
    [topic.title, topic.titleVi, topic.titleEn ?? '', topic.formula, topic.description].some((field) =>
      foldText(field).includes(needle),
    ),
  )
}
