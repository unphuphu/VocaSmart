import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

export type ShadowingTopic = NonNullable<Schemas['ShadowingLessonSummary']['topic']>

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt (API_DESCRIPTION mục 9). */
export type ShadowingAttempt = Required<Schemas['ShadowingAttemptResponse']>

export type ShadowingLessonSummary = Omit<Required<Schemas['ShadowingLessonSummary']>, 'lastAttempt'> & {
  lastAttempt: ShadowingAttempt | null
}

export type ShadowingSentence = Omit<Required<Schemas['ShadowingSentenceResponse']>, 'audioUrl'> & {
  /** `null` ⇒ dùng giọng trình duyệt (kiến trúc mục 9.5). */
  audioUrl: string | null
}

export type ShadowingLesson = Omit<Required<Schemas['ShadowingLessonResponse']>, 'sentences' | 'lastAttempt'> & {
  sentences: ShadowingSentence[]
  lastAttempt: ShadowingAttempt | null
}

export type SentenceScoreRequest = Schemas['SentenceScoreRequest']
export type ShadowingAttemptRequest = Schemas['ShadowingAttemptRequest']

/** Mọi bài, theo thứ tự chủ đề `OFFICE`, `IELTS`, `DAILY` rồi thứ tự bài; lọc chủ đề ở frontend. */
export function fetchShadowingLessons(signal?: AbortSignal): Promise<{ items: ShadowingLessonSummary[] }> {
  return apiRequest<{ items: ShadowingLessonSummary[] }>('/shadowing/lessons', { signal })
}

export function fetchShadowingLesson(id: string, signal?: AbortSignal): Promise<ShadowingLesson> {
  return apiRequest<ShadowingLesson>(`/shadowing/lessons/${encodeURIComponent(id)}`, { signal })
}

export function submitShadowingAttempt(id: string, body: ShadowingAttemptRequest): Promise<ShadowingAttempt> {
  return apiRequest<ShadowingAttempt>(`/shadowing/lessons/${encodeURIComponent(id)}/attempts`, {
    method: 'POST',
    body,
  })
}
