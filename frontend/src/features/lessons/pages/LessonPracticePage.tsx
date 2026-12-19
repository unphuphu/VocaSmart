import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { SpeakButton } from '@/components/shared/SpeakButton'
import { toast } from '@/components/shared/toast'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import type { PracticeCheckResult, PracticeQuestion, PracticeSet } from '@/features/lessons/api'
import { useCheckPractice, useCreatePractice, useLesson } from '@/features/lessons/hooks'
import { lessonMessages } from '@/features/lessons/messages'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'
import { speak } from '@/lib/speech'
import { cn } from '@/lib/utils'

const m = lessonMessages.practice
type CountValue = '10' | '20' | '30'

/**
 * Luyện tập theo buổi `/lessons/:session/practice` (PRD 4.13, spec SPEC-lesson-practice.md): chọn số câu, làm từng
 * câu trắc nghiệm (server chấm từng câu), xem đáp án và câu ví dụ ngay, cuối bộ có điểm và danh sách từ sai.
 * Luyện tập không đổi lịch ôn nên không làm mới dữ liệu buổi học.
 */
export function LessonPracticePage() {
  const params = useParams()
  const session = Number(params.session)
  const validSession = Number.isInteger(session) && session > 0
  const lesson = useLesson(session)
  const create = useCreatePractice(session)
  const [count, setCount] = useState<CountValue>('10')
  const [practice, setPractice] = useState<PracticeSet | null>(null)
  const notFound = !validSession || (lesson.error instanceof ApiError && lesson.error.status === 404)

  const start = () =>
    create.mutate(Number(count), {
      onSuccess: setPractice,
      onError: (error) => toast(errorMessage(error)),
    })

  return (
    <Page
      title={m.title(validSession ? session : 0)}
      subtitle={lesson.data?.lesson.title}
      back={{ to: `/lessons/${validSession ? session : ''}`, label: m.back(validSession ? session : 0) }}
    >
      {notFound ? (
        <EmptyState
          icon="search_off"
          title={lessonMessages.detail.notFoundTitle(validSession ? session : 0)}
          description={lessonMessages.detail.notFoundDescription}
          action={
            <Link to="/import" className={primaryButton}>
              <span className="font-label text-label-lg">{lessonMessages.list.importAction}</span>
            </Link>
          }
        />
      ) : lesson.isPending ? (
        <div aria-busy="true" className="flex flex-col gap-6">
          <span className="sr-only">{m.loading}</span>
          <Skeleton className="h-72 w-full" />
        </div>
      ) : lesson.isError ? (
        <ErrorState error={lesson.error} onRetry={() => void lesson.refetch()} />
      ) : practice === null ? (
        <PracticeSetup
          wordCount={lesson.data.lesson.wordCount}
          count={count}
          onCountChange={setCount}
          pending={create.isPending}
          onStart={start}
        />
      ) : practice.questions.length === 0 ? (
        <EmptyState
          icon="quiz"
          title={m.tooFewTitle}
          description={m.tooFewDescription}
          action={
            <Link to={`/lessons/${session}`} className={primaryButton}>
              <span className="font-label text-label-lg">{m.backToLesson}</span>
            </Link>
          }
        />
      ) : (
        <PracticeRun key={practice.seed} practice={practice} restarting={create.isPending} onRestart={start} />
      )}
    </Page>
  )
}

