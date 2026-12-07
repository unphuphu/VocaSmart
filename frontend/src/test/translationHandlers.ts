import { http, HttpResponse } from 'msw'

import type { TranslationRequest, TranslationResponse } from '@/features/translation/api'
import { ME, problem } from '@/test/authHandlers'

/** `GET /auth/me` có cờ Dịch bật. */
export function translationEnabledMe() {
  return http.get('/api/v1/auth/me', () =>
    HttpResponse.json({ ...ME, features: { ...ME.features, translation: true } }),
  )
}

export const SAMPLE_RESULT: TranslationResponse = {
  translation: 'Chúng ta cần tinh gọn quy trình tiếp nhận nhân sự mới.',
  highlights: [
    { term: 'streamline', meaning: 'tinh gọn', partOfSpeech: 'VERB' },
    { term: 'onboarding', meaning: 'tiếp nhận nhân sự' },
  ],
  remainingToday: 99,
}

/**
 * Backend giả của `POST /translations` (kiến trúc 8.5): trả `result` hoặc lỗi `failWith`.
 * `requests` ghi các body đã gửi.
 */
export function translationHandlers({
  result = SAMPLE_RESULT,
  failWith,
}: { result?: TranslationResponse; failWith?: { status: number; code: string } } = {}) {
  const requests: TranslationRequest[] = []
  const handlers = [
    http.post('/api/v1/translations', async ({ request }) => {
      requests.push((await request.json()) as TranslationRequest)
      return failWith ? problem(failWith.status, failWith.code) : HttpResponse.json(result)
    }),
  ]
  return { handlers, requests }
}
