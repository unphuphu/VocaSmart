import { http, HttpResponse } from 'msw'

import type { GrammarStatus, GrammarTopic } from '@/features/grammar/api'
import { problem } from '@/test/authHandlers'

export function tense(n: number, overrides: Partial<GrammarTopic> & { titleVi: string; titleEn: string }): GrammarTopic {
  return {
    id: `00000000-0000-4000-a000-${String(n).padStart(12, '0')}`,
    kind: 'TENSE',
    title: `${overrides.titleVi} (${overrides.titleEn})`,
    formula: 'S + V',
    description: 'Mô tả thì',
    example: 'Example sentence.\n(Câu ví dụ.)',
    exampleEn: 'Example sentence.',
    exampleVi: 'Câu ví dụ.',
    status: 'NOT_STARTED',
    ...overrides,
  }
}

export function structure(overrides: Partial<GrammarTopic> & { title: string }): GrammarTopic {
  return {
    id: crypto.randomUUID(),
    kind: 'CUSTOM',
    titleVi: overrides.title,
    titleEn: null,
    formula: 'S + be + V3',
    description: 'Mô tả cấu trúc',
    example: 'It was done.\n(Nó đã được làm.)',
    exampleEn: 'It was done.',
    exampleVi: 'Nó đã được làm.',
    status: 'NOT_STARTED',
    ...overrides,
  }
}

/**
 * Backend giả của API ngữ pháp, giữ trạng thái trong bộ nhớ để test thấy huy hiệu đổi sau khi đổi trạng thái học
 * và thẻ biến mất sau khi xóa. `requests` ghi lại các lời gọi thay đổi dữ liệu.
 */
export function grammarHandlers(initial: GrammarTopic[]) {
  const store = initial.map((topic) => ({ ...topic }))
  const requests: { method: string; path: string; body?: unknown }[] = []
  const counts = () => ({
    tenses: store.filter((t) => t.kind === 'TENSE').length,
    structures: store.filter((t) => t.kind === 'CUSTOM').length,
  })

  const handlers = [
    http.get('/api/v1/grammar', ({ request }) => {
      const kind = new URL(request.url).searchParams.get('kind') ?? 'TENSE'
      return HttpResponse.json({ items: store.filter((t) => t.kind === kind), counts: counts() })
    }),
    http.get('/api/v1/grammar/:id', ({ params }) => {
      const topic = store.find((t) => t.id === params.id)
      return topic ? HttpResponse.json(topic) : problem(404, 'NOT_FOUND')
    }),
    http.put('/api/v1/grammar/:id/progress', async ({ params, request }) => {
      const body = (await request.json()) as { status: GrammarStatus }
      requests.push({ method: 'PUT', path: `/grammar/${String(params.id)}/progress`, body })
      const topic = store.find((t) => t.id === params.id)
      if (!topic) return problem(404, 'NOT_FOUND')
      topic.status = body.status
      return HttpResponse.json(topic)
    }),
    http.delete('/api/v1/grammar/:id', ({ params }) => {
      requests.push({ method: 'DELETE', path: `/grammar/${String(params.id)}` })
      const index = store.findIndex((t) => t.id === params.id)
      if (index < 0) return problem(404, 'NOT_FOUND')
      if (store[index]!.kind === 'TENSE') return problem(403, 'GRAMMAR_READONLY')
      store.splice(index, 1)
      return new HttpResponse(null, { status: 204 })
    }),
  ]
  return { handlers, store, requests }
}
