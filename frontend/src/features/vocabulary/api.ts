import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt. */
export type CategorySummary = Omit<Required<Schemas['CategorySummary']>, 'description'> & {
  description: string | null
}
export type CategoryFilter = 'ALL' | 'DUE_TODAY' | 'MASTERED'
export interface CategoryList {
  items: CategorySummary[]
  counts: { all: number; dueToday: number; mastered: number }
}
export type CategoryOption = Required<Schemas['CategoryOption']>
export interface CategoryRequest {
  name: string
  description?: string
}
export interface DeleteCategoryResponse {
  deletedWords: number
}

type NullableWordFields = 'partOfSpeech' | 'example' | 'exampleMeaning' | 'lastReviewedAt'
/** Các trường không bắt buộc backend trả `null` khi trống. */
export type Word = Omit<Required<Schemas['WordResponse']>, NullableWordFields> & {
  partOfSpeech: PartOfSpeech | null
  example: string | null
  exampleMeaning: string | null
  lastReviewedAt: string | null
}
export type PartOfSpeech = NonNullable<Schemas['WordResponse']['partOfSpeech']>
export interface WordPage {
  items: Word[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}
export const WORDS_PAGE_SIZE = 10
export interface WordRequest {
  categoryId: string
  term: string
  partOfSpeech?: PartOfSpeech
  meaning: string
  example?: string
  exampleMeaning?: string
}

export function fetchCategories(filter: CategoryFilter, signal?: AbortSignal): Promise<CategoryList> {
  return apiRequest<CategoryList>(`/categories?filter=${filter}`, { signal })
}

export function fetchCategoryOptions(signal?: AbortSignal): Promise<CategoryOption[]> {
  return apiRequest<CategoryOption[]>('/categories/options', { signal })
}

export function fetchCategory(id: string, signal?: AbortSignal): Promise<CategorySummary> {
  return apiRequest<CategorySummary>(`/categories/${encodeURIComponent(id)}`, { signal })
}

export function createCategory(body: CategoryRequest): Promise<CategorySummary> {
  return apiRequest<CategorySummary>('/categories', { method: 'POST', body })
}

export function updateCategory(id: string, body: CategoryRequest): Promise<CategorySummary> {
  return apiRequest<CategorySummary>(`/categories/${encodeURIComponent(id)}`, { method: 'PUT', body })
}

export function deleteCategory(id: string): Promise<DeleteCategoryResponse> {
  return apiRequest<DeleteCategoryResponse>(`/categories/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

export function fetchWords(
  categoryId: string,
  { page, q }: { page: number; q: string },
  signal?: AbortSignal,
): Promise<WordPage> {
  const params = new URLSearchParams({ page: String(page), size: String(WORDS_PAGE_SIZE) })
  if (q) params.set('q', q)
  return apiRequest<WordPage>(`/categories/${encodeURIComponent(categoryId)}/words?${params}`, { signal })
}

export function fetchRecentWords(limit: number, signal?: AbortSignal): Promise<Word[]> {
  return apiRequest<Word[]>(`/words/recent?limit=${limit}`, { signal })
}

export function fetchWord(id: string, signal?: AbortSignal): Promise<Word> {
  return apiRequest<Word>(`/words/${encodeURIComponent(id)}`, { signal })
}

export function createWord(body: WordRequest): Promise<Word> {
  return apiRequest<Word>('/words', { method: 'POST', body })
}

export function updateWord(id: string, body: WordRequest): Promise<Word> {
  return apiRequest<Word>(`/words/${encodeURIComponent(id)}`, { method: 'PUT', body })
}

export function deleteWord(id: string): Promise<void> {
  return apiRequest<void>(`/words/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
