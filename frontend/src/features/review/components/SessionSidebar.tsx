import type { SessionStats } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'

const card = 'flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs'

/** "Kết quả phiên học": % đúng và số Đã thuộc / Cần ôn / Chưa nhớ, cập nhật sau mỗi câu (PRD 4.4). */
export function SessionStatsPanel({ stats }: { stats: SessionStats }) {
  const cells = [
    { label: m.stats.mastered, value: stats.mastered, color: 'text-on-surface' },
    { label: m.stats.needsReview, value: stats.needsReview, color: 'text-primary' },
    { label: m.stats.notRemembered, value: stats.notRemembered, color: 'text-error' },
  ]
  return (
    <section aria-labelledby="stats-heading" className={card}>
      <header className="flex items-center justify-between gap-2">
        <h2 id="stats-heading" className="font-headline text-title-lg text-on-surface">
          {m.stats.heading}
        </h2>
        <span className="font-mono text-mono-md tabular-nums text-primary">{m.stats.percent(stats.percentCorrect)}</span>
      </header>
      <dl className="grid grid-cols-3 gap-2 text-center">
        {cells.map((cell) => (
          <div key={cell.label} className="flex flex-col-reverse gap-0.5 rounded-md bg-surface-container-low px-2 py-3">
            <dt className="font-label text-label-sm text-on-surface-variant">{cell.label}</dt>
            <dd className={`font-headline text-headline-md tabular-nums ${cell.color}`}>{cell.value}</dd>
          </div>
        ))}
      </dl>
    </section>
  )
}

interface UpNextQueueProps {
  upcoming: string[]
  /** Số từ còn lại sau từ hiện tại. */
  remaining: number
}

/** "Từ tiếp theo": tối đa 3 từ kế tiếp chưa làm. */
export function UpNextQueue({ upcoming, remaining }: UpNextQueueProps) {
  return (
    <section aria-labelledby="up-next-heading" className={card}>
      <header className="flex items-center justify-between gap-2">
        <h2 id="up-next-heading" className="font-headline text-title-lg text-on-surface">
          {m.upNext.heading}
        </h2>
        <span className="font-label text-label-sm text-on-surface-variant">{m.upNext.remaining(remaining)}</span>
      </header>
      {upcoming.length === 0 ? (
        <p className="font-body text-body-md text-on-surface-variant">{m.upNext.none}</p>
      ) : (
        <ol className="flex flex-col divide-y divide-outline-variant/40">
          {upcoming.map((term, index) => (
            <li key={`${index}-${term}`} lang="en" className="py-3 font-title text-title-md text-on-surface first:pt-0 last:pb-0">
              {term}
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
