import { Link, useNavigate, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { FormAlert } from '@/components/form/FormAlert'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { toast } from '@/components/shared/toast'
import type { GrammarStatus, GrammarTopic } from '@/features/grammar/api'
import { GrammarFormField } from '@/features/grammar/components/GrammarFormField'
import { GrammarLesson } from '@/features/grammar/components/GrammarLesson'
import { GrammarStatusBadge } from '@/features/grammar/components/GrammarStatusBadge'
import { LessonEditor } from '@/features/grammar/components/LessonEditor'
import { useGrammarTopic } from '@/features/grammar/hooks'
import { grammarMessages } from '@/features/grammar/messages'
import { GRAMMAR_MAX, GRAMMAR_STATUSES } from '@/features/grammar/schemas'
import { listPath } from '@/features/grammar/tabs'
import { hasMissingField, useGrammarForm } from '@/features/grammar/useGrammarForm'
import { ApiError } from '@/lib/api/client'

const m = grammarMessages.form
const STRUCTURES = listPath('CUSTOM')
const BACK = { to: STRUCTURES, label: m.back }

const secondaryButton =
  'inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-6 py-2.5 text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'

/**
 * Chuyển từ `.stitch/designs/grammar-create.html`, bỏ ô *Phân loại* (PRD 4.5: chỉ thêm cấu trúc cá nhân).
 * `/grammar/new` mở form trống; `/grammar/:id/edit` tải cấu trúc theo `id` rồi điền lại. 12 thì không sửa được.
 */
export function GrammarFormPage() {
  const { id } = useParams()
  return id ? <EditPage id={id} /> : <CreatePage />
}

function CreatePage() {
  return (
    <Page title={m.createTitle} subtitle={m.createSubtitle} back={BACK}>
      <GrammarFormLayout cancelTo={STRUCTURES} />
    </Page>
  )
}

function EditPage({ id }: { id: string }) {
  const query = useGrammarTopic(id)
  const detailPath = `/grammar/${id}`
  const back = query.data ? { to: detailPath, label: m.backToDetail } : BACK

  return (
    <Page title={m.editTitle} subtitle={m.editSubtitle} back={back}>
      {query.isPending ? (
        <FormSkeleton />
      ) : query.isError ? (
        query.error instanceof ApiError && query.error.status === 404 ? (
          <EmptyState
            icon="search_off"
            title={grammarMessages.detail.notFoundTitle}
            description={grammarMessages.detail.notFoundDescription}
            action={
              <Link to={STRUCTURES} className={secondaryButton}>
                <span className="font-label text-label-lg">{grammarMessages.detail.backToList}</span>
              </Link>
            }
          />
        ) : (
          <ErrorState error={query.error} onRetry={() => void query.refetch()} />
        )
      ) : query.data.kind === 'TENSE' ? (
        <EmptyState
          icon="lock"
          title={m.readonlyTitle}
          description={m.readonlyDescription}
          action={
            <Link to={detailPath} className={secondaryButton}>
              <span className="font-label text-label-lg">{m.backToDetail}</span>
            </Link>
          }
        />
      ) : (
        <GrammarFormLayout key={query.data.id} topic={query.data} cancelTo={detailPath} />
      )}
    </Page>
  )
}

function FormSkeleton() {
  return (
    <div aria-busy="true" className="grid grid-cols-12 gap-6">
      <span className="sr-only">{m.loading}</span>
      <Skeleton className="col-span-7 h-[36rem]" />
      <Skeleton className="col-span-5 h-80" />
    </div>
  )
}

function GrammarFormLayout({ topic, cancelTo }: { topic?: GrammarTopic; cancelTo: string }) {
  const navigate = useNavigate()
  const { form, onSubmit, formError, pending } = useGrammarForm({
    topic,
    onSaved: () => {
      toast(m.saved)
      void navigate(STRUCTURES)
    },
  })
  const {
    register,
    watch,
    setValue,
    formState: { errors },
  } = form
  const values = watch()

  return (
    <div className="grid grid-cols-12 items-start gap-6">
      <section aria-labelledby="grammar-form-heading" className="col-span-7">
        <article className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
          <header className="flex flex-col gap-1 border-b border-outline-variant/50 pb-4">
            <h2 id="grammar-form-heading" className="font-headline text-title-lg text-on-surface">
              {m.infoTitle}
            </h2>
            <p className="font-body text-body-md text-on-surface-variant">{m.infoSubtitle}</p>
          </header>
          <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
            <GrammarFormField
              id="grammar-title"
              label={m.title}
              placeholder={m.titlePlaceholder}
              hint={m.titleHint}
              autoComplete="off"
              length={values.title.length}
              maxChars={GRAMMAR_MAX.title}
              error={errors.title?.message}
              {...register('title')}
            />
            <GrammarFormField
              id="grammar-formula"
              label={m.formula}
              placeholder={m.formulaPlaceholder}
              autoComplete="off"
              lang="en"
              spellCheck={false}
              mono
              length={values.formula.length}
              maxChars={GRAMMAR_MAX.formula}
              error={errors.formula?.message}
              {...register('formula')}
            />
            <GrammarFormField
              id="grammar-description"
              label={m.description}
              placeholder={m.descriptionPlaceholder}
              rows={5}
              length={values.description.length}
              error={errors.description?.message}
              {...register('description')}
            />
            <GrammarFormField
              id="grammar-example"
              label={m.example}
              placeholder={m.examplePlaceholder}
              hint={m.exampleHint}
              rows={5}
              length={values.example.length}
              error={errors.example?.message}
              {...register('example')}
            />
            {hasMissingField(errors) && <FormAlert message={m.missingFields} />}
            {formError && <FormAlert message={formError} />}
            <StatusPicker
              value={values.status}
              onChange={(status) => setValue('status', status, { shouldDirty: true })}
            />
            <section
              aria-labelledby="grammar-lesson-heading"
              className="flex flex-col gap-3 border-t border-outline-variant/50 pt-5"
            >
              <header className="flex flex-col gap-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h3 id="grammar-lesson-heading" className="font-headline text-title-lg text-on-surface">
                    {m.lesson.title}
                  </h3>
                  <span className="inline-flex items-center rounded-full bg-surface-container-high px-2.5 py-0.5 font-label text-label-sm text-on-surface-variant">
                    {m.lesson.optional}
                  </span>
                </div>
                <p className="font-body text-body-md text-on-surface-variant">{m.lesson.subtitle}</p>
              </header>
              <LessonEditor
                id="grammar-details"
                length={values.details.length}
                onInsert={(details) => setValue('details', details, { shouldDirty: true })}
                {...register('details')}
              />
            </section>
            <footer className="flex flex-wrap items-center justify-end gap-3 border-t border-outline-variant/50 pt-4">
              <Link to={cancelTo} className={secondaryButton}>
                <span className="font-label text-label-lg">{m.cancel}</span>
              </Link>
              <button
                type="submit"
                disabled={pending}
                aria-busy={pending || undefined}
                className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.98] disabled:opacity-70"
              >
                <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                  check
                </span>
                <span className="font-label text-label-lg">{pending ? m.pending : m.submit}</span>
              </button>
            </footer>
          </form>
        </article>
      </section>
      <aside aria-labelledby="grammar-preview-heading" className="col-span-5 flex flex-col gap-6">
        <GrammarPreview
          title={values.title.trim()}
          formula={values.formula.trim()}
          description={values.description.trim()}
          example={values.example.trim()}
          status={values.status}
        />
        <LessonPreview details={values.details} />
      </aside>
    </div>
  )
}

