import { http, HttpResponse } from 'msw'

import type { ImportBatch, ImportPreview } from '@/features/importing/api'
import type {
  LessonDetail,
  LessonList,
  LessonSummary,
  PracticeFinishRequest,
  PracticeFinishResult,
  PracticeSet,
} from '@/features/lessons/api'

export function lesson(session: number, overrides: Partial<LessonSummary> = {}): LessonSummary {
  return {
    session,
    title: `Chủ đề buổi ${session}`,
    studiedFrom: '2026-11-26',
    studiedTo: '2026-11-27',
    status: 'NOT_STARTED',
    wordCount: 2,
    masteredCount: 0,
    masteredPercent: 0,
    dueCount: 2,
    grammarCount: 1,
    tenseCount: 0,
    practiceBestPercent: null,
    lastPracticedOn: null,
    ...overrides,
  }
}

export function lessonList(items: LessonSummary[], total = 90): LessonList {
  const sorted = [...items].sort((a, b) => a.session - b.session)
  const open = [...sorted].reverse().find((l) => l.status !== 'DONE') ?? sorted.at(-1)
  const last = sorted.at(-1)
  const resume =
    sorted.find((l) => l.status === 'IN_PROGRESS') ?? sorted.find((l) => l.status === 'NOT_STARTED') ?? null
  return {
    items: sorted,
    counts: {
      all: sorted.length,
      notStarted: sorted.filter((l) => l.status === 'NOT_STARTED').length,
      inProgress: sorted.filter((l) => l.status === 'IN_PROGRESS').length,
      done: sorted.filter((l) => l.status === 'DONE').length,
    },
    roadmap: {
      current: open?.session ?? null,
      currentTitle: open?.title ?? null,
      next: last ? (last.session >= total ? null : last.session + 1) : 1,
      done: sorted.filter((l) => l.status === 'DONE').length,
      imported: sorted.length,
      total,
      resume: resume?.session ?? null,
      resumeTitle: resume?.title ?? null,
    },
  }
}

const word = (id: string, term: string, meaning: string, categoryId: string, categoryName: string) => ({
  id,
  categoryId,
  categoryName,
  term,
  partOfSpeech: 'NOUN' as const,
  meaning,
  example: `This is a ${term}.`,
  exampleMeaning: `Đây là ${meaning}.`,
  box: 0,
  mastered: false,
  dueToday: true,
  nextReviewAt: '2026-12-05T00:00:00Z',
  lastReviewedAt: null,
  createdAt: '2026-12-05T00:00:00Z',
})

export function lessonDetail(summary: LessonSummary, overrides: Partial<LessonDetail> = {}): LessonDetail {
  return {
    lessonId: `lesson-${summary.session}`,
    lesson: summary,
    prevSession: null,
    nextSession: null,
    topics: [
      {
        categoryId: 'cat-it',
        categoryName: 'Máy tính & Internet',
        words: [word('w1', 'laptop', 'máy tính xách tay', 'cat-it', 'Máy tính & Internet')],
      },
      {
        categoryId: 'cat-post',
        categoryName: 'Bưu điện & gửi hàng',
        words: [word('w2', 'parcel', 'bưu kiện', 'cat-post', 'Bưu điện & gửi hàng')],
      },
    ],
    grammar: [
      {
        id: 'g1',
        kind: 'CUSTOM',
        title: 'Vị trí trạng từ (Position of Adverbs)',
        titleVi: 'Vị trí trạng từ',
        titleEn: 'Position of Adverbs',
        formula: 'S + already + V3',
        description: 'Trạng từ đứng trước động từ thường.',
        example: 'I have already finished.\n(Tôi đã xong rồi.)',
        exampleEn: 'I have already finished.',
        exampleVi: 'Tôi đã xong rồi.',
        details: '## Yet\n- yet đứng cuối câu\n> I haven\'t received it yet.\n= Tôi vẫn chưa nhận được.',
        status: 'NOT_STARTED',
      },
    ],
    tenses: [
      {
        id: '00000000-0000-4000-a000-000000000005',
        kind: 'TENSE',
        title: 'Quá khứ đơn (Past Simple)',
        titleVi: 'Quá khứ đơn',
        titleEn: 'Past Simple',
        formula: 'S + V2/ed',
        description: 'Hành động đã xong.',
        example: 'I went.\n(Tôi đã đi.)',
        exampleEn: 'I went.',
        exampleVi: 'Tôi đã đi.',
        details: null,
        status: 'LEARNED',
      },
    ],
    ...overrides,
  }
}

