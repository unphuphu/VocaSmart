import { http, HttpResponse } from 'msw'

import type {
  ShadowingAttempt,
  ShadowingAttemptRequest,
  ShadowingLesson,
  ShadowingLessonSummary,
  ShadowingTopic,
} from '@/features/shadowing/api'
import { ME, problem } from '@/test/authHandlers'

let counter = 0

export function sentence(position: number, textEn: string, textVi: string, durationMs = 4000, audioUrl: string | null = null) {
  return { position, textEn, textVi, durationMs, audioUrl }
}

export function lesson(
  topic: ShadowingTopic,
  title: string,
  sentences: ShadowingLesson['sentences'],
  lastAttempt: ShadowingAttempt | null = null,
): ShadowingLesson {
  counter += 1
  return {
    id: `00000000-0000-4000-b000-${String(counter).padStart(12, '0')}`,
    topic,
    title,
    accent: 'en-US',
    sentenceCount: sentences.length,
    durationMs: sentences.reduce((sum, item) => sum + item.durationMs, 0),
    sentences,
    lastAttempt,
  }
}

function summary({ sentences: _sentences, ...rest }: ShadowingLesson): ShadowingLessonSummary {
  return rest
}

const average = (values: number[]) => Math.round(values.reduce((sum, value) => sum + value, 0) / values.length)

/** `GET /auth/me` có cờ Shadowing bật. */
export function shadowingEnabledMe(streak = ME.streak) {
  return http.get('/api/v1/auth/me', () =>
    HttpResponse.json({ ...ME, streak, features: { ...ME.features, shadowing: true } }),
  )
}

/**
 * Backend giả của API Shadowing (API_DESCRIPTION mục 9), giữ lượt gần nhất trong bộ nhớ. `requests` ghi các lần
 * nộp điểm; `calls` đếm số lần gọi từng loại để kiểm tra việc làm mới cache.
 */
export function shadowingHandlers(lessons: ShadowingLesson[]) {
  const store = lessons.map((item) => ({ ...item }))
  const requests: { lessonId: string; body: ShadowingAttemptRequest }[] = []
  const calls = { list: 0, detail: 0 }

  const handlers = [
    http.get('/api/v1/shadowing/lessons', () => {
      calls.list += 1
      return HttpResponse.json({ items: store.map(summary) })
    }),
    http.get('/api/v1/shadowing/lessons/:id', ({ params }) => {
      calls.detail += 1
      const found = store.find((item) => item.id === params.id)
      return found ? HttpResponse.json(found) : problem(404, 'NOT_FOUND')
    }),
    http.post('/api/v1/shadowing/lessons/:id/attempts', async ({ params, request }) => {
      const body = (await request.json()) as ShadowingAttemptRequest
      const found = store.find((item) => item.id === params.id)
      if (!found) return problem(404, 'NOT_FOUND')
      requests.push({ lessonId: found.id, body })
      const attempt: ShadowingAttempt = {
        id: crypto.randomUUID(),
        lessonId: found.id,
        pronunciationScore: average(body.sentences.map((s) => s.pronunciationScore)),
        speedScore: average(body.sentences.map((s) => s.speedScore)),
        totalScore: average(body.sentences.map((s) => s.totalScore)),
        sentencesPracticed: body.sentences.length,
        createdAt: '2026-12-08T02:15:30Z',
      }
      found.lastAttempt = attempt
      return HttpResponse.json(attempt, { status: 201 })
    }),
  ]
  return { handlers, store, requests, calls }
}
