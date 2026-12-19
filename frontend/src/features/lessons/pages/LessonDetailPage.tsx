import { useId, useState, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { SpeakButton } from '@/components/shared/SpeakButton'
import { toast } from '@/components/shared/toast'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import type { GrammarTopic } from '@/features/grammar/api'
import { GrammarLesson } from '@/features/grammar/components/GrammarLesson'
import { GrammarStatusBadge } from '@/features/grammar/components/GrammarStatusBadge'
import type { LessonDetail, LessonStatus, LessonTopic } from '@/features/lessons/api'
import { useDeleteLesson, useLesson, useUpdateLessonStatus } from '@/features/lessons/hooks'
import { lessonMessages } from '@/features/lessons/messages'
import { formatDates } from '@/features/lessons/dates'
import type { ReviewMode } from '@/features/review/api'
import { useCreateSession } from '@/features/review/hooks'
import type { Word } from '@/features/vocabulary/api'
import { WordStatusBadge } from '@/features/vocabulary/components/WordList'
import { vocabularyMessages } from '@/features/vocabulary/messages'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'
import { cn } from '@/lib/utils'

const m = lessonMessages.detail
const STATUSES: LessonStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'DONE']
const POS = vocabularyMessages.words.partOfSpeech

/**
 * Một buổi học đầy đủ `/lessons/:session` (PRD 4.12; tự thiết kế theo token): đầu trang có số liệu, trạng thái buổi,
 * nút ôn từ của buổi và chuyển buổi; nội dung gồm Từ mới theo chủ đề, Ngữ pháp với toàn bộ bài học chi tiết (cùng cách
 * hiển thị màn Chi tiết ngữ pháp) và Thì đã học; mục lục dính bên phải.
 */