/** Backend giả của API buổi học; ghi lại body đổi trạng thái và phiên ôn được tạo. */
export function lessonHandlers(items: LessonSummary[] = [], details: Record<number, LessonDetail> = {}) {
  const statusCalls: { session: number; status: string }[] = []
  const reviewBodies: unknown[] = []
  const deleted: number[] = []
  return {
    statusCalls,
    reviewBodies,
    deleted,
    handlers: [
      http.get('/api/v1/lessons', ({ request }) => {
        const status = new URL(request.url).searchParams.get('status')
        const list = lessonList(items)
        return HttpResponse.json(status ? { ...list, items: list.items.filter((l) => l.status === status) } : list)
      }),
      http.get('/api/v1/lessons/:session', ({ params }) => {
        const detail = details[Number(params.session)]
        return detail
          ? HttpResponse.json(detail)
          : HttpResponse.json({ status: 404, code: 'NOT_FOUND', title: 'NOT_FOUND' }, { status: 404 })
      }),
      http.put('/api/v1/lessons/:session/status', async ({ params, request }) => {
        const body = (await request.json()) as { status: LessonSummary['status'] }
        const session = Number(params.session)
        statusCalls.push({ session, status: body.status })
        const index = items.findIndex((l) => l.session === session)
        items[index] = { ...items[index]!, status: body.status }
        const detail = details[session]
        if (detail) details[session] = { ...detail, lesson: { ...detail.lesson, status: body.status } }
        return HttpResponse.json(items[index])
      }),
      http.delete('/api/v1/lessons/:session', ({ params }) => {
        deleted.push(Number(params.session))
        return new HttpResponse(null, { status: 204 })
      }),
      http.post('/api/v1/review-sessions', async ({ request }) => {
        const body = await request.json()
        reviewBodies.push(body)
        return HttpResponse.json({
          id: 'session-1',
          mode: (body as { mode: string }).mode,
          scope: 'LESSON',
          categoryId: null,
          categoryName: null,
          status: 'IN_PROGRESS',
          total: 2,
          answered: 0,
          position: 1,
          current: null,
          upcoming: [],
          items: [],
          stats: { answered: 0, correct: 0, percent: 0, mastered: 0, needsReview: 0, notRemembered: 0 },
          lessonId: 'lesson-20',
          lessonSession: 20,
        })
      }),
    ],
  }
}

export function previewResponse(overrides: Partial<ImportPreview> = {}): ImportPreview {
  return {
    fileValid: true,
    fileIssues: [],
    session: 20,
    studiedFrom: '2026-11-26',
    studiedTo: '2026-11-27',
    source: 'mistral',
    alreadyImportedAt: null,
    lessonExists: false,
    topics: [
      {
        name: 'Máy tính & Internet',
        description: null,
        issues: [],
        categoryId: null,
        categoryName: 'Máy tính & Internet',
        words: [
          {
            index: 0,
            status: 'NEW',
            issues: [],
            term: 'laptop',
            partOfSpeech: 'NOUN',
            meaning: 'máy tính xách tay',
            example: 'My laptop is new.',
            exampleMeaning: 'Laptop của tôi mới.',
          },
          {
            index: 1,
            status: 'WARNING',
            issues: [{ code: 'MEANING_PARENTHESES_REMOVED', field: 'meaning' }],
            term: 'meet',
            partOfSpeech: 'VERB',
            meaning: 'gặp',
            example: null,
            exampleMeaning: null,
          },
        ],
      },
    ],
    grammar: [
      {
        index: 0,
        status: 'ERROR',
        issues: [{ code: 'TOO_LONG', field: 'title' }],
        title: 'Tiêu đề quá dài',
        formula: 'make + O + V',
        description: 'Mô tả',
        example: 'Ví dụ',
        details: null,
        matchedTense: null,
      },
    ],
    tenses: ['Past Simple'],
    summary: {
      words: 2,
      grammar: 1,
      newRows: 1,
      warningRows: 1,
      duplicateRows: 0,
      errorRows: 1,
      importable: 2,
      newCategories: 1,
    },
    ...overrides,
  }
}

