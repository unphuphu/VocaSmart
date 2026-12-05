import type { AnswerResult, ReviewSessionView } from '@/features/review/api'

/** Thời gian hiện phản hồi trước khi tự chuyển sang từ tiếp theo (PRD 4.4). */
export const FEEDBACK_SECONDS = 3

/**
 * Máy trạng thái màn Kiểm tra (kiến trúc 9.2):
 * chọn phạm vi → đang làm → phản hồi (đếm ngược 3 giây) → … → hết phiên (chuyển sang Tổng hợp).
 * Phạm vi rỗng ⇒ `empty`. Flashcard tự chấm nên bỏ qua bước phản hồi.
 */
export type ReviewState =
  | { phase: 'choosing' }
  | { phase: 'empty' }
  | { phase: 'answering'; session: ReviewSessionView; hintShown: boolean; flipped: boolean }
  | { phase: 'feedback'; session: ReviewSessionView; result: AnswerResult; secondsLeft: number }
  | { phase: 'finished'; sessionId: string }

export type ReviewAction =
  | { type: 'choose' }
  | { type: 'loaded'; session: ReviewSessionView }
  | { type: 'toggleHint' }
  | { type: 'flip' }
  | { type: 'answered'; result: AnswerResult }
  | { type: 'tick' }
  | { type: 'next' }

/** Trạng thái đầu: tiếp tục phiên dở nếu có, ngược lại chọn phạm vi. */
export function initReviewState(resume: ReviewSessionView | null): ReviewState {
  return resume ? fromSession(resume) : { phase: 'choosing' }
}

export function fromSession(session: ReviewSessionView): ReviewState {
  if (session.id === null) return { phase: 'empty' }
  if (session.current === null) return { phase: 'finished', sessionId: session.id }
  return { phase: 'answering', session, hintShown: false, flipped: false }
}

export function reviewReducer(state: ReviewState, action: ReviewAction): ReviewState {
  switch (action.type) {
    case 'choose':
      return { phase: 'choosing' }
    case 'loaded':
      return fromSession(action.session)
    case 'toggleHint':
      return state.phase === 'answering' ? { ...state, hintShown: !state.hintShown } : state
    case 'flip':
      return state.phase === 'answering' ? { ...state, flipped: !state.flipped } : state
    case 'answered':
      if (state.phase !== 'answering') return state
      if (action.result.session.mode === 'FLASHCARD') return fromSession(action.result.session)
      return { phase: 'feedback', session: state.session, result: action.result, secondsLeft: FEEDBACK_SECONDS }
    case 'tick':
      if (state.phase !== 'feedback') return state
      return state.secondsLeft > 1 ? { ...state, secondsLeft: state.secondsLeft - 1 } : fromSession(state.result.session)
    case 'next':
      return state.phase === 'feedback' ? fromSession(state.result.session) : state
  }
}
