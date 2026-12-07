import type { ShadowingLessonSummary, ShadowingTopic } from '@/features/shadowing/api'

/** Thứ tự chủ đề hiển thị (API_DESCRIPTION mục 9: không theo chữ cái). */
export const TOPICS: ShadowingTopic[] = ['OFFICE', 'IELTS', 'DAILY']

/** Tốc độ phát của trình phát (PRD 4.8). */
export const SPEEDS = [0.75, 1, 1.25] as const
export type Speed = (typeof SPEEDS)[number]

/** Giá trị `?topic=` của `/shadowing` (kiến trúc mục 9.2) ứng với `topic` của API. */
export const TOPIC_PARAM: Record<ShadowingTopic, string> = { OFFICE: 'office', IELTS: 'ielts', DAILY: 'daily' }

export function parseTopic(value: string | null): ShadowingTopic {
  return TOPICS.find((topic) => TOPIC_PARAM[topic] === value) ?? 'OFFICE'
}

/** `/shadowing?topic=&lesson=` của một bài. */
export function lessonPath(lesson: Pick<ShadowingLessonSummary, 'id' | 'topic'>): string {
  return `/shadowing?topic=${TOPIC_PARAM[lesson.topic]}&lesson=${lesson.id}`
}

/**
 * Bài đang mở: `?lesson=` nếu thuộc chủ đề đang chọn, không thì bài đầu tiên của chủ đề. `?lesson=` của chủ đề
 * khác bị bỏ qua để chip chủ đề và bài đang luyện luôn khớp nhau.
 */
export function pickLesson(
  lessons: ShadowingLessonSummary[],
  lessonId: string | null,
): ShadowingLessonSummary | undefined {
  return lessons.find((lesson) => lesson.id === lessonId) ?? lessons[0]
}
