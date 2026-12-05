import { Link, useNavigate } from 'react-router'

import { Page } from '@/app/layout/Page'
import { FormAlert } from '@/components/form/FormAlert'
import { TextAreaField } from '@/components/form/TextAreaField'
import { TextField } from '@/components/form/TextField'
import { toast } from '@/components/shared/toast'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { CATEGORY_NAME_MAX } from '@/features/vocabulary/schemas'
import { useCategoryForm } from '@/features/vocabulary/useCategoryForm'

/** Chuyển từ `.stitch/designs/category-create.html`: form 7 cột và thẻ xem trước theo thời gian thực 5 cột. */
export function CategoryCreatePage() {
  const navigate = useNavigate()
  const { form, onSubmit, formError, pending } = useCategoryForm({
    onSaved: (category) => {
      toast(m.form.created)
      void navigate(`/categories/${category.id}`)
    },
  })
  const {
    register,
    watch,
    formState: { errors },
  } = form
  const rawName = watch('name')
  const name = rawName.trim()
  const description = watch('description').trim()

  return (
    <Page
      title={m.categories.create}
      subtitle={m.categories.createSubtitle}
      back={{ to: '/categories', label: m.categories.title }}
    >
      <div className="grid grid-cols-12 items-start gap-6">
        <section aria-labelledby="form-heading" className="col-span-7">
          <article className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
            <header className="flex flex-col gap-1 border-b border-outline-variant/50 pb-4">
              <h2 id="form-heading" className="font-headline text-title-lg text-on-surface">
                {m.form.infoTitle}
              </h2>
              <p className="font-body text-body-md text-on-surface-variant">{m.form.infoSubtitle}</p>
            </header>
            <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
              {formError && <FormAlert message={formError} />}
              <TextField
                id="category-name"
                label={m.form.name}
                placeholder={m.form.namePlaceholder}
                autoComplete="off"
                maxLength={CATEGORY_NAME_MAX}
                counter={m.form.nameCounter(rawName.length, CATEGORY_NAME_MAX)}
                error={errors.name?.message}
                {...register('name')}
              />
              <TextAreaField
                id="category-description"
                label={m.form.description}
                placeholder={m.form.descriptionPlaceholder}
                rows={3}
                error={errors.description?.message}
                {...register('description')}
              />
              <footer className="flex flex-wrap items-center justify-end gap-3 border-t border-outline-variant/50 pt-4">
                <Link
                  to="/categories"
                  className="inline-flex items-center justify-center rounded-full border border-outline-variant bg-surface-container-lowest px-6 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
                >
                  {m.form.cancel}
                </Link>
                <button
                  type="submit"
                  disabled={pending}
                  aria-busy={pending || undefined}
                  className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.98] disabled:opacity-70"
                >
                  <span className="font-label text-label-lg">{pending ? m.form.pending : m.form.submitCreate}</span>
                </button>
              </footer>
            </form>
          </article>
        </section>
        <aside aria-labelledby="preview-heading" className="col-span-5">
          <article className="flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
            <header className="flex items-center justify-between gap-2">
              <h2 id="preview-heading" className="font-headline text-title-lg text-on-surface">
                {m.form.previewTitle}
              </h2>
              <span className="font-label text-label-sm text-on-surface-variant">{m.form.previewHint}</span>
            </header>
            <div
              data-testid="category-preview"
              className="flex flex-col gap-3 rounded-lg border-2 border-primary bg-surface-container-low p-5"
            >
              <div className="flex items-center justify-between gap-3">
                <span className="min-w-0 font-title text-title-md break-words text-primary">
                  {name || m.form.previewPlaceholderName}
                </span>
                <span className="shrink-0 font-mono text-mono-md text-primary tabular-nums">
                  {m.categories.words(0)}
                </span>
              </div>
              <p className="font-body text-body-md text-pretty break-words text-on-surface-variant">
                {description || m.form.previewPlaceholderDescription}
              </p>
            </div>
          </article>
        </aside>
      </div>
    </Page>
  )
}
