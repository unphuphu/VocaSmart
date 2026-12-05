import type { CategorySummary } from '@/features/vocabulary/api'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'

/** Dòng phụ của thẻ danh mục: số từ cần ôn, hoặc "Đã hoàn thành hôm nay" (kiến trúc mục 4.5). */
export function dueLabel(category: CategorySummary): string {
  if (category.wordCount === 0) return m.categories.noWordsYet
  if (category.dueCount > 0) return m.categories.dueToday(category.dueCount)
  if (category.completedToday) return m.categories.completedToday
  return m.categories.nothingDue
}
