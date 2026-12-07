import { useState, type MouseEvent } from 'react'

import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { toast } from '@/components/shared/toast'
import type { ShadowingLesson, ShadowingLessonSummary } from '@/features/shadowing/api'
import { OtherLessons } from '@/features/shadowing/components/OtherLessons'
import { ScoreCard, type PracticedSentence } from '@/features/shadowing/components/ScoreCard'
import { useSubmitShadowingAttempt } from '@/features/shadowing/hooks'
import { formatDuration, shadowingMessages as m } from '@/features/shadowing/messages'
import { SPEEDS, type Speed } from '@/features/shadowing/params'
import { markPrivacyNoticeSeen, privacyNoticeSeen } from '@/features/shadowing/privacy'
import { scoreSentence } from '@/features/shadowing/scoring'
import { useLessonPlayer } from '@/features/shadowing/useLessonPlayer'
import { useRecorder } from '@/features/shadowing/useRecorder'
import { cn } from '@/lib/utils'

interface LessonPracticeProps {
  lesson: ShadowingLesson
  /** Các bài cùng chủ đề cho khung *Bài luyện khác*. */
  topicLessons: ShadowingLessonSummary[]
  speed: Speed
  onSpeedChange: (speed: Speed) => void
}

const focusRing = 'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'

/**
 * Bố cục 8/4 của shadowing.html: trình phát + bản chép lời bên trái, *Đánh giá phát âm* + *Bài luyện khác* bên
 * phải. Dựng lại theo `key` khi đổi bài nên điểm các câu chưa nộp chỉ thuộc bài đang mở.
 */
