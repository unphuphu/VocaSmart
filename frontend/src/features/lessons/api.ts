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
  /** Điểm luyện tập cao nhất (0–100); `null` khi chưa làm xong bộ nào (Q63). */
  practiceBestPercent: number | null
  /** Ngày luyện tập gần nhất `YYYY-MM-DD` theo múi giờ người dùng; `null` khi chưa luyện tập. */
  lastPracticedOn: string | null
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
  /** Buổi để *Học tiếp*: buổi nhỏ nhất Đang học, không có thì buổi nhỏ nhất Chưa học; `null` khi đã học hết (Q63). */
  resume: number | null
  resumeTitle: string | null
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

// ------------------------------------------------------------------ luyện tập theo buổi (API_DESCRIPTION mục 14)

export type PracticeType =
  | 'MEANING'
  | 'LISTEN'
  | 'TERM'
  | 'CLOZE'
  | 'PART5'
  | 'PART2'
  | 'SPELL'
  | 'DICTATION'
  | 'ORDER'

/** Dạng trả lời bằng phương án; SPELL, DICTATION gõ chữ, ORDER xếp câu. */
export const CHOICE_TYPES: readonly PracticeType[] = ['MEANING', 'LISTEN', 'TERM', 'CLOZE', 'PART5', 'PART2']

export interface PracticeQuestion {
  index: number
  type: PracticeType
  /** Từ của câu; `null` với ORDER, PART5, PART2. */
  wordId: string | null
  /**
   * Từ (MEANING, LISTEN, DICTATION; LISTEN và DICTATION chỉ đọc bằng giọng nói), nghĩa (TERM, SPELL), câu có chỗ
   * trống `___` (CLOZE, PART5), câu nghe (PART2, chỉ đọc bằng giọng nói) hoặc nghĩa của câu cần xếp (ORDER).
   */
  prompt: string | null
  /** Chữ cái đầu và số chữ cái (SPELL, DICTATION). */
  hint: string | null
  options: string[]
  /** Các mảnh câu đã xáo (ORDER). */
  tokens: string[]
}

/** Bộ câu không kèm đáp án; chấm bằng {@link checkPractice} với `seed` và `count` của bộ. */
export interface PracticeSet {
  session: number
  seed: number
  count: number
  wordCount: number
  exerciseCount: number
  questions: PracticeQuestion[]
}

/** Trắc nghiệm gửi `choice`; gõ từ và xếp câu gửi `answer`; thiếu cả hai là bỏ qua (chấm sai). */
export interface PracticeCheckRequest {
  seed: number
  count: number
  index: number
  choice?: number
  answer?: string
}

export interface PracticeCheckResult {
  index: number
  correct: boolean
  /** Phương án đúng (trắc nghiệm), `null` với dạng gõ và xếp câu. */
  answer: number | null
  answerText: string
  term: string | null
  meaning: string | null
  example: string | null
  exampleMeaning: string | null
  explanation: string | null
}

/** Nộp cả bộ khi làm xong (Q63); câu không có trong `answers` là bỏ qua. */
export interface PracticeFinishRequest {
  seed: number
  count: number
  answers: { index: number; choice?: number; answer?: string }[]
}

export interface PracticeFinishResult {
  correct: number
  total: number
  percent: number
  /** Bộ từ 20 câu và đúng từ 80%. */
  passed: boolean
  status: LessonStatus
  /** `true` khi lần nộp này chuyển buổi sang Đã học. */
  statusChanged: boolean
}

export function createPractice(session: number, count: number): Promise<PracticeSet> {
  return apiRequest<PracticeSet>(`${BASE}/${session}/practice`, { method: 'POST', body: { count } })
}

export function checkPractice(session: number, body: PracticeCheckRequest): Promise<PracticeCheckResult> {
  return apiRequest<PracticeCheckResult>(`${BASE}/${session}/practice/check`, { method: 'POST', body })
}

export function finishPractice(session: number, body: PracticeFinishRequest): Promise<PracticeFinishResult> {
  return apiRequest<PracticeFinishResult>(`${BASE}/${session}/practice/finish`, { method: 'POST', body })
}
