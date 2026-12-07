import { useEffect, useRef, useState } from 'react'

import { Page } from '@/app/layout/Page'
import { QuickAddWordDialog } from '@/app/layout/QuickAddWordDialog'
import { Skeleton } from '@/components/shared/Skeleton'
import {
  TRANSLATE_MAX_LENGTH,
  type TranslationDirection,
  type TranslationHighlight,
  type TranslationResponse,
} from '@/features/translation/api'
import { useTranslate } from '@/features/translation/hooks'
import { isRetryable, translateErrorMessage, translationMessages as m } from '@/features/translation/messages'
import { speakText, speechSupported } from '@/lib/speech'

const COPIED_MS = 1500

const cardClass =
  'flex h-full flex-col justify-between gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-sm'

/**
 * Chuyển từ `.stitch/designs/translation.html` (PRD 4.7, kiến trúc mục 8.5): hai khung, đảo chiều, đếm ký tự,
 * nghe phát âm tiếng Anh, sao chép, từ vựng nổi bật lưu qua `QuickAddWordDialog`. Văn bản chỉ hiển thị dạng thuần.
 */
export function TranslatePage() {
  const [direction, setDirection] = useState<TranslationDirection>('EN_VI')
  const [text, setText] = useState('')
  // Kết quả đang hiển thị thuộc về chiều dịch lúc bấm, không đổi theo nút đảo chiều sau đó.
  const [shown, setShown] = useState<{ data: TranslationResponse; direction: TranslationDirection } | null>(null)
  const [saving, setSaving] = useState<TranslationHighlight | null>(null)
  const mutation = useTranslate()
  const result = shown?.data ?? null

  const trimmed = text.trim()
  const canTranslate = trimmed.length > 0 && !mutation.isPending

  const changeText = (value: string) => setText(value.slice(0, TRANSLATE_MAX_LENGTH))

  const submit = () => {
    if (!canTranslate) return
    const sent = direction
    mutation.mutate(
      { text: trimmed, direction: sent },
      {
        onSuccess: (data) => setShown({ data, direction: sent }),
      },
    )
  }

  const clear = () => {
    setText('')
    setShown(null)
    mutation.reset()
  }

  /** Đảo chiều: bản dịch (nếu có) thành văn bản gốc mới; kết quả cũ không còn khớp nên bị xóa. */
  const swap = () => {
    setDirection((current) => (current === 'EN_VI' ? 'VI_EN' : 'EN_VI'))
    if (result) setText(result.translation.slice(0, TRANSLATE_MAX_LENGTH))
    setShown(null)
    mutation.reset()
  }

  const englishText = direction === 'EN_VI' ? text : (result?.translation ?? '')

  return (
    <Page title={m.title} subtitle={m.subtitle}>
      <div className="flex flex-col gap-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div
            role="group"
            aria-label={m.directionGroup}
            className="inline-flex items-center gap-3 rounded-full border border-outline-variant/70 bg-surface-container-lowest px-4 py-1.5 shadow-sm"
          >
            <span className="font-label text-label-lg text-primary">{m.sourceLanguage(direction)}</span>
            <button
              type="button"
              onClick={swap}
              aria-label={m.swap}
              className="inline-flex size-8 items-center justify-center rounded-full bg-surface-container-low text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
            >
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                swap_horiz
              </span>
            </button>
            <span className="font-label text-label-lg text-on-surface">{m.targetLanguage(direction)}</span>
          </div>
          {result && (
            <p className="font-body text-body-md text-on-surface-variant" data-testid="remaining">
              {m.remaining(result.remainingToday)}
            </p>
          )}
        </div>

        <div className="grid grid-cols-2 items-stretch gap-6">
          <SourceCard
            direction={direction}
            text={text}
            onChange={changeText}
            onClear={clear}
            onSubmit={submit}
            canTranslate={canTranslate}
            pending={mutation.isPending}
            speakable={direction === 'EN_VI'}
          />
          <ResultCard
            direction={shown?.direction ?? direction}
            result={result}
            pending={mutation.isPending}
            error={mutation.isError ? mutation.error : null}
            onRetry={submit}
            englishSpeakable={direction === 'VI_EN' && englishText !== ''}
            englishText={englishText}
            onSave={setSaving}
          />
        </div>
      </div>
      <QuickAddWordDialog
        open={saving !== null}
        onOpenChange={(open) => {
          if (!open) setSaving(null)
        }}
        initial={saving ? { term: saving.term, meaning: saving.meaning, partOfSpeech: saving.partOfSpeech ?? null } : undefined}
      />
    </Page>
  )
}

