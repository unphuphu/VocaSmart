import * as Dialog from '@radix-ui/react-dialog'
import { useState, type ReactNode } from 'react'
import { Link } from 'react-router'

import { FormAlert } from '@/components/form/FormAlert'
import { SelectField } from '@/components/form/SelectField'
import { TextField } from '@/components/form/TextField'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import type { CategoryOption } from '@/features/vocabulary/api'
import { useCategoryOptions } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { useWordForm } from '@/features/vocabulary/useWordForm'

const TERM_ID = 'quick-word-term'

interface QuickAddWordButtonProps {
  /** Danh mục chọn sẵn, ví dụ danh mục đang xem. */
  defaultCategoryId?: string
}

/**
 * Nút *Thêm từ mới* ở Topbar và hộp thoại thêm nhanh (categories.html, `#add-word-modal`): từ, nghĩa, danh mục.
 * Dùng chung schema và hook với trang Thêm từ mới.
 */
export function QuickAddWordButton({ defaultCategoryId }: QuickAddWordButtonProps) {
  const [open, setOpen] = useState(false)
  return (
    <QuickAddWordDialog open={open} onOpenChange={setOpen} defaultCategoryId={defaultCategoryId}>
      <Dialog.Trigger className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.98]">
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          add
        </span>
        <span className="font-label text-label-lg">{m.wordForm.quickOpen}</span>
      </Dialog.Trigger>
    </QuickAddWordDialog>
  )
}

type QuickAddInitial = NonNullable<Parameters<typeof useWordForm>[0]['initial']>

interface QuickAddWordDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  defaultCategoryId?: string
  /** Từ, nghĩa điền sẵn (màn Dịch: *Lưu vào danh mục*). */
  initial?: QuickAddInitial
  /** Nút mở (`Dialog.Trigger`); bỏ qua khi mở bằng `open` từ bên ngoài, khi đó focus trả về phần tử đã mở. */
  children?: ReactNode
}

/** Hộp thoại thêm nhanh điều khiển được từ ngoài; `QuickAddWordButton` là bản có nút mở ở Topbar. */
export function QuickAddWordDialog({ open, onOpenChange, defaultCategoryId, initial, children }: QuickAddWordDialogProps) {
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      {children}
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 z-40 bg-inverse-surface/50" />
        <Dialog.Content
          aria-describedby={undefined}
          onOpenAutoFocus={(event) => {
            // Danh mục đã có trong cache thì form dựng ngay: đưa focus vào ô Từ tiếng Anh thay vì nút đóng.
            const term = document.getElementById(TERM_ID)
            if (term) {
              event.preventDefault()
              term.focus()
            }
          }}
          className="fixed top-1/2 left-1/2 z-50 flex w-full max-w-md -translate-x-1/2 -translate-y-1/2 flex-col gap-5 rounded-lg border border-outline-variant bg-surface-container-lowest p-6 shadow-md"
        >
          <header className="flex items-center justify-between gap-2">
            <Dialog.Title className="font-headline text-headline-md text-on-surface">{m.wordForm.quickTitle}</Dialog.Title>
            <Dialog.Close
              aria-label={m.wordForm.close}
              className="inline-flex size-9 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low"
            >
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                close
              </span>
            </Dialog.Close>
          </header>
          {open && (
            <QuickAddContent
              defaultCategoryId={defaultCategoryId}
              initial={initial}
              onSaved={() => onOpenChange(false)}
            />
          )}
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

function QuickAddContent({
  defaultCategoryId,
  initial,
  onSaved,
}: {
  defaultCategoryId?: string
  initial?: QuickAddInitial
  onSaved: () => void
}) {
  const options = useCategoryOptions()
  if (options.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <Skeleton className="h-16 w-full" />
        <Skeleton className="h-16 w-full" />
      </div>
    )
  }
  if (options.isError) return <ErrorState error={options.error} onRetry={() => void options.refetch()} />
  if (options.data.length === 0) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-body-md text-on-surface-variant">{m.wordForm.noCategoryDescription}</p>
        <Dialog.Close asChild>
          <Link to="/categories/new" className="font-label text-label-lg text-primary underline-offset-4 hover:underline">
            {m.wordForm.noCategoryAction}
          </Link>
        </Dialog.Close>
      </div>
    )
  }
  const categoryId = options.data.find((c) => c.id === defaultCategoryId)?.id ?? options.data[0]!.id
  return <QuickAddForm categories={options.data} defaultCategoryId={categoryId} initial={initial} onSaved={onSaved} />
}

function QuickAddForm({
  categories,
  defaultCategoryId,
  initial,
  onSaved,
}: {
  categories: CategoryOption[]
  defaultCategoryId: string
  initial?: QuickAddInitial
  onSaved: () => void
}) {
  const { form, onSubmit, formError, pending } = useWordForm({ defaultCategoryId, initial, onSaved })
  const {
    register,
    formState: { errors },
  } = form

  return (
    <form noValidate onSubmit={onSubmit} className="flex flex-col gap-4">
      {formError && <FormAlert message={formError} />}
      <TextField
        id={TERM_ID}
        label={m.wordForm.term}
        placeholder={m.wordForm.termPlaceholder}
        autoComplete="off"
        lang="en"
        error={errors.term?.message}
        {...register('term')}
      />
      <TextField
        id="quick-word-meaning"
        label={m.wordForm.meaning}
        placeholder={m.wordForm.meaningPlaceholder}
        autoComplete="off"
        error={errors.meaning?.message}
        {...register('meaning')}
      />
      <SelectField
        id="quick-word-category"
        label={m.wordForm.quickCategory}
        options={categories.map((c) => ({ value: c.id, label: c.name }))}
        error={errors.categoryId?.message}
        {...register('categoryId')}
      />
      <div className="flex items-center justify-end gap-3 pt-2">
        <Dialog.Close className="rounded-full border border-outline-variant px-5 py-2 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low">
          {m.wordForm.cancel}
        </Dialog.Close>
        <button
          type="submit"
          disabled={pending}
          aria-busy={pending || undefined}
          className="rounded-full bg-primary px-6 py-2 font-label text-label-lg text-on-primary transition-colors duration-state-change hover:bg-primary-container disabled:opacity-70"
        >
          {pending ? m.wordForm.pending : m.wordForm.submitQuick}
        </button>
      </div>
    </form>
  )
}
