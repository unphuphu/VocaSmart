import { useId, useRef, useState, type ChangeEvent } from 'react'
import { useNavigate } from 'react-router'

import { Page } from '@/app/layout/Page'
import { FormAlert } from '@/components/form/FormAlert'
import { toast } from '@/components/shared/toast'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import { importableCount, type ImportOptions } from '@/features/importing/api'
import { ImportHistory } from '@/features/importing/components/ImportHistory'
import { ImportPreviewPanel } from '@/features/importing/components/ImportPreviewPanel'
import { IssueList } from '@/features/importing/components/IssueList'
import { useCommitImport, usePreviewImport } from '@/features/importing/hooks'
import { importMessages as m } from '@/features/importing/messages'
import { useCategoryOptions } from '@/features/vocabulary/hooks'
import { errorMessage } from '@/lib/errors'
import { cn } from '@/lib/utils'

const MAX_CONTENT = 512 * 1024

/**
 * Nhập bài học `/import` (PRD 4.11, kiến trúc mục 9.2; tự thiết kế theo token vì Stitch chưa có màn này). Dán JSON
 * hoặc chọn file ⇒ *Kiểm tra* (xem trước, không ghi) ⇒ chọn danh mục cho từng chủ đề, xem cảnh báo ⇒ *Nhập*.
 * Cột phải là hướng dẫn và lịch sử nhập (hoàn tác).
 */
