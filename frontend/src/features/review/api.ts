import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

export type ReviewMode = NonNullable<Schemas['ReviewSessionView']['mode']>
/** `LESSON`: mọi từ của một buổi học (Phase 9, API mục 4.2); OpenAPI cũ chưa có nên thêm tay. */
export type ReviewScope = NonNullable<Schemas['ReviewSessionView']['scope']> | 'LESSON'
export type SessionStatus = NonNullable<Schemas['ReviewSessionView']['status']>
export type FlashcardRating = NonNullable<Schemas['AnswerRequest']['flashcardRating']>
export type WordStatus = NonNullable<Schemas['AnswerResult']['wordStatus']>

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt. */
export interface ScopeOption {
  scope: ReviewScope
  categoryId: string | null
  categoryName: string | null
  /** Số từ phiên sẽ có (đã áp trần 50, hoặc 10 với chế độ ngẫu nhiên). */
  count: number
}

export interface CurrentItem {
  itemId: string
  position: number
  term: string
  partOfSpeech: string | null
  categoryName: string
  example: string | null
  /** Chỉ có ở Flashcard. */
  meaning?: string
  exampleMeaning?: string
}

export interface ItemSummary {
  itemId: string
  position: number
  term: string
  answered: boolean
  correct: boolean | null
}

export type SessionStats = Required<Schemas['SessionStats']>

export interface ReviewSessionView {
  /** `null` khi phạm vi rỗng (không tạo phiên). */
  id: string | null
  mode: ReviewMode
  scope: ReviewScope
  categoryId: string | null
  categoryName: string | null
  status: SessionStatus | null
  total: number
  answered: number
  /** Số thứ tự (từ 1) của từ hiện tại trong "k / N". */
  position: number
  current: CurrentItem | null
  upcoming: string[]
  items: ItemSummary[]
  stats: SessionStats
  /** Buổi học của phạm vi `LESSON`; `null` với phạm vi khác. */
  lessonId?: string | null
  lessonSession?: number | null
}

export interface AnswerResult {
  correct: boolean
  meaning: string
  example: string | null
  exampleMeaning: string | null
  boxBefore: number
  boxAfter: number
  wordStatus: WordStatus
  session: ReviewSessionView
}

export interface SummaryRow {
  itemId: string
  position: number
  term: string
  meaning: string | null
  answered: boolean
  answerText: string | null
  flashcardRating: FlashcardRating | null
  correct: boolean | null
  wordStatus: WordStatus | null
}

export interface SessionSummary {
  id: string
  mode: ReviewMode
  scope: ReviewScope
  categoryId: string | null
  categoryName: string | null
  status: SessionStatus
  total: number
  stats: SessionStats
  wrongCount: number
  rows: SummaryRow[]
}

export interface CreateSessionRequest {
  mode: ReviewMode
  scope: ReviewScope
  categoryId: string | null
  /** Bắt buộc với phạm vi `LESSON`. */
  lessonId?: string
}

export type AnswerRequest =
  | { itemId: string; answerText: string }
  | { itemId: string; flashcardRating: FlashcardRating }

const BASE = '/review-sessions'

export function fetchScopes(mode: ReviewMode, signal?: AbortSignal): Promise<ScopeOption[]> {
  return apiRequest<ScopeOption[]>(`${BASE}/scopes?mode=${mode}`, { signal })
}

export function createSession(body: CreateSessionRequest): Promise<ReviewSessionView> {
  return apiRequest<ReviewSessionView>(BASE, { method: 'POST', body })
}

/** Phiên đang làm; backend trả 204 khi không có ⇒ `null`. */
export async function fetchActiveSession(signal?: AbortSignal): Promise<ReviewSessionView | null> {
  return (await apiRequest<ReviewSessionView | undefined>(`${BASE}/active`, { signal })) ?? null
}

export function fetchSession(id: string, signal?: AbortSignal): Promise<ReviewSessionView> {
  return apiRequest<ReviewSessionView>(`${BASE}/${encodeURIComponent(id)}`, { signal })
}

export function submitAnswer(sessionId: string, body: AnswerRequest): Promise<AnswerResult> {
  return apiRequest<AnswerResult>(`${BASE}/${encodeURIComponent(sessionId)}/answers`, { method: 'POST', body })
}

export function fetchSummary(id: string, signal?: AbortSignal): Promise<SessionSummary> {
  return apiRequest<SessionSummary>(`${BASE}/${encodeURIComponent(id)}/summary`, { signal })
}

export function retryWrong(id: string): Promise<ReviewSessionView> {
  return apiRequest<ReviewSessionView>(`${BASE}/${encodeURIComponent(id)}/retry-wrong`, { method: 'POST' })
}
