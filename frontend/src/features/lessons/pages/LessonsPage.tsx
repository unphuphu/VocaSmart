import { Link } from 'react-router'
import { useState } from 'react'

import { Page } from '@/app/layout/Page'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { primaryButton } from '@/features/dashboard/components/buttonStyles'
import type { LessonStatus, LessonSummary } from '@/features/lessons/api'
import { LessonStatusBadge } from '@/features/lessons/components/LessonStatusBadge'
import { RoadmapCard } from '@/features/lessons/components/RoadmapCard'
import { formatDates } from '@/features/lessons/dates'
import { useLessons } from '@/features/lessons/hooks'
import { lessonMessages } from '@/features/lessons/messages'
import { cn } from '@/lib/utils'

const m = lessonMessages.list
type Filter = LessonStatus | 'ALL'

/**
 * Học theo buổi `/lessons` (PRD 4.12; tự thiết kế theo token vì Stitch chưa có màn này): khối Lộ trình, chip lọc theo
 * trạng thái, lưới thẻ buổi theo thứ tự buổi. Ở bộ lọc *Tất cả*, buổi còn thiếu giữa hai buổi đã nhập hiện thẻ mờ.
 */
export function LessonsPage() {
  const [filter, setFilter] = useState<Filter>('ALL')
  const query = useLessons(filter === 'ALL' ? null : filter)

  return (
    <Page
      title={m.title}
      subtitle={m.subtitle}
      actions={
        <Link to="/import" className={primaryButton}>
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            upload
          </span>
          <span className="font-label text-label-lg">{m.importAction}</span>
        </Link>
      }
    >
      {query.isPending ? (
        <div aria-busy="true" className="flex flex-col gap-6">
          <span className="sr-only">{m.loading}</span>
          <Skeleton className="h-56 w-full" />
          <div className="grid grid-cols-3 gap-6">
            {[0, 1, 2].map((i) => (
              <Skeleton key={i} className="h-44 w-full" />
            ))}
          </div>
        </div>
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : query.data.counts.all === 0 ? (
        <EmptyState
          icon="auto_stories"
          title={m.emptyTitle}
          description={m.emptyDescription}
          action={
            <Link to="/import" className={primaryButton}>
              <span className="font-label text-label-lg">{m.importAction}</span>
            </Link>
          }
        />
      ) : (
        <div className="flex flex-col gap-8">
          <RoadmapCard roadmap={query.data.roadmap} />
          <ChipGroup<Filter>
            label={m.filterLabel}
            value={filter}
            onChange={setFilter}
            options={[
              { value: 'ALL', label: m.filters.ALL, count: query.data.counts.all },
              { value: 'NOT_STARTED', label: m.filters.NOT_STARTED, count: query.data.counts.notStarted },
              { value: 'IN_PROGRESS', label: m.filters.IN_PROGRESS, count: query.data.counts.inProgress },
              { value: 'DONE', label: m.filters.DONE, count: query.data.counts.done },
            ]}
          />
          {query.data.items.length === 0 ? (
            <p className="rounded-lg border border-dashed border-outline-variant px-4 py-8 text-center text-body-md text-on-surface-variant">
              {m.emptyFiltered}
            </p>
          ) : (
            <ul aria-label={m.listLabel} className="grid grid-cols-3 gap-6">
              {withGaps(query.data.items, filter === 'ALL').map((entry) =>
                typeof entry === 'number' ? (
                  <li
                    key={`missing-${entry}`}
                    className="flex min-h-44 flex-col items-center justify-center gap-1 rounded-lg border border-dashed border-outline-variant/80 px-4 text-center"
                  >
                    <span className="font-label text-label-lg text-on-surface-variant">{m.missing(entry)}</span>
                    <span className="font-body text-label-sm text-on-surface-variant/80">{m.missingNote}</span>
                  </li>
                ) : (
                  <li key={entry.session}>
                    <LessonCard lesson={entry} />
                  </li>
                ),
              )}
            </ul>
          )}
        </div>
      )}
    </Page>
  )
}

/** Chèn số buổi còn thiếu giữa hai buổi đã nhập (chỉ ở bộ lọc Tất cả). */
function withGaps(items: LessonSummary[], fill: boolean): (LessonSummary | number)[] {
  if (!fill) return items
  const result: (LessonSummary | number)[] = []
  items.forEach((lesson, index) => {
    const previous = items[index - 1]
    if (previous) {
      for (let n = previous.session + 1; n < lesson.session; n++) result.push(n)
    }
    result.push(lesson)
  })
  return result
}

function LessonCard({ lesson }: { lesson: LessonSummary }) {
  const card = m.card
  return (
    <Link
      to={`/lessons/${lesson.session}`}
      aria-label={card.open(lesson.session, lesson.title)}
      className={cn(
        'group flex h-full min-h-44 flex-col gap-4 rounded-lg border bg-surface-container-lowest p-5 shadow-xs transition-[border-color,box-shadow] duration-state-change hover:border-primary/50 hover:shadow-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
        lesson.status === 'IN_PROGRESS' ? 'border-primary/40' : 'border-outline-variant/70',
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <span className="inline-flex items-center rounded-full bg-secondary-container px-3 py-0.5 font-label text-label-sm text-on-secondary-container">
          {card.session(lesson.session)}
        </span>
        <LessonStatusBadge status={lesson.status} />
      </div>
      <div className="flex flex-1 flex-col gap-1">
        <h3 className="line-clamp-2 font-headline text-title-lg text-on-surface group-hover:text-primary">
          {lesson.title}
        </h3>
        {lesson.studiedFrom && (
          <p className="font-body text-label-sm text-on-surface-variant tabular-nums">
            {formatDates(lesson.studiedFrom, lesson.studiedTo)}
          </p>
        )}
        <p className="font-body text-body-md text-on-surface-variant">
          {card.stats(lesson.wordCount, lesson.grammarCount + lesson.tenseCount)}
        </p>
      </div>
      <div className="flex flex-col gap-1.5">
        <div className="h-1.5 w-full overflow-hidden rounded-full bg-surface-container-high" aria-hidden="true">
          <div className="h-full rounded-full bg-primary" style={{ width: `${lesson.masteredPercent}%` }} />
        </div>
        <div className="flex items-center justify-between gap-2 font-label text-label-sm">
          <span className="text-on-surface-variant tabular-nums">{card.mastered(lesson.masteredPercent)}</span>
          {lesson.dueCount > 0 && <span className="text-primary tabular-nums">{card.due(lesson.dueCount)}</span>}
        </div>
      </div>
    </Link>
  )
}
