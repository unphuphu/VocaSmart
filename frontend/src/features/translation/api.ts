import { apiRequest } from '@/lib/api/client'

/**
 * Kiểu viết tay theo kiến trúc mục 8.5 vì backend Dịch (Task 47) chưa có trong OpenAPI.
 * TODO: thay bằng kiểu sinh ra (`npm run gen:api`, `components['schemas']`) khi Task 47 merge.
 */
export type TranslationDirection = 'EN_VI' | 'VI_EN'

export type HighlightPartOfSpeech = 'VERB' | 'NOUN' | 'ADJECTIVE' | 'ADVERB' | 'PHRASAL_VERB' | 'PHRASE'

export interface TranslationHighlight {
  /** Từ hoặc cụm từ tiếng Anh. */
  term: string
  /** Nghĩa tiếng Việt. */
  meaning: string
  partOfSpeech?: HighlightPartOfSpeech
}

export interface TranslationRequest {
  text: string
  direction: TranslationDirection
}

export interface TranslationResponse {
  translation: string
  highlights: TranslationHighlight[]
  /** Số lượt dịch còn lại hôm nay (tính theo ngày của người dùng). */
  remainingToday: number
}

/** Giới hạn độ dài văn bản nguồn (PRD 4.7). */
export const TRANSLATE_MAX_LENGTH = 500

export function translateText(body: TranslationRequest): Promise<TranslationResponse> {
  return apiRequest<TranslationResponse>('/translations', { method: 'POST', body })
}