export function LessonPractice({ lesson, topicLessons, speed, onSpeedChange }: LessonPracticeProps) {
  const { sentences } = lesson
  const player = useLessonPlayer(sentences, speed)
  const recorder = useRecorder()
  const submit = useSubmitShadowingAttempt(lesson.id)
  const [showMeaning, setShowMeaning] = useState(true)
  const [scores, setScores] = useState<Record<number, PracticedSentence>>({})
  const [privacyOpen, setPrivacyOpen] = useState(false)
  const [announcement, setAnnouncement] = useState('')

  const active = sentences[player.activeIndex]!
  const practicedCount = Object.keys(scores).length

  const selectSentence = (index: number) => {
    recorder.cancel()
    player.select(index)
    void player.play(index, false)
  }

  // Đang ghi âm mà bấm phát thì hủy lượt ghi để micro không thu lại giọng mẫu.
  const togglePlayback = () => {
    recorder.cancel()
    player.toggle()
  }

  const startRecording = async () => {
    player.stop()
    const sentence = active
    setAnnouncement(m.recordingStatus(sentence.position))
    const outcome = await recorder.record()
    if (!outcome) {
      setAnnouncement('')
      return
    }
    const score = scoreSentence({
      reference: sentence.textEn,
      referenceMs: sentence.durationMs,
      transcript: outcome.transcript,
      spokenMs: outcome.spokenMs,
    })
    setScores((current) => ({ ...current, [sentence.position]: { ...score, transcript: outcome.transcript } }))
    setAnnouncement(
      m.score.announce(sentence.position, score.pronunciationScore, score.speedScore, score.totalScore),
    )
  }

  // Nút ghi âm cũng là nút mở thông báo quyền riêng tư (Radix trả focus về đây khi đóng). Đã xem thông báo hoặc đang
  // ghi âm thì chặn việc mở hộp thoại và xử lý luôn.
  const onRecordClick = (event: MouseEvent<HTMLButtonElement>) => {
    if (recorder.recording) {
      event.preventDefault()
      recorder.stop()
      return
    }
    if (privacyNoticeSeen()) {
      event.preventDefault()
      void startRecording()
    }
  }

  const confirmPrivacy = () => {
    markPrivacyNoticeSeen()
    setPrivacyOpen(false)
    void startRecording()
  }

  const complete = () => {
    const body = {
      sentences: Object.entries(scores).map(([position, score]) => ({
        position: Number(position),
        pronunciationScore: score.pronunciationScore,
        speedScore: score.speedScore,
        totalScore: score.totalScore,
      })),
    }
    submit.mutate(body, {
      onSuccess: () => {
        setScores({})
        toast(m.score.saved)
      },
    })
  }

  const elapsed = formatDuration(player.elapsedMs)
  const total = formatDuration(player.totalMs)
  const recordDisabled = !recorder.supported

  return (
    <div className="grid grid-cols-12 items-start gap-6">
      <section aria-labelledby="lesson-heading" className="col-span-8 flex flex-col gap-6">
        <article className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
          <header className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex flex-col">
              <h2 id="lesson-heading" lang="en" className="font-headline text-title-lg text-on-surface">
                {lesson.title}
              </h2>
              <span className="font-label text-label-sm text-on-surface-variant">
                {[m.accent(lesson.accent), m.speedName(speed), m.sentenceCount(sentences.length)].join(' • ')}
              </span>
            </div>
            <div
              role="group"
              aria-label={m.speedGroup}
              className="inline-flex items-center gap-1 rounded-full border border-outline-variant/70 bg-surface-container-low p-1"
            >
              {SPEEDS.map((option) => {
                const selected = option === speed
                return (
                  <button
                    key={option}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => onSpeedChange(option)}
                    className={cn(
                      'rounded-full px-3 py-1 font-mono text-mono-md transition-colors duration-state-change',
                      focusRing,
                      selected
                        ? 'bg-secondary-container text-on-secondary-container'
                        : 'text-on-surface-variant hover:text-on-surface',
                    )}
                  >
                    {m.speed(option)}
                  </button>
                )
              })}
            </div>
          </header>

          <div className="flex flex-col gap-3 rounded-lg border border-outline-variant/60 bg-surface-container-low p-4">
            <div className="flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={togglePlayback}
                  aria-label={player.playing ? m.pause : m.play}
                  className={cn(
                    'inline-flex size-11 items-center justify-center rounded-full bg-primary text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container',
                    focusRing,
                  )}
                >
                  <span className="material-symbols-outlined icon-filled text-[22px]" aria-hidden="true">
                    {player.playing ? 'pause' : 'play_arrow'}
                  </span>
                </button>
                <span
                  className="font-mono text-mono-md text-on-surface tabular-nums"
                  aria-label={m.timeLabel(elapsed, total)}
                  role="timer"
                >
                  {m.time(elapsed, total)}
                </span>
              </div>
              <ConfirmDialog
                open={privacyOpen}
                onOpenChange={setPrivacyOpen}
                title={m.privacy.title}
                description={m.privacy.description}
                confirmLabel={m.privacy.confirm}
                onConfirm={confirmPrivacy}
                trigger={
                  <button
                    type="button"
                    onClick={onRecordClick}
                    disabled={recordDisabled}
                    aria-label={recorder.recording ? m.stopRecordingFor(active.position) : m.recordFor(active.position)}
                    aria-describedby={recordDisabled ? 'recording-unsupported' : undefined}
                    className={cn(
                      'inline-flex items-center gap-2 rounded-full border px-4 py-2 transition-colors duration-state-change disabled:cursor-not-allowed disabled:opacity-60',
                      focusRing,
                      recorder.recording
                        ? 'border-error bg-error-container text-on-error-container'
                        : 'border-outline-variant bg-surface-container-lowest text-on-surface hover:bg-secondary-container',
                    )}
                  >
                    <span
                      className={cn('material-symbols-outlined text-[18px]', !recorder.recording && 'text-primary')}
                      aria-hidden="true"
                    >
                      {recorder.recording ? 'stop_circle' : 'mic'}
                    </span>
                    <span className="font-label text-label-lg">{recorder.recording ? m.stopRecording : m.record}</span>
                  </button>
                }
              />
            </div>
            <div className="h-2 w-full overflow-hidden rounded-full bg-surface-container" aria-hidden="true">
              <div
                className="h-full rounded-full bg-primary transition-[width] duration-state-change"
                style={{ width: `${Math.round(player.progress * 100)}%` }}
              />
            </div>
            {recorder.recording && (
              <p className="inline-flex items-center gap-2 font-label text-label-lg text-error">
                <span className="size-2.5 animate-pulse rounded-full bg-error" aria-hidden="true" />
                {m.recording}
              </p>
            )}
            {recordDisabled && (
              <p id="recording-unsupported" className="font-body text-body-md text-on-surface-variant">
                {m.unsupported}
              </p>
            )}
            {recorder.error && recorder.error !== 'aborted' && (
              <p role="alert" className="font-body text-body-md text-error">
                {m.recognitionError[recorder.error]}
              </p>
            )}
            {player.failed ? (
              <p role="alert" className="font-body text-body-md text-error">
                {m.playbackFailed}
              </p>
            ) : (
              player.usedFallback && (
                <p role="status" className="font-body text-body-md text-on-surface-variant">
                  {m.fallbackVoice}
                </p>
              )
            )}
          </div>

          <div className="flex flex-col gap-3">
            <div className="flex items-center justify-between gap-2">
              <h3 className="font-label text-label-lg text-on-surface">{m.transcript}</h3>
              <button
                type="button"
                onClick={() => setShowMeaning((value) => !value)}
                className={cn('rounded-sm font-label text-label-sm text-primary hover:underline', focusRing)}
              >
                {showMeaning ? m.hideMeaning : m.showMeaning}
              </button>
            </div>
            <ol className="flex flex-col gap-2.5">
              {sentences.map((sentence, index) => {
                const isActive = index === player.activeIndex
                const isPlaying = isActive && player.playing
                const score = scores[sentence.position]
                return (
                  <li key={sentence.position}>
                    <button
                      type="button"
                      onClick={() => selectSentence(index)}
                      aria-current={isActive ? 'true' : undefined}
                      className={cn(
                        'flex w-full flex-col gap-1 rounded-md border p-4 text-left transition-colors duration-state-change',
                        focusRing,
                        isActive
                          ? 'border-primary bg-secondary-container/50'
                          : 'border-outline-variant/50 bg-surface-container-low hover:bg-surface-container',
                      )}
                    >
                      <span className="flex items-center justify-between gap-2">
                        <span className="inline-flex items-center gap-1.5 font-mono text-mono-md text-on-surface-variant">
                          {isActive && (
                            <span className="material-symbols-outlined text-[16px] text-primary" aria-hidden="true">
                              {isPlaying ? 'graphic_eq' : 'arrow_right'}
                            </span>
                          )}
                          {m.sentenceNumber(sentence.position)}
                          {isActive && <span className="font-label text-label-sm">• {isPlaying ? m.nowPlaying : m.selected}</span>}
                        </span>
                        {score && (
                          <span className="inline-flex items-center gap-1 rounded-full bg-surface-container-lowest px-2 py-0.5 font-label text-label-sm text-on-surface tabular-nums">
                            <span className="material-symbols-outlined text-[14px] text-success" aria-hidden="true">
                              check_circle
                            </span>
                            {m.sentenceScore(score.totalScore)}
                          </span>
                        )}
                      </span>
                      <span lang="en" className="font-body text-body-md text-on-surface">
                        {m.quoted(sentence.textEn)}
                      </span>
                      {showMeaning && (
                        <span className="font-body text-label-sm text-on-surface-variant">{sentence.textVi}</span>
                      )}
                    </button>
                  </li>
                )
              })}
            </ol>
          </div>
        </article>
      </section>

      <aside aria-labelledby="score-heading" className="col-span-4 flex flex-col gap-6">
        <ScoreCard
          position={active.position}
          score={scores[active.position]}
          practicedCount={practicedCount}
          sentenceCount={sentences.length}
          lastAttempt={lesson.lastAttempt}
          submitting={submit.isPending}
          submitError={submit.error}
          onSubmit={complete}
        />
        <OtherLessons lessons={topicLessons} currentId={lesson.id} speed={speed} />
      </aside>

      <p role="status" aria-live="polite" className="sr-only">
        {announcement}
      </p>
    </div>
  )
}