function StatusPicker({ value, onChange }: { value: GrammarStatus; onChange: (status: GrammarStatus) => void }) {
  return (
    <div className="flex flex-col gap-2">
      <span id="grammar-status-label" className="font-label text-label-lg text-on-surface">
        {m.status}
      </span>
      <div role="group" aria-labelledby="grammar-status-label" className="flex flex-wrap items-center gap-2">
        {GRAMMAR_STATUSES.map((status) => {
          const selected = status === value
          return (
            <button
              key={status}
              type="button"
              aria-pressed={selected}
              onClick={() => onChange(status)}
              className={
                selected
                  ? 'inline-flex items-center gap-1.5 rounded-full border border-transparent bg-secondary-container px-4 py-1.5 text-on-secondary-container transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
                  : 'inline-flex items-center gap-1.5 rounded-full border border-outline-variant/70 bg-surface-container-low px-4 py-1.5 text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
              }
            >
              {selected && (
                <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                  check
                </span>
              )}
              <span className="font-label text-label-sm">{grammarMessages.status[status]}</span>
            </button>
          )
        })}
      </div>
    </div>
  )
}

interface PreviewProps {
  title: string
  formula: string
  description: string
  example: string
  status: GrammarStatus
}

/** Thẻ xem trước cập nhật theo từng phím gõ; ô trống thì hiện chữ mẫu của Stitch. Văn bản thuần, giữ xuống dòng. */
function GrammarPreview({ title, formula, description, example, status }: PreviewProps) {
  return (
    <article className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
      <header className="flex items-center justify-between gap-2 border-b border-outline-variant/50 pb-3">
        <h2 id="grammar-preview-heading" className="font-headline text-title-lg text-on-surface">
          {m.previewTitle}
        </h2>
        <GrammarStatusBadge status={status} />
      </header>
      <div
        data-testid="grammar-preview"
        className="flex flex-col gap-3 rounded-lg border border-outline-variant/50 bg-surface-container-low/60 p-5"
      >
        <h3 className="font-headline text-title-lg break-words text-on-surface">{title || m.previewTitlePlaceholder}</h3>
        <div className="rounded-md border border-outline-variant/50 bg-surface-container-lowest px-3.5 py-2">
          <span lang={formula ? 'en' : undefined} className="font-mono text-mono-md break-words text-primary">
            {formula || m.previewFormulaPlaceholder}
          </span>
        </div>
        <p className="font-body text-body-md text-pretty whitespace-pre-line break-words text-on-surface-variant">
          {description || m.previewDescriptionPlaceholder}
        </p>
        <div className="flex flex-col gap-1 border-t border-outline-variant/40 pt-3">
          <span className="font-label text-label-sm text-on-surface-variant">{m.previewExampleLabel}</span>
          <p className="font-body text-body-md text-pretty whitespace-pre-line break-words text-on-surface">
            {example || m.previewExamplePlaceholder}
          </p>
        </div>
      </div>
    </article>
  )
}

/** Xem trước *Bài học chi tiết* giống hệt màn Chi tiết, cập nhật theo từng phím gõ (Q48). */
function LessonPreview({ details }: { details: string }) {
  const empty = details.trim() === ''
  return (
    <section
      aria-label={m.lesson.previewTitle}
      data-testid="grammar-lesson-preview"
      className="flex flex-col gap-3 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <h2 className="font-headline text-title-lg text-on-surface">{m.lesson.previewTitle}</h2>
      {empty ? (
        <p className="font-body text-body-md text-on-surface-variant">{m.lesson.previewEmpty}</p>
      ) : (
        <GrammarLesson details={details} />
      )}
    </section>
  )
}
