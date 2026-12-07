import { Link } from 'react-router'

import type { ShadowingLessonSummary } from '@/features/shadowing/api'
import { formatDuration, shadowingMessages } from '@/features/shadowing/messages'
import { lessonPath } from '@/features/shadowing/params'
import { cn } from '@/lib/utils'

const m = shadowingMessages.others

interface OtherLessonsProps {
  lessons: ShadowingLessonSummary[]
  currentId: string
  speed: number
}

/** Khung *Bài luyện khác* (shadowing.html): các bài của chủ đề đang chọn, thời lượng theo tốc độ đang chọn. */
export function OtherLessons({ lessons, currentId, speed }: OtherLessonsProps) {
  return (
    <article
      aria-labelledby="other-lessons-heading"
      className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <header className="flex items-center justify-between gap-2">
        <h2 id="other-lessons-heading" className="font-headline text-title-lg text-on-surface">
          {m.title}
        </h2>
        <span className="font-label text-label-sm text-on-surface-variant">{m.count(lessons.length)}</span>
      </header>
      <ul className="flex flex-col divide-y divide-outline-variant/40">
        {lessons.map((lesson) => {
          const current = lesson.id === currentId
          const duration = formatDuration(lesson.durationMs / speed)
          return (
            <li key={lesson.id} className="py-1 first:pt-0 last:pb-0">
              <Link
                to={lessonPath(lesson)}
                aria-current={current ? 'page' : undefined}
                className={cn(
                  '-mx-2 flex items-center justify-between gap-2 rounded-md px-2 py-2 transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-primary',
                  current && 'bg-secondary-container/50',
                )}
              >
                <span className="flex min-w-0 flex-col">
                  <span lang="en" className="font-title text-title-md text-on-surface">
                    {lesson.title}
                  </span>
                  {(current || lesson.lastAttempt) && (
                    <span className="font-label text-label-sm text-on-surface-variant">
                      {[current ? m.current : null, lesson.lastAttempt ? m.lastScore(lesson.lastAttempt.totalScore) : null]
                        .filter(Boolean)
                        .join(' • ')}
                    </span>
                  )}
                </span>
                <span className="shrink-0 font-mono text-mono-md text-on-surface-variant tabular-nums">{duration}</span>
              </Link>
            </li>
          )
        })}
      </ul>
    </article>
  )
}
