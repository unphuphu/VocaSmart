import { http, HttpResponse } from 'msw'

import type { CategoryFilter, CategorySummary } from '@/features/vocabulary/api'
import { problem } from '@/test/authHandlers'

export function category(overrides: Partial<CategorySummary> & { name: string }): CategorySummary {
  return {
    id: crypto.randomUUID(),
    description: null,
    wordCount: 0,
    dueCount: 0,
    masteredCount: 0,
    masteredPercent: 0,
    mastered: false,
    completedToday: false,
    ...overrides,
  }
}

/**
 * Backend giả của API danh mục, giữ trạng thái trong bộ nhớ để test thấy danh sách đổi sau khi tạo, sửa, xóa.
 * `store` trả về để test kiểm tra hoặc sửa trực tiếp.
 */
export function categoryHandlers(initial: CategorySummary[] = []) {
  const store = [...initial]
  const matches = (filter: CategoryFilter) => (c: CategorySummary) =>
    filter === 'ALL' || (filter === 'DUE_TODAY' ? c.dueCount > 0 : c.mastered)
  const duplicated = (name: string, exceptId?: string) =>
    store.some((c) => c.id !== exceptId && c.name.toLowerCase() === name.toLowerCase())

  const handlers = [
    http.get('/api/v1/categories', ({ request }) => {
      const filter = (new URL(request.url).searchParams.get('filter') ?? 'ALL') as CategoryFilter
      return HttpResponse.json({
        items: store.filter(matches(filter)),
        counts: {
          all: store.length,
          dueToday: store.filter(matches('DUE_TODAY')).length,
          mastered: store.filter(matches('MASTERED')).length,
        },
      })
    }),
    http.get('/api/v1/categories/options', () =>
      HttpResponse.json(store.map(({ id, name, wordCount, dueCount }) => ({ id, name, wordCount, dueCount }))),
    ),
    http.get('/api/v1/categories/:id', ({ params }) => {
      const found = store.find((c) => c.id === params.id)
      return found ? HttpResponse.json(found) : problem(404, 'NOT_FOUND')
    }),
    http.post('/api/v1/categories', async ({ request }) => {
      const body = (await request.json()) as { name: string; description?: string }
      if (duplicated(body.name)) return problem(409, 'CATEGORY_NAME_DUPLICATED')
      const created = category({ name: body.name, description: body.description ?? null })
      store.unshift(created)
      return HttpResponse.json(created, { status: 201 })
    }),
    http.put('/api/v1/categories/:id', async ({ params, request }) => {
      const index = store.findIndex((c) => c.id === params.id)
      if (index < 0) return problem(404, 'NOT_FOUND')
      const body = (await request.json()) as { name: string; description?: string }
      if (duplicated(body.name, String(params.id))) return problem(409, 'CATEGORY_NAME_DUPLICATED')
      store[index] = { ...store[index]!, name: body.name, description: body.description ?? null }
      return HttpResponse.json(store[index])
    }),
    http.delete('/api/v1/categories/:id', ({ params }) => {
      const index = store.findIndex((c) => c.id === params.id)
      if (index < 0) return problem(404, 'NOT_FOUND')
      const [removed] = store.splice(index, 1)
      return HttpResponse.json({ deletedWords: removed!.wordCount })
    }),
  ]
  return { handlers, store }
}
