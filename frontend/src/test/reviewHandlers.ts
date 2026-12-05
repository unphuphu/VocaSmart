import { http, HttpResponse } from 'msw'

import type {
  AnswerResult,
  CreateSessionRequest,
  FlashcardRating,
  ReviewMode,
  ReviewScope,
  ReviewSessionView,
  ScopeOption,
  SessionStats,
  SessionSummary,
  WordStatus,
} from '@/features/review/api'
import { problem } from '@/test/authHandlers'

export interface FakeWord {
  term: string
  meaning: string
  example?: string | null
  exampleMeaning?: string | null
  categoryName?: string
  partOfSpeech?: string | null
  box?: number
}

interface FakeItem {
  itemId: string
  position: number
  word: Required<FakeWord>
  answerText: string | null
  flashcardRating: FlashcardRating | null
  correct: boolean | null
  boxAfter: number | null
}

interface FakeSession {
  id: string
  mode: ReviewMode
  scope: ReviewScope
  categoryId: string | null
  categoryName: string | null
  status: 'IN_PROGRESS' | 'COMPLETED' | 'ABANDONED'
  items: FakeItem[]
}

const fold = (text: string) =>
  text.normalize('NFD').replace(/\p{Diacritic}/gu, '').replace(/đ/g, 'd').toLowerCase().trim()

function fullWord(word: FakeWord): Required<FakeWord> {
  return {
    example: null,
    exampleMeaning: null,
    categoryName: 'Du lịch',
    partOfSpeech: null,
    box: 0,
    ...word,
  }
}

function status(box: number): WordStatus {
  if (box <= 0) return 'NOT_REMEMBERED'
  return box < 3 ? 'NEEDS_REVIEW' : 'MASTERED'
}

export function stats(items: FakeItem[]): SessionStats {
  const answered = items.filter((item) => item.correct !== null)
  const correct = answered.filter((item) => item.correct).length
  const count = (s: WordStatus) => answered.filter((item) => status(item.boxAfter ?? 0) === s).length
  return {
    answered: answered.length,
    correct,
    percentCorrect: answered.length === 0 ? 0 : Math.floor((correct * 100) / answered.length),
    mastered: count('MASTERED'),
    needsReview: count('NEEDS_REVIEW'),
    notRemembered: count('NOT_REMEMBERED'),
  }
}

/** Dựng `ReviewSessionView` giống backend: chế độ gõ nghĩa không có nghĩa của từ hiện tại. */
export function view(session: FakeSession): ReviewSessionView {
  const pending = session.items.filter((item) => item.correct === null)
  const current = pending[0]
  const answered = session.items.length - pending.length
  const flashcard = session.mode === 'FLASHCARD'
  return {
    id: session.id,
    mode: session.mode,
    scope: session.scope,
    categoryId: session.categoryId,
    categoryName: session.categoryName,
    status: session.status,
    total: session.items.length,
    answered,
    position: current ? answered + 1 : session.items.length,
    current: current
      ? {
          itemId: current.itemId,
          position: current.position,
          term: current.word.term,
          partOfSpeech: current.word.partOfSpeech,
          categoryName: current.word.categoryName,
          example: current.word.example,
          ...(flashcard
            ? {
                meaning: current.word.meaning,
                ...(current.word.exampleMeaning ? { exampleMeaning: current.word.exampleMeaning } : {}),
              }
            : {}),
        }
      : null,
    upcoming: pending.slice(1, 4).map((item) => item.word.term),
    items: session.items.map((item) => ({
      itemId: item.itemId,
      position: item.position,
      term: item.word.term,
      answered: item.correct !== null,
      correct: item.correct,
    })),
    stats: stats(session.items),
  }
}

export function emptyView(mode: ReviewMode, scope: ReviewScope): ReviewSessionView {
  return {
    id: null,
    mode,
    scope,
    categoryId: null,
    categoryName: null,
    status: null,
    total: 0,
    answered: 0,
    position: 0,
    current: null,
    upcoming: [],
    items: [],
    stats: stats([]),
  }
}

