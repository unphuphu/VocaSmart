import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

/** Kiểu sinh từ OpenAPI (`npm run gen:api`); backend luôn trả đủ trường nên ép lại cho chặt. */
export type TranslationDirection = Schemas['TranslationRequest']['direction']
export type TranslationRequest = Schemas['TranslationRequest']

/** Từ loại backend chuẩn hóa về chữ hoa (`NOUN`, `PHRASAL_VERB`...) hoặc bỏ trường nếu không hợp lệ. */
export type HighlightPartOfSpeech = 'VERB' | 'NOUN' | 'ADJECTIVE' | 'ADVERB' | 'PHRASAL_VERB' | 'PHRASE'

/** `term` luôn là tiếng Anh, `meaning` là tiếng Việt ở cả hai chiều dịch (prompt dịch, kiến trúc 8.5). */
export type TranslationHighlight = Required<Omit<Schemas['Highlight'], 'partOfSpeech'>> & {
  partOfSpeech?: HighlightPartOfSpeech
}

export type TranslationResponse = Omit<Required<Schemas['TranslationResponse']>, 'highlights'> & {
  highlights: TranslationHighlight[]
}

/** Giới hạn độ dài văn bản nguồn (PRD 4.7). */
export const TRANSLATE_MAX_LENGTH = 500

export function translateText(body: TranslationRequest): Promise<TranslationResponse> {
  return apiRequest<TranslationResponse>('/translations', { method: 'POST', body })
}
