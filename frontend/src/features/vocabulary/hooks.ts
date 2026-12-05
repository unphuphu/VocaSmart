import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import {
  createCategory,
  deleteCategory,
  fetchCategories,
  fetchCategory,
  fetchCategoryOptions,
  fetchWords,
  fetchRecentWords,
  fetchWord,
  createWord,
  updateWord,
  deleteWord,
  type WordRequest,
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
  recent: (limit: number) => ['words', 'recent', limit] as const,
  detail: (id: string) => ['words', 'detail', id] as const,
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

/** Sau mọi thay đổi, làm mới danh sách, ô chọn, chi tiết danh mục và Tổng quan (kiến trúc mục 9.3). */
function useInvalidateCategories() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all(
      [categoryKeys.all, ['dashboard']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
    )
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
      return Promise.all(
        [categoryKeys.all, ['dashboard']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      )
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

export const RECENT_WORDS_LIMIT = 5

export function useRecentWords(limit = RECENT_WORDS_LIMIT) {
  return useQuery({ queryKey: wordKeys.recent(limit), queryFn: ({ signal }) => fetchRecentWords(limit, signal) })
}

export function useWord(id: string | undefined) {
  return useQuery({
    queryKey: wordKeys.detail(id ?? ''),
    queryFn: ({ signal }) => fetchWord(id!, signal),
    enabled: id !== undefined,
  })
}

/**
 * Thêm / sửa / xóa từ đổi số liệu ở nhiều nơi: danh sách từ, số từ của danh mục, `me` và Tổng quan
 * (kiến trúc mục 9.3).
 */
function useInvalidateAfterWordChange() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all(
      [wordKeys.all, categoryKeys.all, ['me'], ['dashboard']].map((queryKey) =>
        queryClient.invalidateQueries({ queryKey }),
      ),
    )
}

export function useCreateWord() {
  const invalidate = useInvalidateAfterWordChange()
  return useMutation({ mutationFn: createWord, onSuccess: invalidate })
}

export function useUpdateWord() {
  const invalidate = useInvalidateAfterWordChange()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: WordRequest }) => updateWord(id, body),
    onSuccess: invalidate,
  })
}

export function useDeleteWord() {
  const queryClient = useQueryClient()
  const invalidate = useInvalidateAfterWordChange()
  return useMutation({
    mutationFn: deleteWord,
    onSuccess: (_result, id) => {
      queryClient.removeQueries({ queryKey: wordKeys.detail(id) })
      return invalidate()
    },
  })
}
