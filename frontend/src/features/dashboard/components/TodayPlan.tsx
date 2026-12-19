import { Link } from 'react-router'

import type { Dashboard } from '@/features/dashboard/api'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import { dashboardMessages } from '@/features/dashboard/messages'
import { useLessons } from '@/features/lessons/hooks'
import { cn } from '@/lib/utils'

const m = dashboardMessages.today

interface Task {
  key: string
  icon: string
  title: string
  description: string
  done: boolean
  action: { to: string; label: string } | null
}

/**
 * Thẻ *Hôm nay học gì* ở Tổng quan (Q63): ôn từ đến hạn theo lượt 50 từ lâu nhất, học tiếp buổi (`roadmap.resume`) và
 * luyện tập buổi đó, kèm nút *Học tiếp*. Mọi số từ `GET /dashboard` và `GET /lessons`; lỗi tải buổi học thì chỉ hiện
 * việc ôn từ. Người dùng chưa có từ và chưa nhập buổi nào thì ẩn thẻ (khối Kiểm tra từ mới đã có trạng thái trống).
 */
export function TodayPlan({ data }: { data: Dashboard }) {
  const lessons = useLessons()
  const list = lessons.data
  if (data.totalWords === 0 && (!list || list.items.length === 0)) return null

  const resume = list?.roadmap.resume ?? null
  const resumeLesson = list?.items.find((lesson) => lesson.session === resume)

  const reviewDone = data.dueToday === 0 || data.reviewedToday >= data.dailyGoal
  const tasks: Task[] = [
    {
      key: 'review',
      icon: 'style',
      title: m.review.title,
      description:
        data.dueToday === 0
          ? m.review.clear
          : data.reviewedToday >= data.dailyGoal
            ? m.review.goalReached(data.reviewedToday, data.dailyGoal)
            : m.review.due(data.dueToday, data.reviewedToday, data.dailyGoal),
      done: reviewDone,
      action: data.dueToday > 0 ? { to: '/review?mode=flashcard', label: m.review.action } : null,
    },
  ]
  if (list) {
    if (resumeLesson) {
      const practicedToday = resumeLesson.lastPracticedOn === data.today
      tasks.push(
        {
          key: 'lesson',
          icon: 'auto_stories',
          title: m.lesson.title(resumeLesson.session, resumeLesson.title),
          description: m.lesson.description(resumeLesson.wordCount, resumeLesson.dueCount),
          done: false,
          action: { to: `/lessons/${resumeLesson.session}`, label: m.lesson.action },
        },
        {
          key: 'practice',
          icon: 'quiz',
          title: m.practice.title(resumeLesson.session),
          description: practicedToday
            ? m.practice.doneToday(resumeLesson.practiceBestPercent)
            : resumeLesson.practiceBestPercent === null
              ? m.practice.first
              : m.practice.best(resumeLesson.practiceBestPercent),
          done: practicedToday,
          action: { to: `/lessons/${resumeLesson.session}/practice`, label: m.practice.action },
        },
      )
    } else {
      const none = list.items.length === 0
      tasks.push({
        key: 'lesson',
        icon: 'upload',
        title: none ? m.lesson.noLessonTitle : m.lesson.allDoneTitle,
        description: none ? m.lesson.noLessonDescription : m.lesson.allDoneDescription,
        done: !none,
        action: list.roadmap.next === null ? null : { to: '/import', label: m.lesson.importAction },
      })
    }
  }
  const doneCount = tasks.filter((task) => task.done).length

  return (
    <article
      aria-labelledby="dashboard-today-title"
      className="flex flex-col gap-5 rounded-lg border border-primary/20 bg-surface-container-lowest p-6 shadow-xs"
    >
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h2 id="dashboard-today-title" className="font-headline text-headline-md text-on-surface">
            {m.title}
          </h2>
          <p className="font-body text-body-md text-on-surface-variant">
            {m.subtitle} • <span className="tabular-nums">{m.progress(doneCount, tasks.length)}</span>
          </p>
        </div>
        {resumeLesson && (
          <Link to={`/lessons/${resumeLesson.session}`} className={primaryButton}>
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              play_arrow
            </span>
            <span className="font-label text-label-lg">{m.resume(resumeLesson.session)}</span>
          </Link>
        )}
      </header>
      <ul aria-label={m.title} className="flex flex-col divide-y divide-outline-variant/50">
        {tasks.map((task) => (
          <li key={task.key} className="flex items-center gap-4 py-3 first:pt-0 last:pb-0">
            <span
              className={cn(
                'material-symbols-outlined text-[24px]',
                task.done ? 'text-primary' : 'text-on-surface-variant',
              )}
              aria-hidden="true"
            >
              {task.done ? 'check_circle' : task.icon}
            </span>
            <div className="flex min-w-0 flex-1 flex-col gap-0.5">
              <p className="font-label text-label-lg text-on-surface">
                {task.title}
                <span className="sr-only">{` (${task.done ? m.done : m.todo})`}</span>
              </p>
              <p className="font-body text-body-md text-on-surface-variant">{task.description}</p>
            </div>
            {task.action && (
              <Link to={task.action.to} className={cn(secondaryButton, 'shrink-0')}>
                <span className="font-label text-label-lg">{task.action.label}</span>
              </Link>
            )}
          </li>
        ))}
      </ul>
    </article>
  )
}
