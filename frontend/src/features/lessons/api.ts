import type { GrammarTopic } from '@/features/grammar/api'
import type { Word } from '@/features/vocabulary/api'
import { apiRequest } from '@/lib/api/client'

/**
 * API buổi học (docs/API_DESCRIPTION.md mục 13, kiến trúc mục 4.5, 5.3a). Kiểu viết tay theo DTO backend
 * (`lesson.dto`); chạy `npm run gen:api` với backend `dev` để đối chiếu với `schema.d.ts`.
 */

export type LessonStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'DONE'

export interface LessonSummary {
  session: number
  title: string
  studiedFrom: string | null
  studiedTo: string | null
  status: LessonStatus
  wordCount: number
  masteredCount: number
  masteredPercent: number
  dueCount: number
  grammarCount: number
  tenseCount: number
}

export interface Roadmap {
  /** Buổi đang học; `null` khi chưa nhập buổi nào. */
  current: number | null
  currentTitle: string | null
  /** Buổi tiếp theo cần nhập; `null` khi đã tới buổi cuối. */
  next: number | null
  done: number
  imported: number
  total: number
}

export interface LessonList {
  items: LessonSummary[]
  counts: { all: number; notStarted: number; inProgress: number; done: number }
  roadmap: Roadmap
}

export interface LessonTopic {
  categoryId: string
  categoryName: string
  words: Word[]
}

export interface LessonDetail {
  /** Dùng cho phạm vi ôn `LESSON`. */
  lessonId: string
  lesson: LessonSummary
  prevSession: number | null
  nextSession: number | null
  topics: LessonTopic[]
  grammar: GrammarTopic[]
  tenses: GrammarTopic[]
}

const BASE = '/lessons'

export function fetchLessons(status: LessonStatus | null, signal?: AbortSignal): Promise<LessonList> {
  return apiRequest<LessonList>(status ? `${BASE}?status=${status}` : BASE, { signal })
}

export function fetchLesson(session: number, signal?: AbortSignal): Promise<LessonDetail> {
  return apiRequest<LessonDetail>(`${BASE}/${session}`, { signal })
}

export function updateLessonStatus(session: number, status: LessonStatus): Promise<LessonSummary> {
  return apiRequest<LessonSummary>(`${BASE}/${session}/status`, { method: 'PUT', body: { status } })
}

export function deleteLesson(session: number): Promise<void> {
  return apiRequest<void>(`${BASE}/${session}`, { method: 'DELETE' })
}
