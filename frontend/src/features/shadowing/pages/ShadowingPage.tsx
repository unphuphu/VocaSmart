import { useState } from 'react'
import { useSearchParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { QuickAddWordButton } from '@/app/layout/QuickAddWordDialog'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import type { ShadowingLessonSummary } from '@/features/shadowing/api'
import { LessonPractice } from '@/features/shadowing/components/LessonPractice'
import { OtherLessons } from '@/features/shadowing/components/OtherLessons'
import { useShadowingLesson, useShadowingLessons } from '@/features/shadowing/hooks'
import { shadowingMessages as m } from '@/features/shadowing/messages'
import { parseTopic, pickLesson, TOPIC_PARAM, TOPICS, type Speed } from '@/features/shadowing/params'

/**
 * Chuyển từ `.stitch/designs/shadowing.html` (PRD 4.8, kiến trúc mục 9.5): chip chủ đề, trình phát từng câu, bản
 * chép lời, chấm điểm từng câu và *Bài luyện khác*. Chủ đề và bài lưu trên `?topic=&lesson=` (kiến trúc mục 9.2).
 */
export function ShadowingPage() {
  const [params, setParams] = useSearchParams()
  const topic = parseTopic(params.get('topic'))
  const [speed, setSpeed] = useState<Speed>(1)
  const lessons = useShadowingLessons()
  const topicLessons = lessons.data?.items.filter((lesson) => lesson.topic === topic) ?? []
  const current = pickLesson(topicLessons, params.get('lesson'))

  const selectTopic = (next: typeof topic) =>
    setParams(
      (search) => {
        search.set('topic', TOPIC_PARAM[next])
        search.delete('lesson')
        return search
      },
      { replace: true },
    )

  return (
    <Page title={m.title} subtitle={m.subtitle} actions={<QuickAddWordButton />}>
      <div className="flex flex-col gap-6">
        <ChipGroup
          label={m.topicsLabel}
          options={TOPICS.map((value) => ({ value, label: m.topic[value] }))}
          value={topic}
          onChange={selectTopic}
        />
        {lessons.isPending && <WorkspaceSkeleton />}
        {lessons.isError && <ErrorState error={lessons.error} onRetry={() => void lessons.refetch()} />}
        {lessons.isSuccess &&
          (current ? (
            <LessonWorkspace
              lessonId={current.id}
              topicLessons={topicLessons}
              speed={speed}
              onSpeedChange={setSpeed}
            />
          ) : (
            <EmptyState icon="graphic_eq" title={m.emptyTopicTitle} description={m.emptyTopicDescription} />
          ))}
      </div>
    </Page>
  )
}

interface LessonWorkspaceProps {
  lessonId: string
  topicLessons: ShadowingLessonSummary[]
  speed: Speed
  onSpeedChange: (speed: Speed) => void
}

function LessonWorkspace({ lessonId, topicLessons, speed, onSpeedChange }: LessonWorkspaceProps) {
  const lesson = useShadowingLesson(lessonId)

  if (lesson.isSuccess && lesson.data.sentences.length > 0) {
    return (
      <LessonPractice
        key={lesson.data.id}
        lesson={lesson.data}
        topicLessons={topicLessons}
        speed={speed}
        onSpeedChange={onSpeedChange}
      />
    )
  }

  return (
    <div className="grid grid-cols-12 items-start gap-6">
      <div className="col-span-8">
        {lesson.isPending && <LessonSkeleton />}
        {lesson.isError && <ErrorState error={lesson.error} onRetry={() => void lesson.refetch()} />}
        {lesson.isSuccess && (
          <EmptyState icon="graphic_eq" title={m.emptyLessonTitle} description={m.emptyLessonDescription} />
        )}
      </div>
      <div className="col-span-4 flex flex-col gap-6">
        <OtherLessons lessons={topicLessons} currentId={lessonId} speed={speed} />
      </div>
    </div>
  )
}

function LessonSkeleton() {
  return (
    <div aria-busy="true">
      <span className="sr-only">{m.loadingLesson}</span>
      <LessonSkeletonBlocks />
    </div>
  )
}

function WorkspaceSkeleton() {
  return (
    <div aria-busy="true" className="grid grid-cols-12 items-start gap-6">
      <span className="sr-only">{m.loadingLessons}</span>
      <div className="col-span-8">
        <LessonSkeletonBlocks />
      </div>
      <div className="col-span-4 flex flex-col gap-6">
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-48 w-full" />
      </div>
    </div>
  )
}

function LessonSkeletonBlocks() {
  return (
    <div className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6">
      <Skeleton className="h-7 w-1/2" />
      <Skeleton className="h-24 w-full" />
      {Array.from({ length: 4 }, (_, index) => (
        <Skeleton key={index} className="h-16 w-full" />
      ))}
    </div>
  )
}