/** Backend giả của API nhập; ghi lại body của xem trước và nhập. */
export function importHandlers(preview: ImportPreview = previewResponse(), history: ImportBatch[] = []) {
  const previewBodies: unknown[] = []
  const commitBodies: unknown[] = []
  const undone: string[] = []
  return {
    previewBodies,
    commitBodies,
    undone,
    handlers: [
      http.post('/api/v1/imports/preview', async ({ request }) => {
        previewBodies.push(await request.json())
        return HttpResponse.json(preview)
      }),
      http.post('/api/v1/imports', async ({ request }) => {
        commitBodies.push(await request.json())
        return HttpResponse.json(
          { importId: 'imp-1', session: preview.session, wordsCreated: 2, wordsUpdated: 0, grammarCreated: 0, skipped: 1, tensesLinked: 1, exercisesCreated: 0 },
          { status: 201 },
        )
      }),
      http.get('/api/v1/imports', () =>
        HttpResponse.json({ items: history, page: 0, size: 10, totalItems: history.length, totalPages: 1 }),
      ),
      http.delete('/api/v1/imports/:id', ({ params }) => {
        undone.push(String(params.id))
        return HttpResponse.json({ deletedWords: 2, deletedGrammar: 0, lessonDeleted: true })
      }),
      http.get('/api/v1/categories/options', () =>
        HttpResponse.json([{ id: 'cat-tech', name: 'Công nghệ', wordCount: 3, dueCount: 0 }]),
      ),
    ],
  }
}

/** Bộ câu mẫu: 3 câu, đáp án ở `answers` (theo `index`), chấm như server. */
export function practiceSet(overrides: Partial<PracticeSet> = {}): PracticeSet {
  return {
    session: 20,
    seed: 777,
    count: 50,
    wordCount: 45,
    exerciseCount: 2,
    questions: [
      { index: 0, type: 'MEANING', wordId: 'w1', prompt: 'laptop', hint: null, tokens: [], options: ['bưu kiện', 'máy tính xách tay', 'màn hình', 'bàn phím'] },
      { index: 1, type: 'CLOZE', wordId: 'w2', prompt: 'The ___ is still on the way.', hint: null, tokens: [], options: ['screen', 'keyboard', 'parcel', 'laptop'] },
      { index: 2, type: 'LISTEN', wordId: 'w3', prompt: 'keyboard', hint: null, tokens: [], options: ['bàn phím', 'màn hình', 'bưu kiện', 'máy tính xách tay'] },
    ],
    ...overrides,
  }
}

/** Bộ câu có đủ các dạng không phải trắc nghiệm theo từ: Part 5, Part 2, gõ từ, nghe chép, xếp câu. */
export function mixedPracticeSet(): PracticeSet {
  return practiceSet({
    count: 20,
    questions: [
      { index: 0, type: 'PART5', wordId: null, prompt: 'All ___ must sign the form.', hint: null, tokens: [], options: ['apply', 'applicable', 'applications', 'applicants'] },
      { index: 1, type: 'PART2', wordId: null, prompt: 'Where is the interview?', hint: null, tokens: [], options: ['In room 5.', 'At ten.', 'Yes, I did.'] },
      { index: 2, type: 'SPELL', wordId: 'w2', prompt: 'bưu kiện', hint: 'p_____', tokens: [], options: [] },
      { index: 3, type: 'DICTATION', wordId: 'w3', prompt: 'keyboard', hint: 'k_______', tokens: [], options: [] },
      { index: 4, type: 'ORDER', wordId: null, prompt: 'Vui lòng ký hợp đồng hôm nay.', hint: null, tokens: ['today.', 'sign', 'Please', 'contract', 'the'], options: [] },
    ],
  })
}

