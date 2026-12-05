import { useEffect, useReducer, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { QuickAddWordButton } from '@/app/layout/QuickAddWordDialog'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { fetchSession, type FlashcardRating, type ReviewMode, type ReviewSessionView } from '@/features/review/api'
import { FlashCard } from '@/features/review/components/FlashCard'
import { ProgressHeader } from '@/features/review/components/ProgressHeader'
import { ScopeSelect } from '@/features/review/components/ScopeSelect'
import { SessionStatsPanel, UpNextQueue } from '@/features/review/components/SessionSidebar'
import { CategoryPicker, StartPanel } from '@/features/review/components/StartPanels'
import { TypingCard } from '@/features/review/components/TypingCard'
import { useActiveSession, useCreateSession, useScopes, useSubmitAnswer } from '@/features/review/hooks'
import { reviewMessages as m } from '@/features/review/messages'
import { initReviewState, reviewReducer } from '@/features/review/reducer'
import { modeParam, optionKey, parseMode, selectedOption } from '@/features/review/scopeOptions'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const MODES: ReviewMode[] = ['FLASHCARD', 'DAILY', 'WEEKLY', 'RANDOM', 'CATEGORY']

/**
 * Màn Kiểm tra `/review?mode=` (kiến trúc 9.2). Đọc phiên đang làm một lần khi mở trang: có phiên dở cùng chế độ (hoặc
 * URL không nêu chế độ) thì tiếp tục đúng câu đang làm.
 */
export function ReviewPage() {
  const [params] = useSearchParams()
  const urlMode = parseMode(params.get('mode'))
  const active = useActiveSession()

  return (
    // Topbar có nút *Thêm từ mới* như review-daily.html và review-flashcard.html.
    <Page title={m.title} subtitle={m.subtitle} actions={<QuickAddWordButton />}>
      {active.isPending ? (
        <ReviewLoading />
      ) : active.isError ? (
        <ErrorState error={active.error} onRetry={() => void active.refetch()} />
      ) : (
        <ReviewWorkspace
          initialMode={urlMode ?? active.data?.mode ?? 'DAILY'}
          resume={active.data && (urlMode === null || urlMode === active.data.mode) ? active.data : null}
        />
      )}
    </Page>
  )
}

function ReviewLoading() {
  return (
    <div aria-busy="true" className="flex flex-col gap-6">
      <span className="sr-only">{m.loading}</span>
      <Skeleton className="h-9 w-2/3" />
      <div className="grid grid-cols-12 gap-6">
        <Skeleton className="col-span-8 h-80" />
        <Skeleton className="col-span-4 h-80" />
      </div>
    </div>
  )
}

function ReviewWorkspace({ initialMode, resume }: { initialMode: ReviewMode; resume: ReviewSessionView | null }) {
  const navigate = useNavigate()
  const [, setParams] = useSearchParams()
  const [mode, setMode] = useState<ReviewMode>(resume?.mode ?? initialMode)
  const [scopeKey, setScopeKey] = useState<string | null>(resume ? optionKey(resume) : null)
  const [state, dispatch] = useReducer(reviewReducer, resume, initReviewState)
  const scopes = useScopes(mode)
  const create = useCreateSession()
  const sessionId = state.phase === 'answering' || state.phase === 'feedback' ? state.session.id : null
  const answer = useSubmitAnswer(sessionId ?? '')
  const [answerError, setAnswerError] = useState<string | null>(null)

  const options = scopes.data ?? []
  const selected = selectedOption(options, scopeKey)

  useEffect(() => {
    if (state.phase === 'finished') {
      void navigate(`/review/sessions/${state.sessionId}/summary`)
    }
  }, [state, navigate])

  const inFeedback = state.phase === 'feedback'
  useEffect(() => {
    if (!inFeedback) return
    const timer = window.setInterval(() => dispatch({ type: 'tick' }), 1000)
    return () => window.clearInterval(timer)
  }, [inFeedback])

  function changeMode(next: ReviewMode) {
    setMode(next)
    setScopeKey(null)
    setParams({ mode: modeParam(next) }, { replace: true })
    create.reset()
    dispatch({ type: 'choose' })
  }

  function changeScope(key: string) {
    setScopeKey(key)
    create.reset()
    dispatch({ type: 'choose' })
  }

  function start() {
    if (!selected) return
    create.mutate(
      { mode, scope: selected.scope, categoryId: selected.categoryId },
      { onSuccess: (session) => dispatch({ type: 'loaded', session }) },
    )
  }

  function send(body: { answerText: string } | { flashcardRating: FlashcardRating }) {
    if (state.phase !== 'answering' || !state.session.current) return
    setAnswerError(null)
    answer.mutate(
      { itemId: state.session.current.itemId, ...body },
      {
        onSuccess: (result) => dispatch({ type: 'answered', result }),
        onError: async (error) => {
          // Câu này đã được trả lời ở tab khác: tải lại phiên để về đúng câu đang làm.
          if (error instanceof ApiError && error.code === 'ITEM_ALREADY_ANSWERED' && sessionId) {
            dispatch({ type: 'loaded', session: await fetchSession(sessionId) })
          } else {
            setAnswerError(errorMessage(error))
          }
        },
      },
    )
  }

  const session = state.phase === 'answering' || state.phase === 'feedback' ? state.session : null
  const stats = state.phase === 'feedback' ? state.result.session.stats : session?.stats

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <ChipGroup
          label={m.modeLabel}
          options={MODES.map((value) => ({ value, label: m.modes[value] }))}
          value={mode}
          onChange={changeMode}
        />
        {mode !== 'CATEGORY' && selected && (
          <ScopeSelect mode={mode} options={options} value={optionKey(selected)} onChange={changeScope} />
        )}
      </div>

      <div className="grid grid-cols-12 items-start gap-6">
        <section
          aria-labelledby="stage-heading"
          className="col-span-8 flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
        >
          <ProgressHeader
            title={m.stageTitles[mode]}
            progress={session ? { position: session.position, total: session.total, answered: session.answered } : null}
          />
          {state.phase === 'empty' ? (
            <EmptyState
              icon="inbox"
              title={m.empty.title}
              description={m.empty.description}
              action={
                <div className="flex flex-wrap justify-center gap-3">
                  <Link
                    to="/words/new"
                    className="inline-flex items-center rounded-full bg-primary px-5 py-2 font-label text-label-lg text-on-primary hover:bg-primary-container"
                  >
                    {m.empty.addWord}
                  </Link>
                  <button
                    type="button"
                    onClick={() => dispatch({ type: 'choose' })}
                    className="inline-flex items-center rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2 font-label text-label-lg text-primary hover:bg-surface-container-low"
                  >
                    {m.empty.otherScope}
                  </button>
                </div>
              }
            />
          ) : session?.current ? (
            mode === 'FLASHCARD' ? (
              <FlashCard
                key={session.current.itemId}
                item={session.current}
                flipped={state.phase === 'answering' && state.flipped}
                onFlip={() => dispatch({ type: 'flip' })}
                pending={answer.isPending}
                error={answerError}
                onRate={(flashcardRating) => send({ flashcardRating })}
              />
            ) : (
              <TypingCard
                key={session.current.itemId}
                item={session.current}
                hintShown={state.phase === 'answering' && state.hintShown}
                onToggleHint={() => dispatch({ type: 'toggleHint' })}
                feedback={state.phase === 'feedback' ? { result: state.result, secondsLeft: state.secondsLeft } : null}
                pending={answer.isPending}
                error={answerError}
                onSubmit={(answerText) => send({ answerText })}
                onNext={() => dispatch({ type: 'next' })}
              />
            )
          ) : scopes.isPending ? (
            <div aria-busy="true">
              <span className="sr-only">{m.scope.loading}</span>
              <Skeleton className="h-40 w-full" />
            </div>
          ) : scopes.isError ? (
            <ErrorState error={scopes.error} onRetry={() => void scopes.refetch()} />
          ) : (
            <>
              {mode === 'CATEGORY' ? (
                <CategoryPicker
                  options={options}
                  value={selected ? optionKey(selected) : ''}
                  onChange={changeScope}
                  pending={create.isPending}
                  onStart={start}
                />
              ) : (
                <StartPanel mode={mode} option={selected} pending={create.isPending} onStart={start} />
              )}
              {create.isError && <ErrorState error={create.error} />}
            </>
          )}
        </section>

        <aside aria-label={m.stats.heading} className="col-span-4 flex flex-col gap-6">
          <SessionStatsPanel stats={stats ?? { answered: 0, correct: 0, percentCorrect: 0, mastered: 0, needsReview: 0, notRemembered: 0 }} />
          {session && (
            <UpNextQueue upcoming={session.upcoming} remaining={Math.max(session.total - session.position, 0)} />
          )}
        </aside>
      </div>
    </div>
  )
}
