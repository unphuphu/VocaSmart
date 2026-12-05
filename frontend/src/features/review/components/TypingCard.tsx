import { useEffect, useRef, useState } from 'react'

import { FormAlert } from '@/components/form/FormAlert'
import type { AnswerResult, CurrentItem } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'
import { cn } from '@/lib/utils'

interface TypingCardProps {
  item: CurrentItem
  hintShown: boolean
  onToggleHint: () => void
  /** Có ⇒ đang ở bước phản hồi: khóa ô nhập, hiện kết quả và đếm ngược. */
  feedback: { result: AnswerResult; secondsLeft: number } | null
  pending: boolean
  error: string | null
  onSubmit: (answer: string) => void
  onNext: () => void
}

/**
 * Thẻ gõ nghĩa (review-daily.html, review-answer-correct.html, review-answer-wrong.html). Component được dựng lại theo
 * `itemId` nên ô nhập trống và được focus ở mỗi từ mới.
 */
export function TypingCard({ item, hintShown, onToggleHint, feedback, pending, error, onSubmit, onNext }: TypingCardProps) {
  const [answer, setAnswer] = useState('')
  const inputRef = useRef<HTMLInputElement>(null)
  const nextRef = useRef<HTMLButtonElement>(null)
  const correct = feedback?.result.correct
  const inFeedback = feedback !== null
  // PRD 4.4: ô trống (sau khi cắt khoảng trắng) thì không gửi được bằng Kiểm tra hay Enter; muốn tính sai thì bấm Không biết.
  const canCheck = !inFeedback && !pending && answer.trim().length > 0

  useEffect(() => {
    if (inFeedback) nextRef.current?.focus()
    else inputRef.current?.focus()
  }, [inFeedback])

  return (
    <form
      className="flex flex-col gap-5"
      onSubmit={(event) => {
        event.preventDefault()
        if (canCheck) onSubmit(answer)
      }}
    >
      <div className="flex flex-col gap-4 rounded-lg border border-outline-variant/60 bg-surface-container-low p-6">
        <div className="flex items-center justify-between gap-2">
          <span className="inline-flex items-center rounded-full border border-outline-variant/60 bg-surface-container-lowest px-3 py-1 font-label text-label-sm text-on-surface-variant">
            {item.categoryName}
          </span>
          <div className="flex items-center gap-2">
            {!item.example && (
              <span id="review-hint-unavailable" className="font-body text-label-sm text-on-surface-variant">
                {m.typing.noHint}
              </span>
            )}
            <button
              type="button"
              onClick={onToggleHint}
              disabled={!item.example}
              aria-describedby={item.example ? undefined : 'review-hint-unavailable'}
              aria-expanded={item.example ? hintShown : undefined}
              aria-controls={item.example ? 'review-hint' : undefined}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-full border px-3.5 py-1.5 font-label text-label-sm transition-colors duration-state-change',
                item.example
                  ? 'border-outline-variant bg-surface-container-lowest text-primary hover:bg-secondary-container'
                  : 'cursor-not-allowed border-outline-variant/60 bg-surface-container text-on-surface-variant',
              )}
            >
              <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                {item.example ? 'lightbulb' : 'block'}
              </span>
              {hintShown ? m.typing.hideHint : m.typing.hint}
            </button>
          </div>
        </div>
        <div className="flex flex-col gap-2 py-2">
          <p lang="en" className="break-words font-display text-display-lg text-on-surface">
            {item.term}
          </p>
          {hintShown && item.example && (
            <p
              id="review-hint"
              lang="en"
              className="rounded-md border border-outline-variant/60 bg-surface-container-lowest px-4 py-2.5 font-body text-body-md text-on-surface-variant"
            >
              {m.typing.example(item.example)}
            </p>
          )}
        </div>
        <div className="flex flex-col gap-1.5">
          <label htmlFor="review-answer" className="font-label text-label-lg text-on-surface">
            {m.typing.answerLabel}
          </label>
          <input
            ref={inputRef}
            id="review-answer"
            type="text"
            autoComplete="off"
            maxLength={500}
            value={answer}
            onChange={(event) => setAnswer(event.target.value)}
            disabled={feedback !== null}
            placeholder={m.typing.answerPlaceholder}
            className={cn(
              'w-full rounded-md border px-4 py-2.5 font-body text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20',
              feedback === null && 'border-outline-variant bg-surface-container-lowest',
              correct === true && 'border-primary bg-surface-container',
              correct === false && 'border-error bg-surface-container',
            )}
          />
        </div>
        <div role="status" aria-live="polite">
          {feedback && (
            <div
              className={cn(
                'flex items-center justify-between gap-3 rounded-md border px-4 py-3',
                correct
                  ? 'border-primary bg-secondary-container text-on-secondary-container'
                  : 'border-error bg-error-container text-on-error-container',
              )}
            >
              <span className="flex items-center gap-2 font-label text-label-lg">
                <span
                  className="material-symbols-outlined text-[18px]"
                  style={correct ? { fontVariationSettings: "'FILL' 1" } : undefined}
                  aria-hidden="true"
                >
                  {correct ? 'check_circle' : 'error'}
                </span>
                {correct ? m.typing.correct : m.typing.wrong(feedback.result.meaning)}
              </span>
              <span className="font-mono text-mono-md tabular-nums">{m.typing.countdown(feedback.secondsLeft)}</span>
            </div>
          )}
        </div>
        {error && <FormAlert message={error} />}
      </div>
      <footer className="flex flex-col items-start gap-3">
        <div className="flex flex-wrap items-center gap-3">
          <button
            type="submit"
            disabled={!canCheck}
            className={cn(
              'inline-flex items-center justify-center gap-2 rounded-full px-6 py-2.5 font-label text-label-lg transition-colors duration-state-change',
              feedback === null
                ? 'bg-primary text-on-primary shadow-xs hover:bg-primary-container disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:bg-primary'
                : 'cursor-not-allowed border border-outline-variant/60 bg-surface-container text-on-surface-variant',
            )}
          >
            {pending ? m.typing.checking : m.typing.check}
          </button>
          {feedback === null && (
            <button
              type="button"
              disabled={pending}
              onClick={() => onSubmit('')}
              className="inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-6 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low disabled:cursor-not-allowed disabled:opacity-60"
            >
              {m.typing.dontKnow}
            </button>
          )}
        </div>
        {feedback && (
          <button
            ref={nextRef}
            type="button"
            onClick={onNext}
            className="inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-6 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
          >
            {m.typing.next}
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              arrow_forward
            </span>
          </button>
        )}
      </footer>
    </form>
  )
}
