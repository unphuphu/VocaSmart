import { type FormEvent, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { SpeakButton } from '@/components/shared/SpeakButton'
import { toast } from '@/components/shared/toast'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import {
  CHOICE_TYPES,
  type PracticeCheckRequest,
  type PracticeCheckResult,
  type PracticeFinishRequest,
  type PracticeQuestion,
  type PracticeSet,
  type PracticeType,
} from '@/features/lessons/api'
import { useCheckPractice, useCreatePractice, useFinishPractice, useLesson } from '@/features/lessons/hooks'
import { lessonMessages } from '@/features/lessons/messages'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'
import { speak } from '@/lib/speech'
import { cn } from '@/lib/utils'

const m = lessonMessages.practice
type CountValue = '20' | '50' | '80'

const isChoice = (type: PracticeType) => CHOICE_TYPES.includes(type)

/** Dạng chỉ đọc bằng giọng nói: chữ ẩn tới khi trả lời. */
const SPOKEN: readonly PracticeType[] = ['LISTEN', 'DICTATION', 'PART2']

/** Câu hỏi các dạng này là tiếng Anh; còn lại là nghĩa tiếng Việt. */
const ENGLISH_PROMPT: readonly PracticeType[] = ['MEANING', 'LISTEN', 'CLOZE', 'PART5', 'PART2', 'DICTATION']

type Group = keyof typeof m.groups

function groupOf(type: PracticeType): Group {
  switch (type) {
    case 'MEANING':
    case 'LISTEN':
      return 'recognise'
    case 'TERM':
    case 'CLOZE':
      return 'apply'
    case 'PART5':
    case 'PART2':
      return 'toeic'
    default:
      return 'produce'
  }
}

/**
 * Luyện tập theo buổi `/lessons/:session/practice` (PRD 4.13, spec SPEC-lesson-practice.md): chọn số câu, làm từng
 * câu (trắc nghiệm, bài kiểu TOEIC, gõ từ, nghe chép, xếp câu; server chấm từng câu), xem đáp án ngay, cuối bộ có điểm
 * theo nhóm bài và danh sách câu sai. Luyện tập không đổi lịch ôn nên không làm mới dữ liệu buổi học.
 */
export function LessonPracticePage() {
  const params = useParams()
  const session = Number(params.session)
  const validSession = Number.isInteger(session) && session > 0
  const lesson = useLesson(session)
  const create = useCreatePractice(session)
  const [count, setCount] = useState<CountValue>('50')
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
      <ul className="grid grid-cols-3 gap-4">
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
  /** Phương án đã chọn (trắc nghiệm), `null` với dạng gõ, xếp câu hoặc khi bỏ qua. */
  choice: number | null
  /** Chữ đã gõ hoặc câu đã xếp, `null` với trắc nghiệm hoặc khi bỏ qua; gửi lại khi nộp cả bộ (Q63). */
  text: string | null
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
  const blocked = Boolean(answer) || check.isPending || stale

  const submit = useCallback(
    (reply: { choice?: number; answer?: string }) => {
      if (blocked) return
      const body: PracticeCheckRequest = { seed: practice.seed, count: practice.count, index: question.index, ...reply }
      check.mutate(body, {
        onSuccess: (result) =>
          setAnswers((prev) => ({
            ...prev,
            [question.index]: { choice: reply.choice ?? null, text: reply.answer ?? null, result },
          })),
        onError: (error) => {
          if (error instanceof ApiError && error.status === 404) setStale(true)
          else toast(errorMessage(error))
        },
      })
    },
    [blocked, check, question.index, practice.seed, practice.count],
  )

  const next = useCallback(() => {
    if (!answer) return
    if (position + 1 < total) setPosition(position + 1)
    else setFinished(true)
  }, [answer, position, total])

  // Dạng nghe: tự đọc khi hiện câu.
  useEffect(() => {
    if (!finished && SPOKEN.includes(question.type) && question.prompt) speak(question.prompt)
  }, [finished, question])

  // Trả lời xong thì đưa focus tới nút sang câu sau: Enter bấm được ngay, trình đọc màn hình đọc phản hồi.
  useEffect(() => {
    if (answer) nextRef.current?.focus()
  }, [answer])

  useEffect(() => {
    if (finished || !isChoice(question.type)) return
    const onKey = (event: KeyboardEvent) => {
      if (event.altKey || event.ctrlKey || event.metaKey) return
      if (/^[1-4]$/.test(event.key)) {
        const choice = Number(event.key) - 1
        if (choice >= question.options.length) return
        event.preventDefault()
        submit({ choice })
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [submit, finished, question])

  if (finished) {
    return <PracticeSummary practice={practice} answers={answers} restarting={restarting} onRestart={onRestart} />
  }

  const keyboardHint = isChoice(question.type)
    ? m.keyboardHint.choice
    : question.type === 'ORDER'
      ? m.keyboardHint.order
      : m.keyboardHint.typed

  return (
    <section
      aria-label={m.progress(position + 1, total)}
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs"
    >
      {position === 0 && total < practice.count && (
        <p className="font-body text-label-sm text-on-surface-variant">{m.shorterSet(total, practice.count)}</p>
      )}
      <div className="flex items-center justify-between gap-4">
        <span className="font-label text-label-lg text-on-surface tabular-nums">{m.progress(position + 1, total)}</span>
        <span className="font-body text-label-sm text-on-surface-variant">{keyboardHint}</span>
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

      {isChoice(question.type) ? (
        <ChoiceOptions question={question} answer={answer} disabled={blocked} onChoose={(choice) => submit({ choice })} />
      ) : question.type === 'ORDER' ? (
        <OrderBoard
          key={question.index}
          question={question}
          disabled={blocked}
          onSubmit={(text) => submit({ answer: text })}
        />
      ) : (
        <TypedAnswer
          key={question.index}
          question={question}
          disabled={blocked}
          onSubmit={(text) => submit({ answer: text })}
        />
      )}

      {!answer && !stale && (
        <div className="flex justify-end">
          <button type="button" className={secondaryButton} disabled={blocked} onClick={() => submit({})}>
            <span className="font-label text-label-lg">{m.skip}</span>
          </button>
        </div>
      )}

      {stale && (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-error-container px-4 py-3 text-on-error-container"
        >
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
              answer.result.correct
                ? 'bg-primary-container text-on-primary-container'
                : 'bg-error-container text-on-error-container',
            )}
          >
            <Feedback result={answer.result} />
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
  const spoken = SPOKEN.includes(question.type)
  return (
    <div className="flex flex-col items-center gap-3 rounded-lg bg-surface-container-low px-6 py-8 text-center">
      <span className="font-label text-label-sm uppercase tracking-wide text-on-surface-variant">
        {m.type[question.type]}
      </span>
      {spoken && !revealed ? (
        <div className="flex flex-col items-center gap-3">
          <button type="button" onClick={() => question.prompt && speak(question.prompt)} className={secondaryButton}>
            <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
              volume_up
            </span>
            <span className="font-label text-label-lg">{m.listenAgain}</span>
          </button>
          <span className="font-body text-label-sm text-on-surface-variant">
            {question.type === 'PART2' ? m.hiddenQuestion : m.hiddenWord}
          </span>
        </div>
      ) : (
        question.prompt && (
          <p
            lang={ENGLISH_PROMPT.includes(question.type) ? 'en' : undefined}
            className="font-headline text-headline-md text-balance text-on-surface"
          >
            {question.prompt}
          </p>
        )
      )}
    </div>
  )
}

function ChoiceOptions({
  question,
  answer,
  disabled,
  onChoose,
}: {
  question: PracticeQuestion
  answer: Answer | undefined
  disabled: boolean
  onChoose: (choice: number) => void
}) {
  const englishOptions = question.type !== 'MEANING' && question.type !== 'LISTEN'
  return (
    <div role="group" aria-label={m.optionsLabel} className="grid grid-cols-2 gap-3">
      {question.options.map((option, i) => {
        const isAnswer = answer?.result.answer === i
        const isWrongChoice = answer && answer.choice === i && !answer.result.correct
        return (
          <button
            key={`${question.index}-${i}`}
            type="button"
            onClick={() => onChoose(i)}
            disabled={disabled}
            aria-keyshortcuts={String(i + 1)}
            lang={englishOptions ? 'en' : undefined}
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
  )
}

function TypedAnswer({
  question,
  disabled,
  onSubmit,
}: {
  question: PracticeQuestion
  disabled: boolean
  onSubmit: (text: string) => void
}) {
  const [text, setText] = useState('')
  const inputRef = useRef<HTMLInputElement>(null)
  const id = `practice-typed-${question.index}`

  useEffect(() => {
    inputRef.current?.focus()
  }, [])

  const handle = (event: FormEvent) => {
    event.preventDefault()
    if (text.trim()) onSubmit(text)
  }

  return (
    <form onSubmit={handle} className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {m.typeLabel}
      </label>
      <div className="flex gap-3">
        <input
          ref={inputRef}
          id={id}
          type="text"
          lang="en"
          autoComplete="off"
          autoCapitalize="off"
          spellCheck={false}
          maxLength={120}
          value={text}
          disabled={disabled}
          placeholder={m.typePlaceholder}
          aria-describedby={question.hint ? `${id}-hint` : undefined}
          onChange={(event) => setText(event.target.value)}
          className="w-full rounded-md border border-outline-variant bg-surface-container-lowest px-4 py-2.5 font-body text-body-lg text-on-surface outline-none transition-colors duration-state-change placeholder:text-on-surface-variant/70 focus:border-primary focus:ring-1 focus:ring-primary disabled:opacity-60"
        />
        <button type="submit" className={cn(primaryButton, 'disabled:opacity-60')} disabled={disabled || !text.trim()}>
          <span className="font-label text-label-lg">{m.submit}</span>
        </button>
      </div>
      {question.hint && (
        <p id={`${id}-hint`} className="font-mono text-mono-md tracking-widest text-on-surface-variant">
          {m.hintLabel(question.hint)}
        </p>
      )}
    </form>
  )
}

function OrderBoard({
  question,
  disabled,
  onSubmit,
}: {
  question: PracticeQuestion
  disabled: boolean
  onSubmit: (text: string) => void
}) {
  /** Chỉ số các mảnh đã chọn, theo thứ tự xếp. */
  const [picked, setPicked] = useState<number[]>([])
  const complete = picked.length === question.tokens.length
  const builtId = `order-built-${question.index}`

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col gap-2">
        <span id={builtId} className="font-label text-label-sm text-on-surface-variant">
          {m.orderBuilt}
        </span>
        <ul
          aria-labelledby={builtId}
          className="flex min-h-14 flex-wrap items-center gap-2 rounded-lg border border-dashed border-outline-variant px-3 py-2"
        >
          {picked.length === 0 && <li className="font-body text-body-md text-on-surface-variant">{m.orderBuiltEmpty}</li>}
          {picked.map((tokenIndex, i) => (
            <li key={`${tokenIndex}-${i}`}>
              <button
                type="button"
                lang="en"
                disabled={disabled}
                aria-label={m.orderRemove(question.tokens[tokenIndex]!)}
                onClick={() => setPicked((prev) => prev.filter((_, j) => j !== i))}
                className="rounded-md bg-primary-container px-3 py-1.5 font-body text-body-lg text-on-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
              >
                {question.tokens[tokenIndex]}
              </button>
            </li>
          ))}
        </ul>
      </div>
      <div role="group" aria-label={m.orderTokens} className="flex flex-wrap gap-2">
        {question.tokens.map((token, i) => {
          const used = picked.includes(i)
          return (
            <button
              key={`${token}-${i}`}
              type="button"
              lang="en"
              disabled={disabled || used}
              onClick={() => setPicked((prev) => [...prev, i])}
              className={cn(
                'rounded-md border border-outline-variant/70 bg-surface-container-low px-3 py-1.5 font-body text-body-lg text-on-surface transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary enabled:hover:border-primary/50',
                used && 'opacity-40',
              )}
            >
              {token}
            </button>
          )
        })}
      </div>
      <div className="flex justify-end gap-3">
        <button
          type="button"
          className={secondaryButton}
          disabled={disabled || picked.length === 0}
          onClick={() => setPicked([])}
        >
          <span className="font-label text-label-lg">{m.orderClear}</span>
        </button>
        <button
          type="button"
          className={cn(primaryButton, 'disabled:opacity-60')}
          disabled={disabled || !complete}
          onClick={() => onSubmit(picked.map((i) => question.tokens[i]).join(' '))}
        >
          <span className="font-label text-label-lg">{m.submit}</span>
        </button>
      </div>
    </div>
  )
}

function Feedback({ result }: { result: PracticeCheckResult }) {
  return (
    <div className="flex min-w-0 flex-col gap-1">
      <p className="font-headline text-title-md">{result.correct ? m.correct : m.wrong}</p>
      {result.term !== null ? (
        <>
          <p className="flex items-center gap-2 font-body text-body-md">
            <span lang="en" className="font-label">
              {result.term}
            </span>
            <SpeakButton text={result.term} />
            <span>{result.meaning}</span>
          </p>
          {result.example && (
            <p className="font-body text-body-md">
              <span lang="en">{result.example}</span>
              {result.exampleMeaning && <span className="block opacity-80">{result.exampleMeaning}</span>}
            </p>
          )}
        </>
      ) : (
        <>
          <p className="font-body text-body-md">{m.correctAnswer(result.answerText)}</p>
          {result.meaning && <p className="font-body text-body-md opacity-80">{result.meaning}</p>}
          {result.explanation && <p className="font-body text-body-md">{result.explanation}</p>}
        </>
      )}
    </div>
  )
}

/** Dòng trạng thái lưu kết quả (Q63): đang lưu, lỗi kèm nút lưu lại, buổi vừa chuyển sang Đã học hoặc gợi ý ngưỡng. */
function PracticeSaveStatus({
  session,
  finish,
  onRetry,
}: {
  session: number
  finish: ReturnType<typeof useFinishPractice>
  onRetry: () => void
}) {
  if (finish.isError) {
    return (
      <p role="alert" className="flex flex-wrap items-center gap-2 font-body text-body-md text-error">
        {m.saveFailed}
        <button
          type="button"
          onClick={onRetry}
          className="rounded-md font-label text-label-lg text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          {m.saveRetry}
        </button>
      </p>
    )
  }
  const result = finish.data
  const text = !result
    ? m.saving
    : result.statusChanged
      ? m.markedDone(session)
      : result.status === 'DONE'
        ? m.alreadyDone(session)
        : m.passHint
  return (
    <p
      role="status"
      className={cn(
        'flex items-center gap-1.5 font-body text-body-md',
        result?.statusChanged ? 'text-primary' : 'text-on-surface-variant',
      )}
    >
      {result?.statusChanged && (
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          task_alt
        </span>
      )}
      {text}
    </p>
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
  const total = practice.questions.length
  const answered = practice.questions.flatMap((question) => {
    const answer = answers[question.index]
    return answer ? [{ question, answer }] : []
  })
  const correct = answered.filter((x) => x.answer.result.correct).length
  const percent = Math.floor((correct / total) * 100)
  const mistakes = answered.filter((x) => !x.answer.result.correct)
  const finish = useFinishPractice(practice.session)
  const { mutate: submitFinish } = finish
  const finishBody = useMemo<PracticeFinishRequest>(
    () => ({
      seed: practice.seed,
      count: practice.count,
      answers: practice.questions.flatMap((question) => {
        const answer = answers[question.index]
        if (!answer) return []
        return [
          {
            index: question.index,
            ...(answer.choice !== null ? { choice: answer.choice } : {}),
            ...(answer.text !== null ? { answer: answer.text } : {}),
          },
        ]
      }),
    }),
    [practice, answers],
  )
  const save = useCallback(() => submitFinish(finishBody), [submitFinish, finishBody])
  // Nộp một lần khi tới màn kết quả (StrictMode gọi effect hai lần nên giữ cờ).
  const sent = useRef(false)
  useEffect(() => {
    if (sent.current) return
    sent.current = true
    save()
  }, [save])
  const groups = (Object.keys(m.groups) as Group[])
    .map((group) => {
      const inGroup = answered.filter((x) => groupOf(x.question.type) === group)
      return { group, total: inGroup.length, correct: inGroup.filter((x) => x.answer.result.correct).length }
    })
    .filter((g) => g.total > 0)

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
          <PracticeSaveStatus session={practice.session} finish={finish} onRetry={save} />
        </div>
        <span className="font-headline text-headline-lg text-primary tabular-nums">{m.percent(percent)}</span>
      </div>
      <div className="flex flex-col gap-3">
        <h3 className="font-label text-label-lg text-on-surface">{m.groupsHeading}</h3>
        <ul aria-label={m.groupsHeading} className="grid grid-cols-4 gap-3">
          {groups.map((g) => (
            <li key={g.group} className="flex flex-col gap-1 rounded-lg bg-surface-container-low p-4">
              <span className="font-body text-label-sm text-on-surface-variant">{m.groups[g.group]}</span>
              <span className="font-headline text-title-md text-on-surface tabular-nums">
                {m.groupScore(g.correct, g.total)}
              </span>
            </li>
          ))}
        </ul>
      </div>
      <div className="flex flex-col gap-3">
        <h3 className="font-label text-label-lg text-on-surface">{m.mistakesHeading}</h3>
        {mistakes.length === 0 ? (
          <p className="font-body text-body-md text-on-surface-variant">{m.noMistakes}</p>
        ) : (
          <ul aria-label={m.mistakesHeading} className="flex flex-col divide-y divide-outline-variant/50">
            {mistakes.map(({ question, answer }) => (
              <li key={question.index} className="flex items-center gap-3 py-2">
                {answer.result.term !== null ? (
                  <>
                    <span lang="en" className="font-label text-label-lg text-on-surface">
                      {answer.result.term}
                    </span>
                    <SpeakButton text={answer.result.term} />
                    <span className="font-body text-body-md text-on-surface-variant">{answer.result.meaning}</span>
                  </>
                ) : question.type === 'ORDER' ? (
                  <>
                    <span lang="en" className="font-body text-body-md text-on-surface">
                      {answer.result.answerText}
                    </span>
                    <span className="font-body text-body-md text-on-surface-variant">{answer.result.meaning}</span>
                  </>
                ) : (
                  <>
                    <span lang="en" className="font-body text-body-md text-on-surface">
                      {question.prompt}
                    </span>
                    <span className="font-body text-body-md text-on-surface-variant">
                      {m.correctAnswer(answer.result.answerText)}
                    </span>
                  </>
                )}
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
