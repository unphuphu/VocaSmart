import type { ReviewMode, ReviewScope, ScopeOption } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'

/** Khóa của một lựa chọn phạm vi trong ô chọn: phạm vi + danh mục. */
export function optionKey(option: Pick<ScopeOption, 'scope' | 'categoryId'>): string {
  return `${option.scope}:${option.categoryId ?? ''}`
}

/** Tên lựa chọn, ví dụ "Từ học hôm nay (4 từ)", "Tất cả danh mục (18 từ)", "Du lịch (6 từ)". */
export function optionLabel(option: ScopeOption): string {
  return m.scope.option(optionName(option), option.count)
}

function optionName(option: ScopeOption): string {
  if (option.categoryName) return option.categoryName
  return option.scope === 'LEARNED_TODAY' ? m.scope.learnedToday : m.scope.allCategories
}

/** Tên lựa chọn "Toàn bộ kho" theo chế độ, vì WEEKLY và RANDOM cùng dùng phạm vi ALL. */
export function allLabel(mode: ReviewMode, count: number): string {
  return m.scope.option(mode === 'WEEKLY' ? m.scope.weekly : m.scope.random, count)
}

/** Nhóm các lựa chọn theo phạm vi (optgroup), giữ thứ tự backend trả về. */
export function groupByScope(options: ScopeOption[]): { scope: ReviewScope; options: ScopeOption[] }[] {
  const groups: { scope: ReviewScope; options: ScopeOption[] }[] = []
  for (const option of options) {
    const group = groups.find((g) => g.scope === option.scope)
    if (group) group.options.push(option)
    else groups.push({ scope: option.scope, options: [option] })
  }
  return groups
}

/** Lựa chọn đang chọn; chưa chọn hoặc không còn ⇒ lựa chọn đầu tiên có từ, nếu không có thì lựa chọn đầu tiên. */
export function selectedOption(options: ScopeOption[], key: string | null): ScopeOption | undefined {
  return options.find((o) => optionKey(o) === key) ?? options.find((o) => o.count > 0) ?? options[0]
}

const URL_MODES: Record<string, ReviewMode> = {
  flashcard: 'FLASHCARD',
  daily: 'DAILY',
  weekly: 'WEEKLY',
  random: 'RANDOM',
  category: 'CATEGORY',
}

/** `?mode=daily` ⇒ `DAILY` (kiến trúc 7.6, Q20). Giá trị lạ ⇒ `null`. */
export function parseMode(value: string | null): ReviewMode | null {
  return value ? (URL_MODES[value.toLowerCase()] ?? null) : null
}

export function modeParam(mode: ReviewMode): string {
  return mode.toLowerCase()
}
