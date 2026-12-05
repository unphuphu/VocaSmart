import { useQuery } from '@tanstack/react-query'

import { fetchCsrf } from '@/features/system/api'

export const csrfQueryKey = ['auth', 'csrf'] as const

export function useCsrf() {
  return useQuery({ queryKey: csrfQueryKey, queryFn: ({ signal }) => fetchCsrf(signal) })
}
