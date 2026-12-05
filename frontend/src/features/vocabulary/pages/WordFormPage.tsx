import { useRef, useState } from 'react'
import { Controller } from 'react-hook-form'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { FormAlert } from '@/components/form/FormAlert'
import { SelectField } from '@/components/form/SelectField'
import { TextAreaField } from '@/components/form/TextAreaField'
import { TextField } from '@/components/form/TextField'
import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { sharedMessages } from '@/components/shared/messages'
import type { CategoryOption, Word } from '@/features/vocabulary/api'
import { PartOfSpeechChips } from '@/features/vocabulary/components/PartOfSpeechChips'
import { RecentWords } from '@/features/vocabulary/components/RecentWords'
import { WordPreview } from '@/features/vocabulary/components/WordPreview'
import { useCategoryOptions, useDeleteWord, useWord } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { emptyWordInput, useWordForm } from '@/features/vocabulary/useWordForm'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const BACK = { to: '/categories', label: m.wordForm.back }

/** Chuyển từ `.stitch/designs/word-create.html`: `/words/new?categoryId=` (thêm) và `/words/:id/edit` (sửa). */
export function WordCreatePage() {
  const [searchParams] = useSearchParams()
  const options = useCategoryOptions()

  return (
    <Page title={m.wordForm.createTitle} subtitle={m.wordForm.createSubtitle} back={BACK}>
      <WithOptions query={options}>
        {(categories) => (
          <WordFormLayout
            categories={categories}
            defaultCategoryId={pickCategory(categories, searchParams.get('categoryId'))}
          />
        )}
      </WithOptions>
    </Page>
  )
}

export function WordEditPage() {
  const { id } = useParams()
  const options = useCategoryOptions()
  const word = useWord(id)

  return (
    <Page title={m.wordForm.editTitle} back={word.data ? backTo(word.data.categoryId) : BACK}>
      {word.isPending && <FormSkeleton />}
      {word.isError &&
        (word.error instanceof ApiError && word.error.status === 404 ? (
          <EmptyState icon="search_off" title={m.wordForm.notFound} />
        ) : (
          <ErrorState error={word.error} onRetry={() => void word.refetch()} />
        ))}
      {word.isSuccess && (
        <WithOptions query={options}>
          {(categories) => <WordFormLayout categories={categories} word={word.data} />}
        </WithOptions>
      )}
    </Page>
  )
}

function backTo(categoryId: string) {
  return { to: `/categories/${categoryId}`, label: m.wordForm.back }
}

/** Danh mục trong `?categoryId=` nếu là của mình, không thì danh mục đầu tiên. */
function pickCategory(categories: CategoryOption[], wanted: string | null): string {
  return categories.find((c) => c.id === wanted)?.id ?? categories[0]?.id ?? ''
}

function WithOptions({
  query,
  children,
}: {
  query: ReturnType<typeof useCategoryOptions>
  children: (categories: CategoryOption[]) => React.ReactNode
}) {
  if (query.isPending) return <FormSkeleton />
  if (query.isError) return <ErrorState error={query.error} onRetry={() => void query.refetch()} />
  if (query.data.length === 0) {
    return (
      <EmptyState
        icon="create_new_folder"
        title={m.wordForm.noCategoryTitle}
        description={m.wordForm.noCategoryDescription}
        action={
          <Link
            to="/categories/new"
            className="inline-flex items-center justify-center rounded-full bg-primary px-5 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container"
          >
            {m.wordForm.noCategoryAction}
          </Link>
        }
      />
    )
  }
  return <>{children(query.data)}</>
}

function FormSkeleton() {
  return (
    <div aria-busy="true" className="grid grid-cols-12 gap-6">
      <span className="sr-only">{sharedMessages.loading}</span>
      <Skeleton className="col-span-7 h-96" />
      <Skeleton className="col-span-5 h-64" />
    </div>
  )
}

interface WordFormLayoutProps {
  categories: CategoryOption[]
  word?: Word
  defaultCategoryId?: string
}

