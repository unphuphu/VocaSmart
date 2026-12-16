import { useId } from 'react'
import { Link } from 'react-router'

import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import type { LessonSummary, Roadmap } from '@/features/lessons/api'
import { lessonMessages as m } from '@/features/lessons/messages'
import { cn } from '@/lib/utils'

interface RoadmapCardProps {
  roadmap: Roadmap
  /** Buổi đang học (để hiện số từ cần ôn ở Tổng quan); không truyền ⇒ không hiện dòng đó. */
  currentLesson?: LessonSummary
  compact?: boolean
}

/**
 * Khối *Lộ trình* (PRD 4.12): "Đang học: Buổi N / 90", thanh tiến độ số buổi đã học, nút xem lại buổi đang học và nhập
 * buổi tiếp theo. Dùng ở đầu trang Bài học và ở Tổng quan (`compact`).
 */
export function RoadmapCard({ roadmap, currentLesson, compact = false }: RoadmapCardProps) {
  const percent = roadmap.total === 0 ? 0 : Math.min(100, Math.round((roadmap.done * 100) / roadmap.total))
  const headingId = useId()

  return (
    <section
      aria-labelledby={headingId}
      className={cn(
        'relative overflow-hidden rounded-lg border border-primary/20 bg-gradient-to-br from-secondary-container/70 via-surface-container-lowest to-surface-container-lowest shadow-xs',
        compact ? 'p-6' : 'p-8',
      )}
    >
      <span
        className="material-symbols-outlined pointer-events-none absolute -right-4 -bottom-6 text-[140px] text-primary/10"
        aria-hidden="true"
      >
        route
      </span>
      <div className="relative flex flex-col gap-5">
        <div className="flex flex-col gap-1.5">
          <span className="flex items-center gap-1.5 font-label text-label-sm tracking-wide text-primary uppercase">
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              route
            </span>
            {m.roadmap.heading}
          </span>
          <h2 id={headingId} className={cn('font-headline text-on-surface', compact ? 'text-headline-md' : 'text-headline-lg')}>
            {roadmap.current === null ? m.roadmap.notStarted : m.roadmap.current(roadmap.current, roadmap.total)}
          </h2>
          {roadmap.currentTitle && (
            <p className="font-body text-body-lg text-on-surface-variant">{roadmap.currentTitle}</p>
          )}
          {currentLesson && (
            <p className="flex items-center gap-1.5 font-body text-body-md text-on-surface">
              <span className="material-symbols-outlined text-[18px] text-primary" aria-hidden="true">
                today
              </span>
              {m.roadmap.dashboardDue(currentLesson.dueCount)}
            </p>
          )}
        </div>

        <div className="flex flex-col gap-2">
          <div
            role="progressbar"
            aria-label={m.roadmap.progressLabel}
            aria-valuemin={0}
            aria-valuemax={roadmap.total}
            aria-valuenow={roadmap.done}
            aria-valuetext={m.roadmap.progress(roadmap.done, roadmap.total)}
            className="h-2.5 w-full overflow-hidden rounded-full bg-surface-container-high"
          >
            <div className="h-full rounded-full bg-primary transition-[width] duration-500" style={{ width: `${percent}%` }} />
          </div>
          <span className="font-label text-label-sm text-on-surface-variant tabular-nums">
            {m.roadmap.progress(roadmap.done, roadmap.total)}
          </span>
        </div>

        <div className="flex flex-wrap gap-3">
          {roadmap.current !== null && (
            <Link to={`/lessons/${roadmap.current}`} className={primaryButton}>
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                auto_stories
              </span>
              <span className="font-label text-label-lg">{m.roadmap.review(roadmap.current)}</span>
            </Link>
          )}
          {roadmap.next !== null ? (
            <Link to="/import" className={roadmap.current === null ? primaryButton : secondaryButton}>
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                upload
              </span>
              <span className="font-label text-label-lg">
                {roadmap.current === null ? m.roadmap.importFirst : m.roadmap.importNext(roadmap.next)}
              </span>
            </Link>
          ) : (
            <span className="inline-flex items-center gap-1.5 font-label text-label-lg text-primary">
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                emoji_events
              </span>
              {m.roadmap.finished}
            </span>
          )}
        </div>
      </div>
    </section>
  )
}
