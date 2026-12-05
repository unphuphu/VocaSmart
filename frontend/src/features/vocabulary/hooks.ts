import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import {
  createCategory,
  deleteCategory,
  fetchCategories,
  fetchCategory,
  fetchCategoryOptions,
  fetchWords,
  updateCategory,
  type CategoryFilter,
  type CategoryRequest,
} from '@/features/vocabulary/api'

export const categoryKeys = {
  all: ['categories'] as const,
  list: (filter: CategoryFilter) => ['categories', 'list', filter] as const,
  options: ['categories', 'options'] as const,
  detail: (id: string) => ['categories', 'detail', id] as const,
}

export const wordKeys = {
  all: ['words'] as const,
  inCategory: (categoryId: string, page: number, q: string) => ['words', 'category', categoryId, { page, q }] as const,
}

export function useCategories(filter: CategoryFilter) {
  return useQuery({
    queryKey: categoryKeys.list(filter),
    queryFn: ({ signal }) => fetchCategories(filter, signal),
  })
}

export function useCategoryOptions() {
  return useQuery({ queryKey: categoryKeys.options, queryFn: ({ signal }) => fetchCategoryOptions(signal) })
}

export function useCategory(id: string | undefined) {
  return useQuery({
    queryKey: categoryKeys.detail(id ?? ''),
    queryFn: ({ signal }) => fetchCategory(id!, signal),
    enabled: id !== undefined,
  })
}

/** Sau mọi thay đổi, làm mới danh sách, ô chọn và chi tiết danh mục (kiến trúc mục 9.3). */
function useInvalidateCategories() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: categoryKeys.all })
}

export function useCreateCategory() {
  const invalidate = useInvalidateCategories()
  return useMutation({ mutationFn: createCategory, onSuccess: invalidate })
}

export function useUpdateCategory() {
  const invalidate = useInvalidateCategories()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: CategoryRequest }) => updateCategory(id, body),
    onSuccess: invalidate,
  })
}

export function useDeleteCategory() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteCategory,
    onSuccess: (_result, id) => {
      queryClient.removeQueries({ queryKey: categoryKeys.detail(id) })
      return queryClient.invalidateQueries({ queryKey: categoryKeys.all })
    },
  })
}

/** Một trang từ trong danh mục; giữ trang cũ trên màn hình trong lúc tải trang mới. */
export function useWords(categoryId: string, page: number, q: string) {
  return useQuery({
    queryKey: wordKeys.inCategory(categoryId, page, q),
    queryFn: ({ signal }) => fetchWords(categoryId, { page, q }, signal),
    placeholderData: keepPreviousData,
  })
}
