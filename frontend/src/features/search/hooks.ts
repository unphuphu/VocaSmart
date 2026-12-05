import { useQuery } from '@tanstack/react-query'

import { fetchSearch, SEARCH_MIN_LENGTH } from '@/features/search/api'

export const searchKeys = {
  all: ['search'] as const,
  query: (q: string) => ['search', q] as const,
}

/** Chỉ gọi khi đã đủ 2 ký tự; gõ tiếp trong 250 ms không tạo thêm request (kiến trúc mục 5.6). */
export function useSearch(q: string) {
  return useQuery({
    queryKey: searchKeys.query(q),
    queryFn: ({ signal }) => fetchSearch(q, signal),
    enabled: q.length >= SEARCH_MIN_LENGTH,
    staleTime: 30_000,
  })
}
