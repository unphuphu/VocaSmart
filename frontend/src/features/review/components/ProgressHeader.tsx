import { reviewMessages as m } from '@/features/review/messages'

interface ProgressHeaderProps {
  title: string
  /** Không có ⇒ chưa bắt đầu phiên. */
  progress: { position: number; total: number; answered: number } | null
}

/** Tiêu đề thẻ và tiến độ "k / N" kèm thanh tiến độ. */
export function ProgressHeader({ title, progress }: ProgressHeaderProps) {
  const percent = progress && progress.total > 0 ? Math.round((progress.answered / progress.total) * 100) : 0
  return (
    <header className="flex flex-col gap-3">
      <div className="flex items-center justify-between gap-2">
        <h2 id="stage-heading" className="font-headline text-title-lg text-on-surface">
          {title}
        </h2>
        <span className="font-mono text-mono-md tabular-nums text-primary">
          {progress ? m.progress(progress.position, progress.total) : m.notStarted}
        </span>
      </div>
      <div
        role="progressbar"
        aria-labelledby="stage-heading"
        aria-valuemin={0}
        aria-valuemax={progress?.total ?? 0}
        aria-valuenow={progress?.answered ?? 0}
        className="h-2 w-full overflow-hidden rounded-full bg-surface-container"
      >
        <div className="h-full rounded-full bg-primary transition-[width] duration-state-change" style={{ width: `${percent}%` }} />
      </div>
    </header>
  )
}