function PracticeSetup({
  wordCount,
  count,
  onCountChange,
  pending,
  onStart,
}: {
  wordCount: number
  count: CountValue
  onCountChange: (value: CountValue) => void
  pending: boolean
  onStart: () => void
}) {
  return (
    <section
      aria-labelledby="practice-setup"
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs"
    >
      <div className="flex flex-col gap-2">
        <h2 id="practice-setup" className="font-headline text-headline-md text-on-surface">
          {lessonMessages.detail.practice}
        </h2>
        <p className="font-body text-body-md text-on-surface-variant">{m.intro(wordCount)}</p>
      </div>
      <ul className="grid grid-cols-4 gap-4">
        {m.kinds.map((kind) => (
          <li key={kind.label} className="flex flex-col gap-2 rounded-lg bg-surface-container-low p-4">
            <span className="material-symbols-outlined text-[22px] text-primary" aria-hidden="true">
              {kind.icon}
            </span>
            <span className="font-label text-label-lg text-on-surface">{kind.label}</span>
            <span className="font-body text-label-sm text-on-surface-variant">{kind.hint}</span>
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap items-center justify-between gap-4 border-t border-outline-variant/50 pt-5">
        <div className="flex items-center gap-3">
          <span aria-hidden="true" className="font-label text-label-sm text-on-surface-variant">
            {m.countLabel}
          </span>
          <ChipGroup<CountValue>
            label={m.countLabel}
            value={count}
            onChange={onCountChange}
            options={m.countOptions.map((o) => ({ value: String(o.value) as CountValue, label: o.label }))}
          />
        </div>
        <button type="button" className={cn(primaryButton, 'disabled:opacity-60')} disabled={pending} onClick={onStart}>
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            play_arrow
          </span>
          <span className="font-label text-label-lg">{pending ? m.starting : m.start}</span>
        </button>
      </div>
    </section>
  )
}

interface Answer {
  choice: number
  result: PracticeCheckResult
}

function PracticeRun({
  practice,
  restarting,
  onRestart,
}: {
  practice: PracticeSet
  restarting: boolean
  onRestart: () => void
}) {
  const check = useCheckPractice(practice.session)
  const [position, setPosition] = useState(0)
  const [answers, setAnswers] = useState<Record<number, Answer>>({})
  const [finished, setFinished] = useState(false)
  const [stale, setStale] = useState(false)
  const nextRef = useRef<HTMLButtonElement>(null)
  const total = practice.questions.length
  const question = practice.questions[position]!
  const answer = answers[question.index]

  const choose = useCallback(
    (choice: number) => {
      if (answer || check.isPending || stale || choice >= question.options.length) return
      check.mutate(
        { seed: practice.seed, count: practice.count, index: question.index, choice },
        {
          onSuccess: (result) => setAnswers((prev) => ({ ...prev, [question.index]: { choice, result } })),
          onError: (error) => {
            if (error instanceof ApiError && error.status === 404) setStale(true)
            else toast(errorMessage(error))
          },
        },
      )
    },
    [answer, check, stale, question, practice.seed, practice.count],
  )

  const next = useCallback(() => {
    if (!answer) return
    if (position + 1 < total) setPosition(position + 1)
    else setFinished(true)
  }, [answer, position, total])

  // Dạng Nghe: tự đọc từ khi hiện câu.
  useEffect(() => {
    if (!finished && question.type === 'LISTEN') speak(question.prompt)
  }, [finished, question])

  // Trả lời xong thì đưa focus tới nút sang câu sau: Enter bấm được ngay, trình đọc màn hình đọc phản hồi.
  useEffect(() => {
    if (answer) nextRef.current?.focus()
  }, [answer])

  useEffect(() => {
    if (finished) return
    const onKey = (event: KeyboardEvent) => {
      if (event.altKey || event.ctrlKey || event.metaKey) return
      if (/^[1-4]$/.test(event.key)) {
        event.preventDefault()
        choose(Number(event.key) - 1)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [choose, finished])

  if (finished) {
    return <PracticeSummary practice={practice} answers={answers} restarting={restarting} onRestart={onRestart} />
  }

  return (
    <section
      aria-label={m.progress(position + 1, total)}
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs"
    >
      <div className="flex items-center justify-between gap-4">
        <span className="font-label text-label-lg text-on-surface tabular-nums">{m.progress(position + 1, total)}</span>
        <span className="font-body text-label-sm text-on-surface-variant">{m.keyboardHint}</span>
      </div>
      <div
        role="progressbar"
        aria-label={m.progressLabel}
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={Object.keys(answers).length}
        className="h-2 overflow-hidden rounded-full bg-surface-container-high"
      >
        <div
          className="h-full rounded-full bg-primary transition-[width] duration-state-change"
          style={{ width: `${(Object.keys(answers).length / total) * 100}%` }}
        />
      </div>

      <QuestionPrompt question={question} revealed={Boolean(answer)} />

      <div role="group" aria-label={m.optionsLabel} className="grid grid-cols-2 gap-3">
        {question.options.map((option, i) => {
          const isAnswer = answer?.result.answer === i
          const isWrongChoice = answer && answer.choice === i && !answer.result.correct
          return (
            <button
              key={`${question.index}-${i}`}
              type="button"
              onClick={() => choose(i)}
              disabled={Boolean(answer) || check.isPending || stale}
              aria-keyshortcuts={String(i + 1)}
              lang={question.type === 'TERM' || question.type === 'CLOZE' ? 'en' : undefined}
              className={cn(
                'flex items-center gap-3 rounded-lg border px-4 py-3 text-left font-body text-body-lg transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
                isAnswer
                  ? 'border-primary bg-primary-container text-on-primary-container'
                  : isWrongChoice
                    ? 'border-error bg-error-container text-on-error-container'
                    : 'border-outline-variant/70 bg-surface-container-low text-on-surface enabled:hover:border-primary/50 enabled:hover:bg-secondary-container',
                answer && !isAnswer && !isWrongChoice && 'opacity-70',
              )}
            >
              <span
                aria-hidden="true"
                className="inline-flex size-7 shrink-0 items-center justify-center rounded-full bg-surface-container-highest font-label text-label-sm text-on-surface-variant"
              >
                {i + 1}
              </span>
              <span>{option}</span>
              {isAnswer && (
                <span className="material-symbols-outlined ml-auto text-[20px]" aria-hidden="true">
                  check_circle
                </span>
              )}
              {isWrongChoice && (
                <span className="material-symbols-outlined ml-auto text-[20px]" aria-hidden="true">
                  cancel
                </span>
              )}
            </button>
          )
        })}
      </div>

      {stale && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-error-container px-4 py-3 text-on-error-container">
          <span className="font-body text-body-md">{m.stale}</span>
          <button type="button" className={secondaryButton} disabled={restarting} onClick={onRestart}>
            <span className="font-label text-label-lg">{m.again}</span>
          </button>
        </div>
      )}

      <div aria-live="polite">
        {check.isPending && <span className="sr-only">{m.checking}</span>}
        {answer && (
          <div
            className={cn(
              'flex flex-wrap items-start justify-between gap-4 rounded-lg px-5 py-4',
              answer.result.correct ? 'bg-primary-container text-on-primary-container' : 'bg-error-container text-on-error-container',
            )}
          >
            <div className="flex min-w-0 flex-col gap-1">
              <p className="font-headline text-title-md">{answer.result.correct ? m.correct : m.wrong}</p>
              <p className="flex items-center gap-2 font-body text-body-md">
                <span lang="en" className="font-label">
                  {answer.result.term}
                </span>
                <SpeakButton text={answer.result.term} />
                <span>{answer.result.meaning}</span>
              </p>
              {answer.result.example && (
                <p className="font-body text-body-md">
                  <span lang="en">{answer.result.example}</span>
                  {answer.result.exampleMeaning && <span className="block opacity-80">{answer.result.exampleMeaning}</span>}
                </p>
              )}
            </div>
            <button ref={nextRef} type="button" className={primaryButton} onClick={next}>
              <span className="font-label text-label-lg">{position + 1 < total ? m.next : m.finish}</span>
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                arrow_forward
              </span>
            </button>
          </div>
        )}
      </div>
    </section>
  )
}

function QuestionPrompt({ question, revealed }: { question: PracticeQuestion; revealed: boolean }) {
  const english = question.type !== 'TERM'
  return (
    <div className="flex flex-col items-center gap-3 rounded-lg bg-surface-container-low px-6 py-8 text-center">
      <span className="font-label text-label-sm uppercase tracking-wide text-on-surface-variant">{m.type[question.type]}</span>
      {question.type === 'LISTEN' && !revealed ? (
        <div className="flex flex-col items-center gap-3">
          <button
            type="button"
            onClick={() => speak(question.prompt)}
            className={secondaryButton}
          >
            <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
              volume_up
            </span>
            <span className="font-label text-label-lg">{m.listenAgain}</span>
          </button>
          <span className="font-body text-label-sm text-on-surface-variant">{m.hiddenWord}</span>
        </div>
      ) : (
        <p lang={english ? 'en' : undefined} className="font-headline text-headline-md text-balance text-on-surface">
          {question.prompt}
        </p>
      )}
    </div>
  )
}

function PracticeSummary({
  practice,
  answers,
  restarting,
  onRestart,
}: {
  practice: PracticeSet
  answers: Record<number, Answer>
  restarting: boolean
  onRestart: () => void
}) {
  const results = practice.questions.map((q) => answers[q.index]).filter((a): a is Answer => Boolean(a))
  const correct = results.filter((a) => a.result.correct).length
  const total = practice.questions.length
  const percent = Math.floor((correct / total) * 100)
  const mistakes = results.filter((a) => !a.result.correct)

  return (
    <section
      aria-labelledby="practice-result"
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs"
    >
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h2 id="practice-result" className="font-headline text-headline-md text-on-surface">
            {m.resultTitle}
          </h2>
          <p className="font-body text-body-lg text-on-surface">{m.score(correct, total)}</p>
          <p className="font-body text-body-md text-on-surface-variant">{m.praise(percent)}</p>
        </div>
        <span className="font-headline text-headline-lg text-primary tabular-nums">{m.percent(percent)}</span>
      </div>
      <div className="flex flex-col gap-3">
        <h3 className="font-label text-label-lg text-on-surface">{m.mistakesHeading}</h3>
        {mistakes.length === 0 ? (
          <p className="font-body text-body-md text-on-surface-variant">{m.noMistakes}</p>
        ) : (
          <ul aria-label={m.mistakesHeading} className="flex flex-col divide-y divide-outline-variant/50">
            {mistakes.map((a) => (
              <li key={a.result.index} className="flex items-center gap-3 py-2">
                <span lang="en" className="font-label text-label-lg text-on-surface">
                  {a.result.term}
                </span>
                <SpeakButton text={a.result.term} />
                <span className="font-body text-body-md text-on-surface-variant">{a.result.meaning}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="flex flex-wrap justify-end gap-3 border-t border-outline-variant/50 pt-5">
        <Link to={`/lessons/${practice.session}`} className={secondaryButton}>
          <span className="font-label text-label-lg">{m.backToLesson}</span>
        </Link>
        <button type="button" className={cn(primaryButton, 'disabled:opacity-60')} disabled={restarting} onClick={onRestart}>
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            replay
          </span>
          <span className="font-label text-label-lg">{restarting ? m.starting : m.again}</span>
        </button>
      </div>
    </section>
  )
}