/** Nghe phát âm tiếng Anh bằng giọng trình duyệt; bấm lần nữa để dừng. */
function ListenButton({ text }: { text: string }) {
  const [speaking, setSpeaking] = useState(false)
  const controller = useRef<AbortController | null>(null)
  const supported = speechSupported()

  useEffect(() => () => controller.current?.abort(), [])

  const toggle = () => {
    if (speaking) {
      controller.current?.abort()
      return
    }
    const next = new AbortController()
    controller.current = next
    setSpeaking(true)
    speakText(text, { rate: 1, signal: next.signal })
      // Bị hủy hoặc giọng đọc lỗi thì chỉ dừng nghe; bản dịch vẫn dùng được.
      .catch(() => undefined)
      .finally(() => {
        if (controller.current === next) setSpeaking(false)
      })
  }

  return (
    <button
      type="button"
      onClick={toggle}
      disabled={!supported || text.trim() === ''}
      aria-pressed={speaking}
      aria-label={speaking ? m.stopListening : m.listen}
      title={supported ? undefined : m.listenUnsupported}
      className="inline-flex size-9 items-center justify-center rounded-full border border-outline-variant/70 bg-surface-container-low text-on-surface-variant transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-50"
    >
      <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
        {speaking ? 'stop' : 'volume_up'}
      </span>
    </button>
  )
}

interface SourceCardProps {
  direction: TranslationDirection
  text: string
  onChange: (value: string) => void
  onClear: () => void
  onSubmit: () => void
  canTranslate: boolean
  pending: boolean
  speakable: boolean
}

function SourceCard({ direction, text, onChange, onClear, onSubmit, canTranslate, pending, speakable }: SourceCardProps) {
  return (
    <article className={cardClass}>
      <div className="flex flex-col gap-3">
        <header className="flex items-center justify-between gap-2">
          <label htmlFor="translate-source" className="font-headline text-title-lg text-on-surface">
            {m.sourceHeading(direction)}
          </label>
          <button
            type="button"
            onClick={onClear}
            disabled={text === ''}
            className="rounded-sm font-label text-label-sm text-on-surface-variant transition-colors duration-state-change hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-50"
          >
            {m.clear}
          </button>
        </header>
        <textarea
          id="translate-source"
          rows={6}
          maxLength={TRANSLATE_MAX_LENGTH}
          lang={direction === 'EN_VI' ? 'en' : 'vi'}
          value={text}
          placeholder={m.placeholder}
          aria-describedby="translate-count translate-privacy"
          onChange={(event) => onChange(event.target.value)}
          className="w-full resize-none rounded-md border border-outline-variant/80 bg-surface-container-low p-4 font-body text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:ring-2 focus:ring-primary/20 focus:outline-none"
        />
        <p id="translate-privacy" className="flex items-start gap-2 text-body-sm text-on-surface-variant">
          <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
            info
          </span>
          <span>{m.privacy}</span>
        </p>
      </div>
      <footer className="flex flex-wrap items-center justify-between gap-3 border-t border-outline-variant/40 pt-2">
        <div className="flex items-center gap-2">
          {speakable && <ListenButton text={text} />}
          <span
            id="translate-count"
            aria-label={m.counterLabel(text.length, TRANSLATE_MAX_LENGTH)}
            className="font-mono text-mono-md text-on-surface-variant tabular-nums"
          >
            {m.counter(text.length, TRANSLATE_MAX_LENGTH)}
          </span>
        </div>
        <button
          type="button"
          onClick={onSubmit}
          disabled={!canTranslate}
          aria-busy={pending || undefined}
          className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-sm transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-60"
        >
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            translate
          </span>
          <span className="font-label text-label-lg">{pending ? m.translating : m.translate}</span>
        </button>
      </footer>
    </article>
  )
}

interface ResultCardProps {
  direction: TranslationDirection
  result: TranslationResponse | null
  pending: boolean
  error: unknown
  onRetry: () => void
  englishSpeakable: boolean
  englishText: string
  onSave: (highlight: TranslationHighlight) => void
}

