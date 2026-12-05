import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

export type PartOfSpeech = NonNullable<Schemas['SampleCard']['partOfSpeech']>

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt. */
export interface SampleCard {
  wordId: string
  term: string
  partOfSpeech: PartOfSpeech | null
  meaning: string
  example: string | null
  exampleMeaning: string | null
  categoryId: string
  categoryName: string
}

export type DashboardCategory = Required<Schemas['DashboardCategory']>

export type CurrentTense = Required<Schemas['CurrentTense']>

export interface GrammarSummary {
  tenseCount: number
  structureCount: number
  learnedTenses: number
  /** `null` khi mọi thì đã `LEARNED`. */
  currentTense: CurrentTense | null
}

export interface Dashboard {
  displayName: string
  /** Ngày hiện tại theo múi giờ người dùng, dạng `YYYY-MM-DD`. */
  today: string
  dueToday: number
  reviewedToday: number
  dailyGoal: number
  totalWords: number
  categoryCount: number
  /** Từ đến hạn sớm nhất; không có từ đến hạn ⇒ `null`. */
  sampleCard: SampleCard | null
  categories: DashboardCategory[]
  grammar: GrammarSummary
}

export interface StudyCalendarData {
  /** `YYYY-MM`. */
  month: string
  today: string
  studiedDates: string[]
  studiedDays: number
  totalDays: number
}

export function fetchDashboard(signal?: AbortSignal): Promise<Dashboard> {
  return apiRequest<Dashboard>('/dashboard', { signal })
}

/** `month` bỏ trống ⇒ tháng hiện tại theo múi giờ người dùng. */
export function fetchCalendar(month: string | null, signal?: AbortSignal): Promise<StudyCalendarData> {
  const query = month ? `?month=${encodeURIComponent(month)}` : ''
  return apiRequest<StudyCalendarData>(`/dashboard/calendar${query}`, { signal })
}