function WordFormLayout({ categories, word, defaultCategoryId }: WordFormLayoutProps) {
  const navigate = useNavigate()
  const [saved, setSaved] = useState(false)
  const termRef = useRef<HTMLInputElement | null>(null)
  const { form, onSubmit, formError, pending } = useWordForm({
    word,
    defaultCategoryId,
    onSaved: (savedWord, values) => {
      if (word) {
        void navigate(`/categories/${savedWord.categoryId}`)
        return
      }
      // Thêm liên tiếp: giữ danh mục, xóa các ô còn lại và đưa con trỏ về ô Từ tiếng Anh.
      form.reset(emptyWordInput(values.categoryId))
      setSaved(true)
      termRef.current?.focus()
    },
  })
  const {
    register,
    control,
    watch,
    formState: { errors },
  } = form
  const values = watch()
  const { ref: termFieldRef, ...termField } = register('term', { onChange: () => setSaved(false) })
  const categoryName = categories.find((c) => c.id === values.categoryId)?.name

  return (
    <div className="grid grid-cols-12 items-start gap-6">
      <section aria-labelledby="word-form-heading" className="col-span-7">
        <article className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
          <header className="flex flex-col gap-1 border-b border-outline-variant/50 pb-4">
            <h2 id="word-form-heading" className="font-headline text-title-lg text-on-surface">
              {word ? m.wordForm.editDetailsTitle : m.wordForm.detailsTitle}
            </h2>
            <p className="font-body text-body-md text-on-surface-variant">
              {word ? m.wordForm.editDetailsSubtitle : m.wordForm.detailsSubtitle}
            </p>
          </header>
          <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
            {formError && <FormAlert message={formError} />}
            <SelectField
              id="word-category"
              label={m.wordForm.category}
              options={categories.map((c) => ({ value: c.id, label: c.name }))}
              error={errors.categoryId?.message}
              {...register('categoryId')}
            />
            <TextField
              id="word-term"
              label={m.wordForm.term}
              placeholder={m.wordForm.termPlaceholder}
              autoComplete="off"
              lang="en"
              error={errors.term?.message}
              ref={(element) => {
                termFieldRef(element)
                termRef.current = element
              }}
              {...termField}
            />
            <Controller
              control={control}
              name="partOfSpeech"
              render={({ field }) => <PartOfSpeechChips value={field.value} onChange={field.onChange} />}
            />
            <TextField
              id="word-meaning"
              label={m.wordForm.meaning}
              placeholder={m.wordForm.meaningPlaceholder}
              hint={m.wordForm.meaningHint}
              autoComplete="off"
              error={errors.meaning?.message}
              {...register('meaning')}
            />
            <TextAreaField
              id="word-example"
              label={m.wordForm.example}
              placeholder={m.wordForm.examplePlaceholder}
              rows={2}
              lang="en"
              error={errors.example?.message}
              {...register('example')}
            />
            <TextAreaField
              id="word-example-meaning"
              label={m.wordForm.exampleMeaning}
              placeholder={m.wordForm.exampleMeaningPlaceholder}
              rows={2}
              error={errors.exampleMeaning?.message}
              {...register('exampleMeaning')}
            />
            <footer className="flex flex-wrap items-center justify-end gap-3 border-t border-outline-variant/50 pt-4">
              {word && <DeleteWordButton word={word} />}
              <Link
                to={word ? `/categories/${word.categoryId}` : '/categories'}
                className="inline-flex items-center justify-center rounded-full border border-outline-variant bg-surface-container-lowest px-6 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
              >
                {m.wordForm.cancel}
              </Link>
              <button
                type="submit"
                disabled={pending}
                aria-busy={pending || undefined}
                className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.98] disabled:opacity-70"
              >
                <span className="font-label text-label-lg">
                  {pending ? m.wordForm.pending : word ? m.wordForm.submitUpdate : m.wordForm.submitCreate}
                </span>
              </button>
            </footer>
          </form>
        </article>
      </section>
      <aside aria-labelledby="word-preview-heading" className="col-span-5 flex flex-col gap-6">
        <article className="flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
          <WordPreview
            categoryName={categoryName}
            term={values.term.trim()}
            partOfSpeech={values.partOfSpeech}
            meaning={values.meaning.trim()}
            example={values.example.trim()}
            exampleMeaning={values.exampleMeaning.trim()}
          />
          <div role="status">
            {saved && (
              <p className="flex items-center gap-2.5 rounded-md bg-secondary-container px-4 py-3 text-on-secondary-container">
                <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                  check_circle
                </span>
                <span className="font-label text-label-lg">{m.wordForm.saved}</span>
              </p>
            )}
          </div>
        </article>
        {!word && <RecentWords />}
      </aside>
    </div>
  )
}

function DeleteWordButton({ word }: { word: Word }) {
  const navigate = useNavigate()
  const deleteMutation = useDeleteWord()
  const [open, setOpen] = useState(false)

  return (
    <div className="mr-auto">
      <ConfirmDialog
        open={open}
        onOpenChange={(next) => {
          setOpen(next)
          if (!next) deleteMutation.reset()
        }}
        trigger={
          <button
            type="button"
            className="inline-flex items-center gap-2 rounded-full px-4 py-2.5 font-label text-label-lg text-error transition-colors duration-state-change hover:bg-error-container/40"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              delete
            </span>
            {m.wordForm.delete}
          </button>
        }
        title={m.wordForm.deleteTitle}
        description={
          <>
            {m.wordForm.deleteDescription(word.term)}
            {deleteMutation.isError && (
              <span role="alert" className="mt-2 block text-error">
                {errorMessage(deleteMutation.error)}
              </span>
            )}
          </>
        }
        confirmLabel={m.wordForm.delete}
        destructive
        pending={deleteMutation.isPending}
        onConfirm={() =>
          deleteMutation.mutate(word.id, {
            onSuccess: () => {
              setOpen(false)
              void navigate(`/categories/${word.categoryId}`, { replace: true })
            },
          })
        }
      />
    </div>
  )
}
