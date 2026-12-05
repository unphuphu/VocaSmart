import { describe, expect, it } from 'vitest'

import type { AnswerResult, ReviewSessionView } from '@/features/review/api'
import { FEEDBACK_SECONDS, initReviewState, reviewReducer, type ReviewState } from '@/features/review/reducer'
import { emptyView } from '@/test/reviewHandlers'

function session(overrides: Partial<ReviewSessionView> = {}): ReviewSessionView {
  return {
    ...emptyView('DAILY', 'DUE_TODAY'),
    id: 'session-1',
    status: 'IN_PROGRESS',
    total: 2,
    position: 1,
    current: { itemId: 'item-1', position: 0, term: 'airport', partOfSpeech: null, categoryName: 'Du lịch', example: null },
    ...overrides,
  }
}

const secondWord = session({
  answered: 1,
  position: 2,
  current: { itemId: 'item-2', position: 1, term: 'hotel', partOfSpeech: null, categoryName: 'Du lịch', example: null },
})
const finished = session({ answered: 2, position: 2, status: 'COMPLETED', current: null })

function result(correct: boolean, next: ReviewSessionView): AnswerResult {
  return {
    correct,
    meaning: 'sân bay',
    example: null,
    exampleMeaning: null,
    boxBefore: 0,
    boxAfter: correct ? 1 : 0,
    wordStatus: correct ? 'NEEDS_REVIEW' : 'NOT_REMEMBERED',
    session: next,
  }
}

const answering = initReviewState(session())

describe('reviewReducer', () => {
  it('bắt đầu ở bước chọn phạm vi, hoặc tiếp tục phiên dở', () => {
    expect(initReviewState(null)).toEqual({ phase: 'choosing' })
    expect(answering).toMatchObject({ phase: 'answering', hintShown: false })
  })

  it('phạm vi rỗng chuyển sang trạng thái trống; phiên đã xong chuyển sang tổng hợp', () => {
    expect(reviewReducer({ phase: 'choosing' }, { type: 'loaded', session: emptyView('DAILY', 'DUE_TODAY') })).toEqual({
      phase: 'empty',
    })
    expect(reviewReducer({ phase: 'choosing' }, { type: 'loaded', session: finished })).toEqual({
      phase: 'finished',
      sessionId: 'session-1',
    })
  })

  it('trả lời đúng hoặc sai đều hiện phản hồi kèm đếm ngược 3 giây', () => {
    const right = reviewReducer(answering, { type: 'answered', result: result(true, secondWord) })
    expect(right).toMatchObject({ phase: 'feedback', secondsLeft: FEEDBACK_SECONDS, result: { correct: true } })
    // Thẻ vẫn hiển thị từ vừa trả lời.
    expect(right.phase === 'feedback' && right.session.current?.term).toBe('airport')
    const wrong = reviewReducer(answering, { type: 'answered', result: result(false, secondWord) })
    expect(wrong).toMatchObject({ phase: 'feedback', result: { correct: false, meaning: 'sân bay' } })
  })

  it('hết 3 giây thì tự chuyển sang từ tiếp theo', () => {
    let state: ReviewState = reviewReducer(answering, { type: 'answered', result: result(true, secondWord) })
    state = reviewReducer(state, { type: 'tick' })
    state = reviewReducer(state, { type: 'tick' })
    expect(state).toMatchObject({ phase: 'feedback', secondsLeft: 1 })
    state = reviewReducer(state, { type: 'tick' })
    expect(state).toMatchObject({ phase: 'answering', session: { current: { itemId: 'item-2' } }, hintShown: false })
  })

  it('bấm Từ tiếp theo thì qua ngay', () => {
    const feedback = reviewReducer(answering, { type: 'answered', result: result(false, secondWord) })
    expect(reviewReducer(feedback, { type: 'next' })).toMatchObject({
      phase: 'answering',
      session: { position: 2 },
    })
  })

  it('trả lời từ cuối cùng xong thì hết phiên', () => {
    const last = initReviewState(secondWord)
    const feedback = reviewReducer(last, { type: 'answered', result: result(true, finished) })
    expect(reviewReducer(feedback, { type: 'next' })).toEqual({ phase: 'finished', sessionId: 'session-1' })
  })

  it('Flashcard tự chấm nên chuyển thẳng sang thẻ tiếp theo', () => {
    const card = initReviewState(session({ mode: 'FLASHCARD' }))
    const next = { ...secondWord, mode: 'FLASHCARD' as const }
    expect(reviewReducer(card, { type: 'answered', result: result(true, next) })).toMatchObject({
      phase: 'answering',
      flipped: false,
      session: { current: { itemId: 'item-2' } },
    })
  })

  it('gợi ý và lật thẻ chỉ đổi ở bước đang làm; tick ngoài bước phản hồi không làm gì', () => {
    expect(reviewReducer(answering, { type: 'toggleHint' })).toMatchObject({ hintShown: true })
    expect(reviewReducer(answering, { type: 'flip' })).toMatchObject({ flipped: true })
    expect(reviewReducer(answering, { type: 'tick' })).toBe(answering)
    expect(reviewReducer({ phase: 'choosing' }, { type: 'next' })).toEqual({ phase: 'choosing' })
    expect(reviewReducer(answering, { type: 'choose' })).toEqual({ phase: 'choosing' })
  })
})