export function defaultScopes(mode: ReviewMode, count: number): ScopeOption[] {
  switch (mode) {
    case 'FLASHCARD':
      return [
        { scope: 'DUE_TODAY', categoryId: null, categoryName: null, count },
        { scope: 'DUE_TODAY', categoryId: 'cat-travel', categoryName: 'Du lịch', count },
      ]
    case 'DAILY':
      return [
        { scope: 'LEARNED_TODAY', categoryId: null, categoryName: null, count },
        { scope: 'DUE_TODAY', categoryId: null, categoryName: null, count },
        { scope: 'DUE_TODAY', categoryId: 'cat-travel', categoryName: 'Du lịch', count },
      ]
    case 'WEEKLY':
    case 'RANDOM':
      return [{ scope: 'ALL', categoryId: null, categoryName: null, count }]
    case 'CATEGORY':
      return [
        { scope: 'CATEGORY', categoryId: 'cat-travel', categoryName: 'Du lịch', count },
        { scope: 'CATEGORY', categoryId: 'cat-office', categoryName: 'Công sở', count: 0 },
      ]
  }
}

interface Options {
  words?: FakeWord[]
  scopes?: (mode: ReviewMode) => ScopeOption[]
  /** Có sẵn một phiên đang làm (để thử tiếp tục phiên sau khi tải lại trang). */
  active?: { mode: ReviewMode; scope: ReviewScope; answered?: number; outcomes?: boolean[] }
}