const PRACTICE_WORDS: Record<string, { term: string; meaning: string; example: string }> = {
  w1: { term: 'laptop', meaning: 'máy tính xách tay', example: 'My laptop battery is dead.' },
  w2: { term: 'parcel', meaning: 'bưu kiện', example: 'The parcel is still on the way.' },
  w3: { term: 'keyboard', meaning: 'bàn phím', example: 'Some keys on my keyboard do not work.' },
}

/** Đáp án của {@link mixedPracticeSet}: trắc nghiệm theo chỉ số, còn lại theo chữ. */
const MIXED: Record<string, { answer: number | null; answerText: string; meaning: string | null; explanation: string | null }> = {
  'All ___ must sign the form.': { answer: 3, answerText: 'applicants', meaning: null, explanation: 'Cần danh từ chỉ người.' },
  'Where is the interview?': { answer: 0, answerText: 'In room 5.', meaning: null, explanation: null },
  'Vui lòng ký hợp đồng hôm nay.': { answer: null, answerText: 'Please sign the contract today.', meaning: 'Vui lòng ký hợp đồng hôm nay.', explanation: null },
}

interface CheckBody {
  seed: number
  count: number
  index: number
  choice?: number
  answer?: string
}

const typedKey = (text: string) => text.trim().toLowerCase().replace(/\s+/g, ' ')

/** Backend giả của API luyện tập; `answers[index]` là phương án đúng; `staleFrom` ⇒ từ câu đó trả 404. */
export function practiceHandlers(
  set: PracticeSet,
  answers: number[] = [1, 2, 0],
  staleFrom?: number,
  finishResult: Partial<PracticeFinishResult> = {},
) {
  const createBodies: unknown[] = []
  const checkBodies: CheckBody[] = []
  const finishBodies: PracticeFinishRequest[] = []
  return {
    createBodies,
    checkBodies,
    finishBodies,
    handlers: [
      http.post('/api/v1/lessons/:session/practice/finish', async ({ request }) => {
        const body = (await request.json()) as PracticeFinishRequest
        finishBodies.push(body)
        return HttpResponse.json({
          correct: 0,
          total: set.questions.length,
          percent: 0,
          passed: false,
          status: 'IN_PROGRESS',
          statusChanged: false,
          ...finishResult,
        } satisfies PracticeFinishResult)
      }),
      http.post('/api/v1/lessons/:session/practice', async ({ request }) => {
        createBodies.push(await request.json())
        return HttpResponse.json(set)
      }),
      http.post('/api/v1/lessons/:session/practice/check', async ({ request }) => {
        const body = (await request.json()) as CheckBody
        checkBodies.push(body)
        if (staleFrom !== undefined && body.index >= staleFrom) {
          return HttpResponse.json({ status: 404, code: 'NOT_FOUND', title: 'NOT_FOUND' }, { status: 404 })
        }
        const question = set.questions[body.index]!
        if (question.wordId === null) {
          const expected = MIXED[question.prompt!]!
          const correct =
            expected.answer === null
              ? body.answer !== undefined && typedKey(body.answer) === typedKey(expected.answerText)
              : body.choice === expected.answer
          return HttpResponse.json({ index: body.index, correct, term: null, example: null, exampleMeaning: null, ...expected })
        }
        const word = PRACTICE_WORDS[question.wordId]!
        const choice = question.options.length > 0
        const answer = choice ? answers[body.index]! : null
        return HttpResponse.json({
          index: body.index,
          correct: choice ? body.choice === answer : body.answer !== undefined && typedKey(body.answer) === word.term,
          answer,
          answerText: choice ? question.options[answer!]! : word.term,
          term: word.term,
          meaning: word.meaning,
          example: word.example,
          exampleMeaning: null,
          explanation: null,
        })
      }),
    ],
  }
}
