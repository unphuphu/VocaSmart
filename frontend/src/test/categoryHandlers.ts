import { http, HttpResponse } from 'msw'

import type { CategoryFilter, CategorySummary, Word } from '@/features/vocabulary/api'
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

export function word(overrides: Partial<Word> & { term: string; categoryId: string }): Word {
  return {
    id: crypto.randomUUID(),
    categoryName: '',
    partOfSpeech: null,
    meaning: 'nghĩa',
    example: null,
    exampleMeaning: null,
    box: 0,
    mastered: false,
    dueToday: true,
    nextReviewAt: '2026-12-05T02:00:00Z',
    lastReviewedAt: null,
    createdAt: '2026-12-05T02:00:00Z',
    ...overrides,
  }
}

interface WordBody {
  categoryId: string
  term: string
  partOfSpeech?: Word['partOfSpeech']
  meaning: string
  example?: string
  exampleMeaning?: string
}

function fromBody(body: WordBody) {
  return {
    categoryId: body.categoryId,
    term: body.term,
    partOfSpeech: body.partOfSpeech ?? null,
    meaning: body.meaning,
    example: body.example ?? null,
    exampleMeaning: body.exampleMeaning ?? null,
  }
}

/** Bỏ dấu và chữ hoa để lọc giống backend (`immutable_unaccent(lower(...))`). */
const fold = (text: string) =>
  text.normalize('NFD').replace(/\p{Diacritic}/gu, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase()

/**
 * Backend giả của API danh mục, giữ trạng thái trong bộ nhớ để test thấy danh sách đổi sau khi tạo, sửa, xóa.
 * `store` trả về để test kiểm tra hoặc sửa trực tiếp.
 */
export function categoryHandlers(initial: CategorySummary[] = [], initialWords: Word[] = []) {
  const store = [...initial]
  const words = [...initialWords]
  const matches = (filter: CategoryFilter) => (c: CategorySummary) =>
    filter === 'ALL' || (filter === 'DUE_TODAY' ? c.dueCount > 0 : c.mastered)
  const duplicated = (name: string, exceptId?: string) =>
    store.some((c) => c.id !== exceptId && c.name.toLowerCase() === name.toLowerCase())

  const wordDuplicated = (body: WordBody, exceptId?: string) =>
    words.some(
      (w) => w.id !== exceptId && w.categoryId === body.categoryId && w.term.toLowerCase() === body.term.toLowerCase(),
    )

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
    http.get('/api/v1/categories/:id/words', ({ params, request }) => {
      if (!store.some((c) => c.id === params.id)) return problem(404, 'NOT_FOUND')
      const url = new URL(request.url)
      const page = Number(url.searchParams.get('page') ?? '0')
      const size = Number(url.searchParams.get('size') ?? '10')
      const q = fold(url.searchParams.get('q') ?? '')
      const matching = words.filter(
        (w) => w.categoryId === params.id && (!q || fold(w.term).includes(q) || fold(w.meaning).includes(q)),
      )
      return HttpResponse.json({
        items: matching.slice(page * size, page * size + size),
        page,
        size,
        totalItems: matching.length,
        totalPages: Math.ceil(matching.length / size),
      })
    }),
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
    http.get('/api/v1/words/recent', ({ request }) => {
      const limit = Number(new URL(request.url).searchParams.get('limit') ?? '5')
      return HttpResponse.json(words.slice(0, limit))
    }),
    http.get('/api/v1/words/:id', ({ params }) => {
      const found = words.find((w) => w.id === params.id)
      return found ? HttpResponse.json(found) : problem(404, 'NOT_FOUND')
    }),
    http.post('/api/v1/words', async ({ request }) => {
      const body = (await request.json()) as WordBody
      const owner = store.find((c) => c.id === body.categoryId)
      if (!owner) return problem(404, 'NOT_FOUND')
      if (wordDuplicated(body)) return problem(409, 'WORD_DUPLICATED')
      const created = word({ ...fromBody(body), categoryName: owner.name, createdAt: new Date().toISOString() })
      words.unshift(created)
      owner.wordCount += 1
      owner.dueCount += 1
      return HttpResponse.json(created, { status: 201 })
    }),
    http.put('/api/v1/words/:id', async ({ params, request }) => {
      const index = words.findIndex((w) => w.id === params.id)
      const body = (await request.json()) as WordBody
      const owner = store.find((c) => c.id === body.categoryId)
      if (index < 0 || !owner) return problem(404, 'NOT_FOUND')
      if (wordDuplicated(body, String(params.id))) return problem(409, 'WORD_DUPLICATED')
      words[index] = { ...words[index]!, ...fromBody(body), categoryName: owner.name }
      return HttpResponse.json(words[index])
    }),
    http.delete('/api/v1/words/:id', ({ params }) => {
      const index = words.findIndex((w) => w.id === params.id)
      if (index < 0) return problem(404, 'NOT_FOUND')
      words.splice(index, 1)
      return new HttpResponse(null, { status: 204 })
    }),
    http.delete('/api/v1/categories/:id', ({ params }) => {
      const index = store.findIndex((c) => c.id === params.id)
      if (index < 0) return problem(404, 'NOT_FOUND')
      const [removed] = store.splice(index, 1)
      return HttpResponse.json({ deletedWords: removed!.wordCount })
    }),
  ]
  return { handlers, store, words }
}