/** Backend ôn tập trong bộ nhớ cho test: tạo phiên, chấm, tổng hợp, ôn lại từ sai. */
export function reviewHandlers({ words = [], scopes, active }: Options = {}) {
  const sessions: FakeSession[] = []
  const created: CreateSessionRequest[] = []
  const answers: unknown[] = []

  function start(mode: ReviewMode, scope: ReviewScope, categoryId: string | null, list: Required<FakeWord>[]) {
    sessions.forEach((s) => {
      if (s.status === 'IN_PROGRESS') s.status = 'ABANDONED'
    })
    const session: FakeSession = {
      id: crypto.randomUUID(),
      mode,
      scope,
      categoryId,
      categoryName: categoryId ? 'Du lịch' : null,
      status: 'IN_PROGRESS',
      items: list.slice(0, 50).map((word, position) => ({
        itemId: crypto.randomUUID(),
        position,
        word,
        answerText: null,
        flashcardRating: null,
        correct: null,
        boxAfter: null,
      })),
    }
    sessions.push(session)
    return session
  }

  if (active) {
    const session = start(active.mode, active.scope, null, words.map(fullWord))
    // `outcomes[i]` là kết quả (đúng/sai) của từ thứ i; `answered` là số từ đầu tiên đã trả lời đúng.
    const outcomes = active.outcomes ?? Array.from({ length: active.answered ?? 0 }, () => true)
    outcomes.forEach((correct, index) => {
      const item = session.items[index]
      if (!item) return
      item.answerText = correct ? item.word.meaning : 'không biết'
      item.correct = correct
      item.boxAfter = correct ? item.word.box + 1 : 0
    })
    if (session.items.every((item) => item.correct !== null)) session.status = 'COMPLETED'
  }

  const find = (id: unknown) => sessions.find((s) => s.id === id)

  const handlers = [
    http.get('/api/v1/review-sessions/scopes', ({ request }) => {
      const mode = new URL(request.url).searchParams.get('mode') as ReviewMode
      return HttpResponse.json(scopes ? scopes(mode) : defaultScopes(mode, Math.min(words.length, 50)))
    }),
    http.get('/api/v1/review-sessions/active', () => {
      const session = sessions.find((s) => s.status === 'IN_PROGRESS')
      return session ? HttpResponse.json(view(session)) : new HttpResponse(null, { status: 204 })
    }),
    http.post('/api/v1/review-sessions', async ({ request }) => {
      const body = (await request.json()) as CreateSessionRequest
      created.push(body)
      if (words.length === 0) return HttpResponse.json(emptyView(body.mode, body.scope))
      return HttpResponse.json(view(start(body.mode, body.scope, body.categoryId, words.map(fullWord))))
    }),
    http.get('/api/v1/review-sessions/:id', ({ params }) => {
      const session = find(params.id)
      return session ? HttpResponse.json(view(session)) : problem(404, 'NOT_FOUND')
    }),
    http.post('/api/v1/review-sessions/:id/answers', async ({ params, request }) => {
      const session = find(params.id)
      if (!session) return problem(404, 'NOT_FOUND')
      const body = (await request.json()) as { itemId: string; answerText?: string; flashcardRating?: FlashcardRating }
      answers.push(body)
      const item = session.items.find((i) => i.itemId === body.itemId)
      if (!item) return problem(404, 'NOT_FOUND')
      const current = session.items.find((i) => i.correct === null)
      if (session.status !== 'IN_PROGRESS' || current !== item) return problem(409, 'ITEM_ALREADY_ANSWERED')
      const box = item.word.box
      let correct: boolean
      let boxAfter: number
      if (session.mode === 'FLASHCARD') {
        correct = body.flashcardRating === 'MASTERED'
        boxAfter = correct ? Math.min(box + 1, 5) : body.flashcardRating === 'NEED_REVIEW' ? Math.max(box, 1) : 0
        item.flashcardRating = body.flashcardRating ?? null
      } else {
        const answer = fold(body.answerText ?? '')
        correct = answer.length > 0 && item.word.meaning.split(',').some((m) => answer.includes(fold(m)))
        boxAfter = correct ? Math.min(box + 1, 5) : 0
        item.answerText = (body.answerText ?? '').trim()
      }
      item.correct = correct
      item.boxAfter = boxAfter
      if (session.items.every((i) => i.correct !== null)) session.status = 'COMPLETED'
      const result: AnswerResult = {
        correct,
        meaning: item.word.meaning,
        example: item.word.example,
        exampleMeaning: item.word.exampleMeaning,
        boxBefore: box,
        boxAfter,
        wordStatus: status(boxAfter),
        session: view(session),
      }
      return HttpResponse.json(result)
    }),
    http.get('/api/v1/review-sessions/:id/summary', ({ params }) => {
      const session = find(params.id)
      if (!session) return problem(404, 'NOT_FOUND')
      const summary: SessionSummary = {
        id: session.id,
        mode: session.mode,
        scope: session.scope,
        categoryId: session.categoryId,
        categoryName: session.categoryName,
        status: session.status,
        total: session.items.length,
        stats: stats(session.items),
        wrongCount: session.items.filter((i) => i.correct === false).length,
        rows: session.items.map((i) => {
          const answered = i.correct !== null
          return {
            itemId: i.itemId,
            position: i.position,
            term: i.word.term,
            meaning: answered ? i.word.meaning : null,
            answered,
            answerText: answered ? i.answerText : null,
            flashcardRating: answered ? i.flashcardRating : null,
            correct: i.correct,
            wordStatus: answered ? status(i.boxAfter ?? 0) : null,
          }
        }),
      }
      return HttpResponse.json(summary)
    }),
    http.post('/api/v1/review-sessions/:id/retry-wrong', ({ params }) => {
      const parent = find(params.id)
      if (!parent) return problem(404, 'NOT_FOUND')
      const wrong = parent.items.filter((i) => i.correct === false).map((i) => i.word)
      if (wrong.length === 0) return HttpResponse.json(emptyView(parent.mode, parent.scope))
      return HttpResponse.json(view(start(parent.mode, parent.scope, parent.categoryId, wrong)))
    }),
  ]

  return { handlers, sessions, created, answers }
}