export function LessonDetailPage() {
  const params = useParams()
  const session = Number(params.session)
  const navigate = useNavigate()
  const query = useLesson(session)
  const remove = useDeleteLesson()
  const [confirmOpen, setConfirmOpen] = useState(false)
  const notFound = !Number.isInteger(session) || session < 1 || (query.error instanceof ApiError && query.error.status === 404)
  const data = query.data

  return (
    <Page
      title={m.title(Number.isInteger(session) ? session : 0)}
      subtitle={data?.lesson.title}
      back={{ to: '/lessons', label: m.back }}
      actions={
        data ? (
          <ConfirmDialog
            open={confirmOpen}
            onOpenChange={setConfirmOpen}
            trigger={
              <button type="button" className={secondaryButton}>
                <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                  delete
                </span>
                <span className="font-label text-label-lg">{m.delete}</span>
              </button>
            }
            title={m.deleteTitle(session)}
            description={m.deleteDescription}
            confirmLabel={m.delete}
            destructive
            pending={remove.isPending}
            onConfirm={() =>
              remove.mutate(session, {
                onSuccess: () => {
                  setConfirmOpen(false)
                  toast(m.deleted(session))
                  void navigate('/lessons', { replace: true })
                },
                onError: (error) => {
                  setConfirmOpen(false)
                  toast(errorMessage(error))
                },
              })
            }
          />
        ) : undefined
      }
    >
      {notFound ? (
        <EmptyState
          icon="search_off"
          title={m.notFoundTitle(Number.isInteger(session) ? session : 0)}
          description={m.notFoundDescription}
          action={
            <Link to="/import" className={primaryButton}>
              <span className="font-label text-label-lg">{lessonMessages.list.importAction}</span>
            </Link>
          }
        />
      ) : query.isPending ? (
        <div aria-busy="true" className="flex flex-col gap-6">
          <span className="sr-only">{m.loading}</span>
          <Skeleton className="h-48 w-full" />
          <Skeleton className="h-96 w-full" />
        </div>
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : (
        <LessonView detail={query.data} />
      )}
    </Page>
  )
}

function LessonView({ detail }: { detail: LessonDetail }) {
  const { lesson } = detail
  const wordsId = useId()
  const grammarId = useId()
  const tensesId = useId()
  const topicId = (index: number) => `${wordsId}-topic-${index}`
  const ruleId = (index: number) => `${grammarId}-rule-${index}`

  return (
    <div className="flex flex-col gap-8">
      <LessonHeader detail={detail} />

      <div className="grid grid-cols-12 items-start gap-8">
        <div className="col-span-9 flex flex-col gap-10">
          <section aria-labelledby={wordsId} className="flex scroll-mt-24 flex-col gap-5">
            <SectionHeading id={wordsId} icon="translate" title={m.wordsHeading} meta={m.wordsCount(lesson.wordCount)} />
            {detail.topics.length === 0 ? (
              <p className="font-body text-body-md text-on-surface-variant">{m.noWords}</p>
            ) : (
              detail.topics.map((topic, index) => <TopicCard key={topic.categoryId} id={topicId(index)} topic={topic} />)
            )}
          </section>

          <section aria-labelledby={grammarId} className="flex scroll-mt-24 flex-col gap-5">
            <SectionHeading id={grammarId} icon="menu_book" title={m.grammarHeading} />
            {detail.grammar.length === 0 ? (
              <p className="font-body text-body-md text-on-surface-variant">{m.noGrammar}</p>
            ) : (
              detail.grammar.map((rule, index) => <RuleCard key={rule.id} id={ruleId(index)} rule={rule} />)
            )}
          </section>

          {detail.tenses.length > 0 && (
            <section aria-labelledby={tensesId} className="flex scroll-mt-24 flex-col gap-5">
              <SectionHeading id={tensesId} icon="schedule" title={m.tensesHeading} meta={m.tensesHint} />
              <ul className="grid grid-cols-2 gap-4">
                {detail.tenses.map((tense) => (
                  <li key={tense.id}>
                    <Link
                      to={`/grammar/${tense.id}`}
                      className="flex h-full flex-col gap-2 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-5 shadow-xs transition-colors duration-state-change hover:border-primary/50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <span className="font-headline text-title-lg text-on-surface">{tense.titleVi}</span>
                        <GrammarStatusBadge status={tense.status} />
                      </div>
                      {tense.titleEn && (
                        <span lang="en" className="font-body text-body-md text-on-surface-variant">
                          {tense.titleEn}
                        </span>
                      )}
                      <span lang="en" className="font-mono text-label-sm text-primary">
                        {tense.formula}
                      </span>
                    </Link>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>

        <nav aria-label={m.toc} className="sticky top-24 col-span-3 flex flex-col gap-1 rounded-lg border border-outline-variant/60 bg-surface-container-lowest p-4">
          <TocLink href={`#${wordsId}`} strong>
            {m.wordsHeading}
          </TocLink>
          {detail.topics.map((topic, index) => (
            <TocLink key={topic.categoryId} href={`#${topicId(index)}`}>
              {topic.categoryName}
            </TocLink>
          ))}
          <TocLink href={`#${grammarId}`} strong>
            {m.grammarHeading}
          </TocLink>
          {detail.grammar.map((rule, index) => (
            <TocLink key={rule.id} href={`#${ruleId(index)}`}>
              {rule.titleVi}
            </TocLink>
          ))}
          {detail.tenses.length > 0 && (
            <TocLink href={`#${tensesId}`} strong>
              {m.tensesHeading}
            </TocLink>
          )}
        </nav>
      </div>
    </div>
  )
}

function LessonHeader({ detail }: { detail: LessonDetail }) {
  const { lesson } = detail
  const status = useUpdateLessonStatus(lesson.session)
  const createSession = useCreateSession()
  const navigate = useNavigate()
  const [pendingMode, setPendingMode] = useState<ReviewMode | null>(null)

  const startReview = (mode: ReviewMode) => {
    setPendingMode(mode)
    createSession.mutate(
      { mode, scope: 'LESSON', categoryId: null, lessonId: detail.lessonId },
      {
        onSuccess: (view) => {
          setPendingMode(null)
          if (view.id === null) toast(m.reviewEmpty)
          else void navigate('/review')
        },
        onError: (error) => {
          setPendingMode(null)
          toast(errorMessage(error))
        },
      },
    )
  }

  return (
    <section className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="flex min-w-0 flex-col gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center rounded-full bg-primary px-3 py-0.5 font-label text-label-sm text-on-primary">
              {m.title(lesson.session)}
            </span>
            {lesson.studiedFrom && (
              <span className="inline-flex items-center gap-1 font-body text-label-sm text-on-surface-variant tabular-nums">
                <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                  calendar_month
                </span>
                {formatDates(lesson.studiedFrom, lesson.studiedTo)}
              </span>
            )}
          </div>
          <h2 className="font-headline text-headline-lg text-balance text-on-surface">{lesson.title}</h2>
        </div>
        <nav aria-label={m.pager} className="flex items-center gap-2">
          <PagerLink session={detail.prevSession} label={detail.prevSession ? m.prevLabel(detail.prevSession) : ''} icon="chevron_left" />
          <PagerLink session={detail.nextSession} label={detail.nextSession ? m.nextLabel(detail.nextSession) : ''} icon="chevron_right" />
        </nav>
      </div>

      <dl className="grid grid-cols-4 gap-4">
        <HeaderStat label={m.stats.words} value={String(lesson.wordCount)} icon="translate" />
        <HeaderStat label={m.stats.mastered} value={`${lesson.masteredPercent}%`} icon="verified" />
        <HeaderStat label={m.stats.due} value={String(lesson.dueCount)} icon="today" highlight={lesson.dueCount > 0} />
        <HeaderStat label={m.stats.grammar} value={String(lesson.grammarCount + lesson.tenseCount)} icon="menu_book" />
      </dl>

      <div className="flex flex-wrap items-center justify-between gap-4 border-t border-outline-variant/50 pt-5">
        <div role="group" aria-label={m.statusGroup} className="flex flex-wrap items-center gap-2">
          <span aria-hidden="true" className="mr-1 font-label text-label-sm text-on-surface-variant">
            {m.statusLabel}
          </span>
          {STATUSES.map((value) => {
            const selected = lesson.status === value
            return (
              <button
                key={value}
                type="button"
                aria-pressed={selected}
                onClick={() => status.mutate(value)}
                className={cn(
                  'inline-flex items-center gap-1.5 rounded-full px-4 py-1.5 font-label text-label-sm transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
                  selected
                    ? 'bg-primary text-on-primary'
                    : 'border border-outline-variant/70 bg-surface-container-low text-on-surface hover:bg-secondary-container hover:text-on-secondary-container',
                )}
              >
                {selected && (
                  <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                    check
                  </span>
                )}
                {lessonMessages.status[value]}
              </button>
            )
          })}
        </div>
        <div className="flex flex-wrap gap-3">
          <Link to={`/lessons/${lesson.session}/practice`} className={secondaryButton}>
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              quiz
            </span>
            <span className="font-label text-label-lg">{m.practice}</span>
          </Link>
          <button
            type="button"
            className={cn(secondaryButton, 'disabled:opacity-60')}
            disabled={createSession.isPending || lesson.wordCount === 0}
            onClick={() => startReview('DAILY')}
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              keyboard
            </span>
            <span className="font-label text-label-lg">{pendingMode === 'DAILY' ? m.reviewing : m.reviewTyping}</span>
          </button>
          <button
            type="button"
            className={cn(primaryButton, 'disabled:opacity-60')}
            disabled={createSession.isPending || lesson.wordCount === 0}
            onClick={() => startReview('FLASHCARD')}
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              style
            </span>
            <span className="font-label text-label-lg">{pendingMode === 'FLASHCARD' ? m.reviewing : m.reviewFlashcard}</span>
          </button>
        </div>
      </div>
    </section>
  )
}

function HeaderStat({ label, value, icon, highlight = false }: { label: string; value: string; icon: string; highlight?: boolean }) {
  return (
    <div
      className={cn(
        'flex flex-col gap-0.5 rounded-md border px-4 py-3',
        highlight ? 'border-primary/30 bg-secondary-container/50' : 'border-outline-variant/50 bg-surface-container-low/60',
      )}
    >
      <dt className="flex items-center gap-1.5 font-label text-label-sm text-on-surface-variant">
        <span className="material-symbols-outlined text-[18px] text-primary" aria-hidden="true">
          {icon}
        </span>
        {label}
      </dt>
      <dd className="pl-6 font-headline text-title-lg text-on-surface tabular-nums">{value}</dd>
    </div>
  )
}

function PagerLink({ session, label, icon }: { session: number | null; label: string; icon: string }) {
  const base =
    'inline-flex items-center gap-1 rounded-full border border-outline-variant/70 px-3 py-1.5 font-label text-label-sm'
  if (session === null) {
    return (
      <span aria-hidden="true" className={cn(base, 'text-on-surface-variant/40')}>
        <span className="material-symbols-outlined text-[18px]">{icon}</span>
      </span>
    )
  }
  return (
    <Link
      to={`/lessons/${session}`}
      aria-label={label}
      className={cn(
        base,
        'text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
      )}
    >
      {icon === 'chevron_left' && (
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          {icon}
        </span>
      )}
      {m.prev(session)}
      {icon === 'chevron_right' && (
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          {icon}
        </span>
      )}
    </Link>
  )
}

function SectionHeading({ id, icon, title, meta }: { id: string; icon: string; title: string; meta?: string }) {
  return (
    <div className="flex items-end justify-between gap-3 border-b border-outline-variant/50 pb-3">
      <h2 id={id} className="flex items-center gap-2 font-headline text-headline-md text-on-surface">
        <span className="material-symbols-outlined text-[24px] text-primary" aria-hidden="true">
          {icon}
        </span>
        {title}
      </h2>
      {meta && <span className="font-body text-label-sm text-on-surface-variant">{meta}</span>}
    </div>
  )
}

function TopicCard({ id, topic }: { id: string; topic: LessonTopic }) {
  return (
    <section id={id} aria-label={m.topicWords(topic.categoryName)} className="flex scroll-mt-24 flex-col gap-3 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
      <div className="flex items-center justify-between gap-3">
        <h3 className="font-headline text-title-lg text-on-surface">
          {topic.categoryName}
          <span className="ml-2 font-body text-label-sm text-on-surface-variant">{m.wordsCount(topic.words.length)}</span>
        </h3>
        <Link
          to={`/categories/${topic.categoryId}`}
          className="inline-flex items-center gap-1 font-label text-label-sm text-primary hover:underline"
        >
          {m.openCategory}
          <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
            arrow_forward
          </span>
        </Link>
      </div>
      <ul className="flex flex-col divide-y divide-outline-variant/40">
        {topic.words.map((word) => (
          <WordRow key={word.id} word={word} />
        ))}
      </ul>
    </section>
  )
}

function WordRow({ word }: { word: Word }) {
  return (
    <li className="flex items-start justify-between gap-4 py-3.5 first:pt-1 last:pb-0">
      <div className="flex min-w-0 flex-col gap-1">
        <div className="flex flex-wrap items-center gap-2">
          <span lang="en" className="font-headline text-title-lg break-words text-on-surface">
            {word.term}
          </span>
          <SpeakButton text={word.term} />
          {word.partOfSpeech && (
            <span className="rounded-full bg-surface-container px-2.5 py-0.5 font-label text-label-sm text-on-surface-variant">
              {POS[word.partOfSpeech]}
            </span>
          )}
        </div>
        <p className="font-body text-body-lg break-words text-on-surface">{word.meaning}</p>
        {word.example && (
          <div className="mt-0.5 border-l-2 border-primary/30 pl-3">
            <p lang="en" className="font-body text-body-md break-words text-on-surface">
              {word.example}
            </p>
            {word.exampleMeaning && (
              <p className="font-body text-label-sm break-words text-on-surface-variant">{word.exampleMeaning}</p>
            )}
          </div>
        )}
      </div>
      <div className="flex shrink-0 flex-col items-end gap-1.5">
        <WordStatusBadge box={word.box} />
        {word.dueToday && (
          <span className="inline-flex items-center gap-1 font-label text-label-sm whitespace-nowrap text-primary">
            <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
              today
            </span>
            {vocabularyMessages.words.dueToday}
          </span>
        )}
      </div>
    </li>
  )
}

function RuleCard({ id, rule }: { id: string; rule: GrammarTopic }) {
  return (
    <article id={id} className="flex scroll-mt-24 flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex min-w-0 flex-col gap-1">
          <h3 className="font-headline text-headline-md break-words text-on-surface">{rule.titleVi}</h3>
          {rule.titleEn && (
            <p lang="en" className="font-body text-body-md text-on-surface-variant">
              {rule.titleEn}
            </p>
          )}
        </div>
        <div className="flex items-center gap-3">
          <GrammarStatusBadge status={rule.status} />
          <Link to={`/grammar/${rule.id}`} className="inline-flex items-center gap-1 font-label text-label-sm text-primary hover:underline">
            {m.openGrammar}
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              open_in_new
            </span>
          </Link>
        </div>
      </div>
      <Field label={m.formula}>
        <div className="rounded-md border border-outline-variant/50 bg-surface-container-low px-4 py-3">
          <span lang="en" className="font-mono text-mono-md break-words text-primary">
            {rule.formula}
          </span>
        </div>
      </Field>
      <Field label={m.description}>
        <p className="font-body text-body-lg text-pretty whitespace-pre-line break-words text-on-surface">{rule.description}</p>
      </Field>
      <Field label={m.example}>
        <div className="flex flex-col gap-1 rounded-md border border-outline-variant/50 bg-surface-container-low/60 px-4 py-3">
          {rule.exampleVi ? (
            <>
              <p lang="en" className="font-body text-body-lg break-words text-on-surface">
                {rule.exampleEn}
              </p>
              <p className="font-body text-body-md break-words text-on-surface-variant">{rule.exampleVi}</p>
            </>
          ) : (
            <p className="font-body text-body-lg whitespace-pre-line break-words text-on-surface">{rule.example}</p>
          )}
        </div>
      </Field>
      <GrammarLesson details={rule.details} />
    </article>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-1.5">
      <span className="font-label text-label-sm text-on-surface-variant">{label}</span>
      {children}
    </div>
  )
}

function TocLink({ href, strong = false, children }: { href: string; strong?: boolean; children: ReactNode }) {
  return (
    <a
      href={href}
      className={cn(
        'truncate rounded-md px-3 py-1.5 transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
        strong ? 'font-label text-label-lg text-on-surface' : 'pl-6 font-body text-label-sm text-on-surface-variant',
      )}
    >
      {children}
    </a>
  )
}