function ResultCard({ direction, result, pending, error, onRetry, englishSpeakable, englishText, onSave }: ResultCardProps) {
  return (
    <article className={cardClass}>
      <div className="flex flex-col gap-3">
        <header className="flex items-center justify-between gap-2">
          <h2 className="font-headline text-title-lg text-on-surface">{m.targetHeading(direction)}</h2>
          <div className="flex items-center gap-2">
            {englishSpeakable && <ListenButton text={englishText} />}
            {result && <CopyButton key={result.translation} text={result.translation} />}
          </div>
        </header>
        <div
          aria-busy={pending || undefined}
          className="min-h-[148px] rounded-md border border-outline-variant/50 bg-surface-container-low p-4"
        >
          {pending ? (
            <div className="flex flex-col gap-3">
              <span className="sr-only" role="status">
                {m.translating}
              </span>
              <Skeleton className="h-4 w-full" />
              <Skeleton className="h-4 w-5/6" />
              <Skeleton className="h-4 w-2/3" />
            </div>
          ) : error ? (
            <TranslateError error={error} onRetry={onRetry} />
          ) : result ? (
            <p lang={direction === 'EN_VI' ? 'vi' : 'en'} className="font-body text-body-md text-pretty whitespace-pre-wrap text-on-surface">
              {result.translation}
            </p>
          ) : (
            <p className="font-body text-body-md text-on-surface-variant">{m.emptyResult}</p>
          )}
        </div>
      </div>
      {result && (
        <section aria-labelledby="highlights-title" className="flex flex-col gap-2 border-t border-outline-variant/40 pt-3">
          <h3 id="highlights-title" className="font-label text-label-sm text-on-surface-variant">
            {m.highlightsTitle}
          </h3>
          {result.highlights.length === 0 ? (
            <p className="text-body-md text-on-surface-variant">{m.highlightsEmpty}</p>
          ) : (
            <ul className="flex flex-col gap-2">
              {result.highlights.map((highlight) => (
                <li
                  key={`${highlight.term}|${highlight.meaning}`}
                  className="flex items-center justify-between gap-3 rounded-md bg-surface-container-low px-3 py-1.5"
                >
                  <span className="font-label text-label-sm text-on-surface">
                    <span lang="en">{highlight.term}</span>: {highlight.meaning}
                  </span>
                  <button
                    type="button"
                    onClick={() => onSave(highlight)}
                    aria-label={m.saveWord(highlight.term)}
                    className="shrink-0 rounded-sm font-label text-label-sm text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                  >
                    {m.save}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </article>
  )
}

function TranslateError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-start gap-3">
      <p className="flex items-start gap-2 text-body-md text-on-surface">
        <span className="material-symbols-outlined text-[20px] text-error" aria-hidden="true">
          error
        </span>
        <span>{translateErrorMessage(error)}</span>
      </p>
      {isRetryable(error) && (
        <button
          type="button"
          onClick={onRetry}
          className="rounded-full border border-outline-variant bg-surface-container-lowest px-4 py-1.5 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          {m.retry}
        </button>
      )}
    </div>
  )
}

type CopyState = 'idle' | 'copied' | 'failed'

/** *Sao chép*: đổi thành "Đã sao chép" trong 1,5 giây và báo qua `role="status"`. */
function CopyButton({ text }: { text: string }) {
  const [state, setState] = useState<CopyState>('idle')
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)

  useEffect(() => () => clearTimeout(timer.current), [])

  const copy = async () => {
    let next: CopyState = 'copied'
    try {
      await navigator.clipboard.writeText(text)
    } catch {
      next = 'failed'
    }
    setState(next)
    clearTimeout(timer.current)
    timer.current = setTimeout(() => setState('idle'), COPIED_MS)
  }

  return (
    <>
      <button
        type="button"
        onClick={() => void copy()}
        className="inline-flex items-center gap-1 rounded-sm font-label text-label-sm text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      >
        <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
          {state === 'copied' ? 'check' : 'content_copy'}
        </span>
        <span>{state === 'copied' ? m.copied : state === 'failed' ? m.copyFailed : m.copy}</span>
      </button>
      <span role="status" className="sr-only">
        {state === 'copied' ? m.copied : state === 'failed' ? m.copyFailed : ''}
      </span>
    </>
  )
}
