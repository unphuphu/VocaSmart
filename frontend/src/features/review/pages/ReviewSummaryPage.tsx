import { Link, useNavigate, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import type { SessionSummary, SummaryRow } from '@/features/review/api'
import { useRetryWrong, useSummary } from '@/features/review/hooks'
import { reviewMessages } from '@/features/review/messages'
import { modeParam } from '@/features/review/scopeOptions'
import { cn } from '@/lib/utils'

const m = reviewMessages.summary

/** Tổng hợp kết quả `/review/sessions/:id/summary` (review-summary.html). */
export function ReviewSummaryPage() {
  const { id = '' } = useParams()
  const summary = useSummary(id)
  const data = summary.data

  return (
    <Page
      title={m.title}
      subtitle={data ? m.subtitle(reviewMessages.stageTitles[data.mode], data.stats.answered, data.total) : undefined}
      back={{ to: data ? `/review?mode=${modeParam(data.mode)}` : '/review', label: m.back }}
    >
      {summary.isPending ? (
        <div aria-busy="true" className="grid grid-cols-12 gap-6">
          <span className="sr-only">{m.loading}</span>
          <Skeleton className="col-span-8 h-96" />
          <Skeleton className="col-span-4 h-72" />
        </div>
      ) : summary.isError ? (
        <ErrorState error={summary.error} onRetry={() => void summary.refetch()} />
      ) : (
        <SummaryContent summary={summary.data} />
      )}
    </Page>
  )
}

function SummaryContent({ summary }: { summary: SessionSummary }) {
  const navigate = useNavigate()
  const retry = useRetryWrong()
  const { stats } = summary
  const wrong = summary.wrongCount
  const flashcard = summary.mode === 'FLASHCARD'
  const reviewPath = `/review?mode=${modeParam(summary.mode)}`

  return (
    <div className="grid grid-cols-12 items-start gap-6">
      <section
        aria-labelledby="table-heading"
        className="col-span-8 flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
      >
        <header className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-col gap-1">
            <h2 id="table-heading" className="font-headline text-title-lg text-on-surface">
              {m.tableHeading}
            </h2>
            <p className="font-body text-body-md text-on-surface-variant">{m.tableDescription}</p>
          </div>
          <span className="inline-flex items-center rounded-full bg-secondary-container px-3.5 py-1 font-mono text-mono-md tabular-nums text-on-secondary-container">
            {m.count(stats.answered, summary.total)}
          </span>
        </header>
        {summary.rows.length === 0 ? (
          <p className="font-body text-body-md text-on-surface-variant">{m.noWords}</p>
        ) : (
          <div className="overflow-x-auto rounded-lg border border-outline-variant/60">
            <table className="w-full border-collapse text-left">
              <thead className="border-b border-outline-variant/60 bg-surface-container-low">
                <tr>
                  {[m.columns.term, m.columns.meaning, flashcard ? m.flashcardAnswer : m.columns.answer, m.columns.status].map(
                    (label) => (
                      <th key={label} scope="col" className="px-4 py-3 font-label text-label-sm text-on-surface-variant">
                        {label}
                      </th>
                    ),
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-outline-variant/40 bg-surface-container-lowest">
                {summary.rows.map((row) => (
                  <tr key={row.itemId}>
                    <th scope="row" lang="en" className="px-4 py-3.5 font-title text-title-md text-on-surface">
                      {row.term}
                    </th>
                    <td className="px-4 py-3.5 font-body text-body-md text-on-surface">{row.meaning ?? m.hidden}</td>
                    <td className="px-4 py-3.5 font-body text-body-md text-on-surface-variant">{answerText(row)}</td>
                    <td className="px-4 py-3.5">
                      <StatusPill row={row} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <footer className="flex flex-wrap items-center justify-end gap-3 pt-2">
          {retry.isError && <ErrorState error={retry.error} />}
          {wrong > 0 && (
            <button
              type="button"
              disabled={retry.isPending}
              onClick={() => retry.mutate(summary.id, { onSuccess: () => void navigate(reviewPath) })}
              className="inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low disabled:opacity-60"
            >
              {retry.isPending ? m.retrying : m.retry(wrong)}
            </button>
          )}
          <Link
            to={reviewPath}
            className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              refresh
            </span>
            {m.newRound}
          </Link>
        </footer>
      </section>

      <aside
        aria-labelledby="result-heading"
        className="col-span-4 flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
      >
        <header className="flex items-center justify-between gap-2">
          <h2 id="result-heading" className="font-headline text-title-lg text-on-surface">
            {m.statsHeading}
          </h2>
          <span className="font-mono text-mono-md tabular-nums text-primary">
            {reviewMessages.stats.percent(stats.percentCorrect)}
          </span>
        </header>
        <div
          role="progressbar"
          aria-labelledby="result-heading"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={stats.percentCorrect}
          className="h-2.5 w-full overflow-hidden rounded-full bg-surface-container"
        >
          <div className="h-full rounded-full bg-primary" style={{ width: `${stats.percentCorrect}%` }} />
        </div>
        <dl className="grid grid-cols-3 gap-2 text-center">
          {[
            { label: reviewMessages.stats.mastered, value: stats.mastered, color: 'text-primary' },
            { label: reviewMessages.stats.needsReview, value: stats.needsReview, color: 'text-on-surface' },
            { label: reviewMessages.stats.notRemembered, value: stats.notRemembered, color: 'text-error' },
          ].map((cell) => (
            <div key={cell.label} className="flex flex-col-reverse gap-0.5 rounded-md bg-surface-container-low px-2 py-3">
              <dt className="font-label text-label-sm text-on-surface-variant">{cell.label}</dt>
              <dd className={cn('font-headline text-headline-md tabular-nums', cell.color)}>{cell.value}</dd>
            </div>
          ))}
        </dl>
        <p className="text-pretty font-body text-body-md text-on-surface-variant">
          {m.encouragement(stats.answered, stats.correct, wrong)}
        </p>
        {flashcard && (
          <p className="flex items-start gap-2 rounded-md bg-surface-container-low px-3 py-2.5 font-body text-label-sm text-pretty text-on-surface-variant">
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              info
            </span>
            {m.leitnerNote}
          </p>
        )}
      </aside>
    </div>
  )
}

function answerText(row: SummaryRow): string {
  if (!row.answered) return m.hidden
  if (row.flashcardRating) return reviewMessages.flashcard.ratings[row.flashcardRating]
  return row.answerText ? row.answerText : m.emptyAnswer
}

/** Trạng thái có cả chữ và icon, không chỉ dựa vào màu (WCAG 1.4.1). */
function StatusPill({ row }: { row: SummaryRow }) {
  const kind = !row.answered ? 'pending' : row.correct ? 'correct' : 'wrong'
  const style = {
    pending: { icon: 'schedule', label: m.notAnswered, className: 'bg-surface-container text-on-surface-variant' },
    correct: { icon: 'check', label: m.correct, className: 'bg-secondary-container text-on-secondary-container' },
    wrong: { icon: 'close', label: m.wrong, className: 'bg-error-container text-on-error-container' },
  }[kind]
  return (
    <span
      className={cn('inline-flex items-center gap-1 rounded-full px-3 py-0.5 font-label text-label-sm', style.className)}
    >
      <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
        {style.icon}
      </span>
      {style.label}
    </span>
  )
}
