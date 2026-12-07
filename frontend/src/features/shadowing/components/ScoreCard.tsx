import type { ShadowingAttempt } from '@/features/shadowing/api'
import { shadowingMessages } from '@/features/shadowing/messages'
import type { SentenceScore } from '@/features/shadowing/scoring'
import { errorMessage } from '@/lib/errors'

const m = shadowingMessages.score

export interface PracticedSentence extends SentenceScore {
  transcript: string
}

interface ScoreCardProps {
  position: number
  score: PracticedSentence | undefined
  practicedCount: number
  sentenceCount: number
  lastAttempt: ShadowingAttempt | null
  submitting: boolean
  submitError: unknown
  onSubmit: () => void
}

/**
 * Khối *Đánh giá phát âm* (shadowing.html). Ẩn ô *Ngữ điệu* (kiến trúc 9.8 #4); thay bằng điểm *Tổng* của câu
 * (PRD AC 9: Phát âm, Tốc độ, Tổng). Cuối khối là *Hoàn thành bài* và lượt gần nhất đã lưu.
 */
export function ScoreCard({
  position,
  score,
  practicedCount,
  sentenceCount,
  lastAttempt,
  submitting,
  submitError,
  onSubmit,
}: ScoreCardProps) {
  const cells = score
    ? [
        { label: m.pronunciation, value: score.pronunciationScore, accent: true },
        { label: m.speed, value: score.speedScore, accent: false },
        { label: m.total, value: score.totalScore, accent: false },
      ]
    : []
  return (
    <article
      aria-labelledby="score-heading"
      className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <header className="flex items-center justify-between gap-2">
        <h2 id="score-heading" className="font-headline text-title-lg text-on-surface">
          {m.title}
        </h2>
        <span className="font-mono text-mono-md text-on-surface-variant tabular-nums">{m.forSentence(position)}</span>
      </header>

      {score ? (
        <>
          <dl className="grid grid-cols-3 gap-2 text-center">
            {cells.map((cell) => (
              <div key={cell.label} className="flex flex-col-reverse gap-0.5 rounded-md bg-surface-container-low px-2 py-3">
                <dt className="font-label text-label-sm text-on-surface-variant">{cell.label}</dt>
                <dd
                  className={
                    cell.accent
                      ? 'font-headline text-headline-md text-primary tabular-nums'
                      : 'font-headline text-headline-md text-on-surface tabular-nums'
                  }
                >
                  {m.percent(cell.value)}
                </dd>
              </div>
            ))}
          </dl>
          <p className="text-body-md text-on-surface-variant">
            {m.heard}{' '}
            <span lang="en" className="text-on-surface">
              {shadowingMessages.quoted(score.transcript)}
            </span>
          </p>
        </>
      ) : (
        <p className="rounded-md bg-surface-container-low px-4 py-3 text-body-md text-on-surface-variant">
          {practicedCount === 0 ? m.empty : m.notPracticed(position)}
        </p>
      )}

      <div className="flex flex-col gap-3 border-t border-outline-variant/50 pt-4">
        <div className="flex items-center justify-between gap-2">
          <span className="font-label text-label-lg text-on-surface tabular-nums">
            {m.practiced(practicedCount, sentenceCount)}
          </span>
          <button
            type="button"
            onClick={onSubmit}
            disabled={practicedCount === 0 || submitting}
            aria-busy={submitting || undefined}
            aria-describedby={practicedCount === 0 ? 'complete-hint' : undefined}
            className="inline-flex items-center gap-2 rounded-full bg-primary px-5 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-60"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              task_alt
            </span>
            {m.complete}
          </button>
        </div>
        {practicedCount === 0 && (
          <p id="complete-hint" className="font-label text-label-sm text-on-surface-variant">
            {m.completeHint}
          </p>
        )}
        {submitError !== null && submitError !== undefined && (
          <p role="alert" className="font-label text-label-sm text-error">
            {errorMessage(submitError)}
          </p>
        )}
        {lastAttempt && (
          <div className="flex flex-col gap-0.5 rounded-md bg-surface-container-low px-4 py-3">
            <span className="font-label text-label-sm text-on-surface-variant">{m.lastAttempt}</span>
            <span className="font-mono text-mono-md text-on-surface tabular-nums">
              {m.attemptSummary(
                lastAttempt.pronunciationScore,
                lastAttempt.speedScore,
                lastAttempt.totalScore,
                lastAttempt.sentencesPracticed,
              )}
            </span>
          </div>
        )}
      </div>
    </article>
  )
}
