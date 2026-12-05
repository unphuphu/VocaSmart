import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

export type SearchResultType = NonNullable<Schemas['SearchItem']['type']>

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt. */
export type SearchItem = Omit<Required<Schemas['SearchItem']>, 'categoryId'> & {
  /** Chỉ từ vựng có danh mục; ngữ pháp luôn `null`. */
  categoryId: string | null
}

export interface SearchResults {
  items: SearchItem[]
}

/** Gợi ý bắt đầu từ 2 ký tự; backend cũng từ chối ngoài khoảng này (kiến trúc mục 5.6). */
export const SEARCH_MIN_LENGTH = 2
export const SEARCH_MAX_LENGTH = 50

export function fetchSearch(q: string, signal?: AbortSignal): Promise<SearchResults> {
  const query = q.trim().slice(0, SEARCH_MAX_LENGTH)
  return apiRequest<SearchResults>(`/search?q=${encodeURIComponent(query)}`, { signal })
}