export function ImportPage() {
  const navigate = useNavigate()
  const contentId = useId()
  const fileInput = useRef<HTMLInputElement>(null)
  const [content, setContent] = useState('')
  const [checkedContent, setCheckedContent] = useState<string | null>(null)
  const [strip, setStrip] = useState(true)
  const [update, setUpdate] = useState(false)
  const [topicCategories, setTopicCategories] = useState<Record<string, string>>({})
  const [formError, setFormError] = useState<string | null>(null)
  const preview = usePreviewImport()
  const commit = useCommitImport()
  const categories = useCategoryOptions()

  const options = (overrides: Partial<ImportOptions> = {}): ImportOptions => ({
    stripMeaningParentheses: strip,
    updateExistingWords: update,
    topicCategories,
    ...overrides,
  })

  const check = (overrides: Partial<ImportOptions> = {}, text = content) => {
    setFormError(null)
    if (!text.trim()) {
      setFormError(m.source.empty)
      return
    }
    setCheckedContent(text)
    preview.mutate({ content: text, options: options(overrides) })
  }

  const onFile = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    try {
      const text = await file.text()
      setContent(text)
      setTopicCategories({})
      check({ topicCategories: {} }, text)
    } catch {
      setFormError(m.source.fileError)
    }
  }

  const data = preview.data
  const stale = checkedContent !== null && checkedContent !== content
  const showPreview = data !== undefined && !stale && !preview.isPending
  const count = data ? importableCount(data, update) : 0

  const submit = () => {
    if (!data || checkedContent === null) return
    commit.mutate(
      { content: checkedContent, options: options() },
      {
        onSuccess: (result) => {
          toast(m.done(result.wordsCreated, result.grammarCreated, result.skipped, result.exercisesCreated))
          void navigate(`/lessons/${result.session}`)
        },
        onError: (error) => setFormError(errorMessage(error)),
      },
    )
  }

  const reset = () => {
    setContent('')
    setCheckedContent(null)
    setTopicCategories({})
    setFormError(null)
    preview.reset()
  }

  return (
    <Page title={m.title} subtitle={m.subtitle} back={{ to: '/lessons', label: m.back }}>
      <div className="flex flex-col gap-8">
        <div className="grid grid-cols-12 items-start gap-6">
          <section className="col-span-8 flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
            <div className="flex items-center justify-between gap-3">
              <h2 className="font-headline text-headline-md text-on-surface">{m.source.heading}</h2>
              {content && (
                <button
                  type="button"
                  onClick={reset}
                  className="inline-flex items-center gap-1 rounded-full px-3 py-1.5 font-label text-label-sm text-on-surface-variant hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                >
                  <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                    close
                  </span>
                  {m.source.clear}
                </button>
              )}
            </div>
            <div className="flex flex-col gap-2">
              <label htmlFor={contentId} className="font-label text-label-lg text-on-surface">
                {m.source.label}
              </label>
              <textarea
                id={contentId}
                value={content}
                maxLength={MAX_CONTENT}
                rows={12}
                spellCheck={false}
                aria-describedby={`${contentId}-hint`}
                placeholder={m.source.placeholder}
                onChange={(event) => setContent(event.target.value)}
                className="w-full resize-y rounded-md border border-outline-variant bg-surface-container-low/60 px-4 py-3 font-mono text-label-sm leading-relaxed text-on-surface outline-none transition-colors duration-state-change placeholder:text-on-surface-variant/60 focus:border-primary focus:ring-1 focus:ring-primary"
              />
              <p id={`${contentId}-hint`} className="font-body text-label-sm text-on-surface-variant">
                {m.source.hint}
              </p>
            </div>

            <fieldset className="flex flex-col gap-3 rounded-md border border-outline-variant/50 px-4 py-3">
              <legend className="px-1 font-label text-label-lg text-on-surface">{m.options.heading}</legend>
              <Checkbox
                label={m.options.strip}
                hint={m.options.stripHint}
                checked={strip}
                onChange={(value) => {
                  setStrip(value)
                  if (data && !stale) check({ stripMeaningParentheses: value })
                }}
              />
              <Checkbox
                label={m.options.update}
                hint={m.options.updateHint}
                checked={update}
                onChange={setUpdate}
              />
            </fieldset>

            {formError && <FormAlert message={formError} />}
            {preview.isError && <FormAlert message={errorMessage(preview.error)} />}

            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                className={primaryButton}
                onClick={() => check()}
                disabled={preview.isPending}
                aria-busy={preview.isPending || undefined}
              >
                <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                  fact_check
                </span>
                <span className="font-label text-label-lg">{preview.isPending ? m.source.checking : m.source.check}</span>
              </button>
              <button type="button" className={secondaryButton} onClick={() => fileInput.current?.click()}>
                <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                  upload_file
                </span>
                <span className="font-label text-label-lg">{m.source.chooseFile}</span>
              </button>
              <input
                ref={fileInput}
                type="file"
                accept=".json,.txt,application/json,text/plain"
                className="sr-only"
                tabIndex={-1}
                aria-hidden="true"
                onChange={(event) => void onFile(event)}
              />
            </div>
          </section>

          <aside className="col-span-4 flex flex-col gap-6">
            <section className="flex flex-col gap-3 rounded-lg bg-secondary-container/50 p-6">
              <h2 className="flex items-center gap-2 font-headline text-title-lg text-on-secondary-container">
                <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                  tips_and_updates
                </span>
                {m.guide.heading}
              </h2>
              <ol className="flex flex-col gap-2.5">
                {m.guide.steps.map((step, index) => (
                  <li key={step} className="flex items-start gap-3 font-body text-body-md text-on-surface">
                    <span className="flex size-6 shrink-0 items-center justify-center rounded-full bg-primary font-label text-label-sm text-on-primary">
                      {index + 1}
                    </span>
                    {step}
                  </li>
                ))}
              </ol>
            </section>
            <ImportHistory />
          </aside>
        </div>

        {showPreview && !data.fileValid && (
          <section role="alert" className="flex flex-col gap-2 rounded-lg border border-error/40 bg-error-container/40 p-6">
            <h2 className="flex items-center gap-2 font-headline text-title-lg text-on-error-container">
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                error
              </span>
              {m.preview.invalid}
            </h2>
            <IssueList issues={data.fileIssues} />
          </section>
        )}

        {showPreview && data.fileValid && (
          <>
            <ImportPreviewPanel
              preview={data}
              categories={categories.data ?? []}
              topicCategories={topicCategories}
              onTopicCategoryChange={(topic, categoryId) => {
                const next = { ...topicCategories }
                if (categoryId) next[topic] = categoryId
                else delete next[topic]
                setTopicCategories(next)
                check({ topicCategories: next })
              }}
            />
            <div className="sticky bottom-4 z-10 flex items-center justify-between gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest/95 px-6 py-4 shadow-md backdrop-blur">
              <p className={cn('font-body text-body-md', count === 0 ? 'text-on-surface-variant' : 'text-on-surface')}>
                {count === 0
                  ? m.nothingToImport
                  : `${m.preview.session(data.session ?? 0)} · ${m.preview.newCategories(data.summary.newCategories)}`}
              </p>
              <div className="flex items-center gap-3">
                <button type="button" className={secondaryButton} onClick={reset}>
                  <span className="font-label text-label-lg">{m.cancel}</span>
                </button>
                <button
                  type="button"
                  className={cn(primaryButton, 'disabled:cursor-not-allowed disabled:opacity-60')}
                  disabled={commit.isPending || (count === 0 && data.tenses.length === 0)}
                  onClick={submit}
                >
                  <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                    download_done
                  </span>
                  <span className="font-label text-label-lg">{commit.isPending ? m.submitting : m.submit(count)}</span>
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </Page>
  )
}

function Checkbox({
  label,
  hint,
  checked,
  onChange,
}: {
  label: string
  hint: string
  checked: boolean
  onChange: (value: boolean) => void
}) {
  const id = useId()
  return (
    <div className="flex items-start gap-3">
      <input
        id={id}
        type="checkbox"
        checked={checked}
        aria-describedby={`${id}-hint`}
        onChange={(event) => onChange(event.target.checked)}
        className="mt-1 size-4 shrink-0 accent-primary"
      />
      <div className="flex flex-col">
        <label htmlFor={id} className="font-label text-label-lg text-on-surface">
          {label}
        </label>
        <span id={`${id}-hint`} className="font-body text-label-sm text-on-surface-variant">
          {hint}
        </span>
      </div>
    </div>
  )
}
